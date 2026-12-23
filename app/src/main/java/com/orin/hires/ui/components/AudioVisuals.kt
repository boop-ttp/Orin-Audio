package com.orin.hires.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.core.dsp.BiquadResponse
import com.orin.hires.core.protocol.EqBand
import com.orin.hires.core.protocol.TestEqState
import com.orin.hires.ui.theme.OrinTheme
import kotlin.math.log10

@Composable
fun FftSpectrumView(
    bins: List<Float>,
    rawMode: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 112.dp
) {
    val colors = OrinTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas
            // Subtle baseline grid lines
            for (g in 1..3) {
                val y = h * (g / 4f)
                drawLine(
                    color = colors.chartGrid,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }
            if (bins.isEmpty()) return@Canvas
            val count = bins.size
            val gap = 3.dp.toPx()
            val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)
            val corner = CornerRadius(barW / 2f, barW / 2f)
            val activeBrush = Brush.verticalGradient(
                listOf(
                    colors.fftBar,
                    colors.fftBar.copy(alpha = 0.55f)
                )
            )
            for (i in 0 until count) {
                val rawV = bins[i]
                val v = if (rawV.isFinite()) rawV.coerceIn(0.02f, 1f) else 0.02f
                val barH = (h * v).coerceAtLeast(3.dp.toPx())
                val x = i * (barW + gap)
                if (rawMode) {
                    drawRoundRect(
                        color = colors.fftBarMuted,
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = corner
                    )
                } else {
                    drawRoundRect(
                        brush = activeBrush,
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = corner
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("30", "100", "315", "1k", "3.1k", "10k", "20k").forEach { lbl ->
                Text(lbl, color = colors.textTertiary, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun OutputMeterRow(
    label: String,
    levelDbfs: Float,
    holdDbfs: Float,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val norm = if (levelDbfs.isFinite()) ((levelDbfs + 60f) / 60f).coerceIn(0f, 1f) else 0f
    val holdNorm = if (holdDbfs.isFinite()) ((holdDbfs + 60f) / 60f).coerceIn(0f, 1f) else 0f
    val barColor = when {
        levelDbfs >= -1.0f -> colors.danger
        levelDbfs >= -6.0f -> colors.warning
        else -> colors.accent
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(42.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.divider.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas
                val fillW = (w * norm).coerceIn(0f, w)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset.Zero,
                        size = Size(fillW, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f)
                    )
                }
                if (holdNorm > 0.04f) {
                    val markerW = 2.dp.toPx().coerceAtMost(w)
                    val hx = (w * holdNorm).coerceIn(0f, (w - markerW).coerceAtLeast(0f))
                    drawRect(
                        color = colors.textPrimary.copy(alpha = 0.7f),
                        topLeft = Offset(hx, 0f),
                        size = Size(markerW, h)
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (levelDbfs <= -59f) "—" else String.format(java.util.Locale.US, "%+.0f", levelDbfs),
            color = colors.textSecondary,
            fontSize = 10.5.sp,
            modifier = Modifier.width(30.dp)
        )
    }
}

/**
 * Strictly READ-ONLY frequency response graph (no drag interaction on the curve!).
 * Plots 30-band EQ + optional Test EQ + HPF 12/24 dB/oct + Dynamic Loudness Low-Shelf.
 */
@Composable
fun EqResponseGraph(
    bands: List<EqBand>,
    selectedBandIndex: Int?,
    testEq: TestEqState,
    hpfEnabled: Boolean,
    hpfFreqHz: Int,
    hpfSlopeDb: Int,
    loudnessBoostDb: Float,
    rawMode: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val freqs = remember { BiquadResponse.logFrequencies(156, 20.0, 20000.0) }
    val totalDb = remember(bands, testEq, hpfEnabled, hpfFreqHz, hpfSlopeDb, loudnessBoostDb, rawMode) {
        BiquadResponse.evaluateTotalDb(
            freqs = freqs,
            bands = bands,
            testEq = testEq,
            hpfEnabled = hpfEnabled,
            hpfFreqHz = hpfFreqHz,
            hpfSlopeDb = hpfSlopeDb,
            loudnessBoostDb = loudnessBoostDb,
            rawMode = rawMode
        )
    }
    val selectedBandDb = remember(selectedBandIndex, bands, rawMode) {
        val b = selectedBandIndex?.let { bands.getOrNull(it) }
        if (b != null && !rawMode && b.enabled) {
            BiquadResponse.evaluateBandDb(freqs, b.freqHz, b.q, b.gainDb)
        } else {
            null
        }
    }
    val testDb = remember(testEq, rawMode) {
        if (testEq.enabled && !rawMode) {
            BiquadResponse.evaluateBandDb(freqs, testEq.freqHz, testEq.q, testEq.gainDb)
        } else {
            null
        }
    }

    val rangeDb = 18f
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 58.dp else 156.dp)
        ) {
            val w = size.width
            val h = size.height
            fun dbToY(db: Float): Float = h * 0.5f - (db / rangeDb) * (h * 0.44f)
            fun freqToX(hz: Float): Float {
                val n = (log10(hz.coerceIn(20f, 20000f) / 20f) / log10(1000f)).coerceIn(0f, 1f)
                return n * w
            }

            // Grid dB lines
            val dbs = if (compact) floatArrayOf(0f) else floatArrayOf(-15f, -6f, 0f, 6f, 15f)
            val dashed = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            for (db in dbs) {
                val y = dbToY(db)
                drawLine(
                    color = if (db == 0f) colors.divider.copy(alpha = 0.45f) else colors.chartGrid,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (db == 0f) 1.4f else 1f,
                    pathEffect = if (db == 0f) null else dashed
                )
            }
            if (!compact) {
                floatArrayOf(50f, 150f, 500f, 1000f, 5000f, 10000f).forEach { f ->
                    val x = freqToX(f)
                    drawLine(colors.chartGrid, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }
            }

            // Highlight 500 Hz - 1 kHz box resonance reference band softly
            if (!compact) {
                val x1 = freqToX(500f)
                val x2 = freqToX(1000f)
                drawRect(
                    color = colors.warning.copy(alpha = if (colors.isDark) 0.08f else 0.06f),
                    topLeft = Offset(x1, 0f),
                    size = Size(x2 - x1, h)
                )
            }

            // Selected single band fill
            if (selectedBandDb != null) {
                val p = Path()
                for (i in selectedBandDb.indices) {
                    val x = i.toFloat() / (selectedBandDb.size - 1) * w
                    val y = dbToY(selectedBandDb[i]).coerceIn(0f, h)
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                drawPath(
                    path = p,
                    color = colors.textSecondary.copy(alpha = 0.55f),
                    style = Stroke(width = 1.6.dp.toPx(), pathEffect = dashed)
                )
            }

            // Test EQ overlay curve
            if (testDb != null) {
                val p = Path()
                for (i in testDb.indices) {
                    val x = i.toFloat() / (testDb.size - 1) * w
                    val y = dbToY(testDb[i]).coerceIn(0f, h)
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                drawPath(
                    path = p,
                    color = colors.chartTestCurve,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f))
                )
            }

            // Combined EQ Curve + subtle fill
            val curve = Path()
            val fill = Path()
            val zeroY = dbToY(0f)
            fill.moveTo(0f, zeroY)
            for (i in totalDb.indices) {
                val x = i.toFloat() / (totalDb.size - 1) * w
                val y = dbToY(totalDb[i]).coerceIn(2f, h - 2f)
                if (i == 0) curve.moveTo(x, y) else curve.lineTo(x, y)
                fill.lineTo(x, y)
            }
            fill.lineTo(w, zeroY)
            fill.close()

            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    listOf(
                        colors.chartCurve.copy(alpha = if (colors.isDark) 0.16f else 0.09f),
                        Color.Transparent
                    )
                )
            )
            drawPath(
                path = curve,
                color = if (rawMode) colors.textTertiary else colors.chartCurve,
                style = Stroke(
                    width = if (compact) 1.8.dp.toPx() else 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Passive marker dots (read-only)
            if (!compact && !rawMode) {
                bands.forEach { b ->
                    if (absVal(b.gainDb) > 0.15f || b.index == selectedBandIndex) {
                        val x = freqToX(b.freqHz)
                        val y = dbToY(b.gainDb).coerceIn(4f, h - 4f)
                        drawCircle(
                            color = if (b.index == selectedBandIndex) colors.chartTestCurve else colors.chartCurve,
                            radius = if (b.index == selectedBandIndex) 4.dp.toPx() else 2.2.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }
        if (!compact) {
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("20 Hz", "100", "500", "1k", "5k", "20 kHz").forEach { lbl ->
                    Text(lbl, color = colors.textTertiary, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun absVal(x: Float): Float = if (x < 0f) -x else x

@Composable
fun HpfMiniGraph(
    freqHz: Int,
    slopeDb: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val freqs = remember { BiquadResponse.logFrequencies(90, 10.0, 320.0) }
    val dbArr = remember(freqHz, slopeDb, enabled) {
        BiquadResponse.evaluateHpfDb(freqs, freqHz, slopeDb, enabled)
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
    ) {
        val w = size.width
        val h = size.height
        fun dbToY(db: Float): Float = ((3f - db) / 36f * h).coerceIn(2f, h - 2f)

        drawLine(colors.chartGrid, Offset(0f, dbToY(0f)), Offset(w, dbToY(0f)), 1f)
        drawLine(colors.chartGrid, Offset(0f, dbToY(-12f)), Offset(w, dbToY(-12f)), 1f)
        drawLine(colors.chartGrid, Offset(0f, dbToY(-24f)), Offset(w, dbToY(-24f)), 1f)

        val p = Path()
        val f = Path()
        f.moveTo(0f, h)
        for (i in dbArr.indices) {
            val x = i.toFloat() / (dbArr.size - 1) * w
            val y = dbToY(dbArr[i])
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            f.lineTo(x, y)
        }
        f.lineTo(w, h)
        f.close()
        drawPath(f, if (enabled && freqHz >= 15) colors.chartCurve.copy(alpha = 0.08f) else Color.Transparent)
        drawPath(
            p,
            color = if (enabled && freqHz >= 15) colors.chartCurve else colors.textTertiary,
            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
