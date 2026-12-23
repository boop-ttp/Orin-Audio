package com.orin.hires.core.protocol

import com.orin.hires.core.dsp.BiquadResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiquadResponseTest {

    @Test
    fun peakingBoostMatchesCenterFrequencyGain() {
        val db = BiquadResponse.evaluateBandDb(
            freqs = doubleArrayOf(1000.0),
            freqHz = 1000f,
            q = 2.0f,
            gainDb = 15.0f
        )
        assertEquals(15.0f, db[0], 0.15f)
    }

    @Test
    fun hpfBelow15HzBypassesFlat() {
        val db = BiquadResponse.evaluateHpfDb(
            freqs = doubleArrayOf(15.0, 20.0, 100.0),
            freqHz = 10,
            slopeDb = 24,
            enabled = true
        )
        assertTrue(db.all { it == 0f })
    }

    @Test
    fun hpf24AttenuatesMoreThan12BelowCutoff() {
        val d12 = BiquadResponse.evaluateHpfDb(doubleArrayOf(20.0), 60, 12, true)[0]
        val d24 = BiquadResponse.evaluateHpfDb(doubleArrayOf(20.0), 60, 24, true)[0]
        assertTrue(d24 < d12)
    }

    @Test
    fun rawModeReturnsFlatZeroDb() {
        val bands = OrinProtocol.defaultBands().map { it.copy(gainDb = 10f) }
        val db = BiquadResponse.evaluateTotalDb(
            freqs = doubleArrayOf(50.0, 1000.0, 10000.0),
            bands = bands,
            testEq = TestEqState(enabled = true, gainDb = 15f),
            hpfEnabled = true,
            hpfFreqHz = 80,
            hpfSlopeDb = 24,
            loudnessBoostDb = 6f,
            rawMode = true
        )
        assertTrue(db.all { it == 0f })
    }
}
