package com.orin.hires.core.dsp

import com.orin.hires.core.protocol.EqBand
import com.orin.hires.core.protocol.TestEqState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class BiquadCoeffs(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a0: Double,
    val a1: Double,
    val a2: Double
) {
    fun magnitudeDbAt(omega: Double): Double {
        val c1 = cos(omega)
        val c2 = cos(2.0 * omega)
        val s1 = sin(omega)
        val s2 = sin(2.0 * omega)
        val numRe = b0 + b1 * c1 + b2 * c2
        val numIm = -(b1 * s1 + b2 * s2)
        val denRe = a0 + a1 * c1 + a2 * c2
        val denIm = -(a1 * s1 + a2 * s2)
        val numSq = numRe * numRe + numIm * numIm
        val denSq = max(1e-24, denRe * denRe + denIm * denIm)
        return 10.0 * log10(max(1e-12, numSq / denSq))
    }
}

object BiquadResponse {
    private const val MIN_HPF_ACTIVE_HZ = 15.0

    fun peaking(freqHz: Double, q: Double, gainDb: Double, sampleRate: Double): BiquadCoeffs {
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
        val safeQ = q.coerceIn(0.1, 20.0)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)
        return BiquadCoeffs(
            b0 = 1.0 + alpha * a,
            b1 = -2.0 * cosW0,
            b2 = 1.0 - alpha * a,
            a0 = 1.0 + alpha / a,
            a1 = -2.0 * cosW0,
            a2 = 1.0 - alpha / a
        )
    }

    fun highPass(freqHz: Double, q: Double = 0.70710678, sampleRate: Double): BiquadCoeffs {
        val safeFreq = freqHz.coerceIn(MIN_HPF_ACTIVE_HZ, sampleRate * 0.45)
        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        return BiquadCoeffs(
            b0 = (1.0 + cosW0) * 0.5,
            b1 = -(1.0 + cosW0),
            b2 = (1.0 + cosW0) * 0.5,
            a0 = 1.0 + alpha,
            a1 = -2.0 * cosW0,
            a2 = 1.0 - alpha
        )
    }

    fun lowShelf(freqHz: Double, gainDb: Double, sampleRate: Double): BiquadCoeffs {
        val safeFreq = freqHz.coerceIn(25.0, sampleRate * 0.25)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val slopeS = 1.0
        val alpha = sinW0 * 0.5 * sqrt((a + 1.0 / a) * (1.0 / slopeS - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        return BiquadCoeffs(
            b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha),
            b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0),
            b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha),
            a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha,
            a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0),
            a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        )
    }

    fun logFrequencies(points: Int, minHz: Double = 20.0, maxHz: Double = 20000.0): DoubleArray {
        val ratio = maxHz / minHz
        return DoubleArray(points) { i ->
            minHz * ratio.pow(i.toDouble() / (points - 1).coerceAtLeast(1))
        }
    }

    fun evaluateTotalDb(
        freqs: DoubleArray,
        bands: List<EqBand>,
        testEq: TestEqState,
        hpfEnabled: Boolean,
        hpfFreqHz: Int,
        hpfSlopeDb: Int,
        loudnessBoostDb: Float,
        rawMode: Boolean,
        sampleRate: Double = 48000.0
    ): FloatArray {
        if (rawMode) return FloatArray(freqs.size) { 0f }

        val activeFilters = ArrayList<BiquadCoeffs>(bands.size + 4)
        for (band in bands) {
            if (band.enabled && kotlin.math.abs(band.gainDb) > 0.01f) {
                activeFilters.add(peaking(band.freqHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble(), sampleRate))
            }
        }
        if (testEq.enabled && kotlin.math.abs(testEq.gainDb) > 0.01f) {
            activeFilters.add(peaking(testEq.freqHz.toDouble(), testEq.q.toDouble(), testEq.gainDb.toDouble(), sampleRate))
        }
        if (hpfEnabled && hpfFreqHz >= MIN_HPF_ACTIVE_HZ.toInt()) {
            val hpf = highPass(hpfFreqHz.toDouble(), 0.70710678, sampleRate)
            activeFilters.add(hpf)
            if (hpfSlopeDb >= 24) activeFilters.add(hpf)
        }
        if (loudnessBoostDb > 0.05f) {
            activeFilters.add(lowShelf(68.0, loudnessBoostDb.toDouble(), sampleRate))
        }

        return FloatArray(freqs.size) { idx ->
            val omega = 2.0 * PI * freqs[idx] / sampleRate
            var db = 0.0
            for (f in activeFilters) {
                db += f.magnitudeDbAt(omega)
            }
            db.coerceIn(-24.0, 24.0).toFloat()
        }
    }

    fun evaluateBandDb(freqs: DoubleArray, freqHz: Float, q: Float, gainDb: Float, sampleRate: Double = 48000.0): FloatArray {
        val filter = peaking(freqHz.toDouble(), q.toDouble(), gainDb.toDouble(), sampleRate)
        return FloatArray(freqs.size) { idx ->
            val omega = 2.0 * PI * freqs[idx] / sampleRate
            filter.magnitudeDbAt(omega).coerceIn(-18.0, 18.0).toFloat()
        }
    }

    fun evaluateHpfDb(freqs: DoubleArray, freqHz: Int, slopeDb: Int, enabled: Boolean, sampleRate: Double = 48000.0): FloatArray {
        if (!enabled || freqHz < MIN_HPF_ACTIVE_HZ.toInt()) return FloatArray(freqs.size) { 0f }
        val hpf = highPass(freqHz.toDouble(), 0.70710678, sampleRate)
        val cascade = if (slopeDb >= 24) 2 else 1
        return FloatArray(freqs.size) { idx ->
            val omega = 2.0 * PI * freqs[idx] / sampleRate
            (hpf.magnitudeDbAt(omega) * cascade).coerceIn(-36.0, 3.0).toFloat()
        }
    }
}
