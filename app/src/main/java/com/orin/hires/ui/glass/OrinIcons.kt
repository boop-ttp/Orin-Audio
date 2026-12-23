package com.orin.hires.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrinIconType {
    HOME, SLIDERS, WAVES, LAYERS, SETTINGS,
    PLAY, PAUSE, NEXT, PREV, BACK, CHEVRON_RIGHT,
    SEARCH, CHECK, PLUS, MINUS, TRASH, EDIT,
    UPLOAD, DOWNLOAD, REFRESH, BLUETOOTH, CPU,
    SPEAKER, BOOK, CLOSE, SHIELD, CHIP, DOT
}

@Composable
fun OrinIcon(
    type: OrinIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidthDp: Dp = 1.85.dp,
    filled: Boolean = false
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = strokeWidthDp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (type) {
            OrinIconType.HOME -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.48f)
                    lineTo(w * 0.80f, h * 0.48f)
                    lineTo(w * 0.80f, h * 0.83f)
                    lineTo(w * 0.20f, h * 0.83f)
                    lineTo(w * 0.20f, h * 0.48f)
                    close()
                }
                if (filled) {
                    drawPath(p, tint)
                } else {
                    drawPath(p, tint, style = stroke)
                    drawLine(tint, Offset(w * 0.42f, h * 0.83f), Offset(w * 0.42f, h * 0.59f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.58f, h * 0.83f), Offset(w * 0.58f, h * 0.59f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.42f, h * 0.59f), Offset(w * 0.58f, h * 0.59f), sw, StrokeCap.Round)
                }
            }
            OrinIconType.SLIDERS -> {
                val xs = floatArrayOf(0.24f, 0.50f, 0.76f)
                val knobYs = floatArrayOf(0.62f, 0.36f, 0.52f)
                for (i in 0..2) {
                    val x = w * xs[i]
                    val ky = h * knobYs[i]
                    drawLine(tint, Offset(x, h * 0.18f), Offset(x, ky - h * 0.08f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(x, ky + h * 0.08f), Offset(x, h * 0.82f), sw, StrokeCap.Round)
                    if (filled) {
                        drawCircle(tint, w * 0.085f, Offset(x, ky))
                    } else {
                        drawCircle(tint, w * 0.085f, Offset(x, ky), style = stroke)
                    }
                }
            }
            OrinIconType.WAVES -> {
                val xs = floatArrayOf(0.16f, 0.33f, 0.50f, 0.67f, 0.84f)
                val halfH = floatArrayOf(0.11f, 0.24f, 0.34f, 0.21f, 0.10f)
                for (i in xs.indices) {
                    val x = w * xs[i]
                    drawLine(
                        tint,
                        Offset(x, h * (0.5f - halfH[i])),
                        Offset(x, h * (0.5f + halfH[i])),
                        if (filled) sw * 1.25f else sw,
                        StrokeCap.Round
                    )
                }
            }
            OrinIconType.LAYERS -> {
                val top = Path().apply {
                    moveTo(w * 0.50f, h * 0.17f)
                    lineTo(w * 0.86f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.55f)
                    lineTo(w * 0.14f, h * 0.36f)
                    close()
                }
                if (filled) drawPath(top, tint) else drawPath(top, tint, style = stroke)
                val mid = Path().apply {
                    moveTo(w * 0.16f, h * 0.54f)
                    lineTo(w * 0.50f, h * 0.71f)
                    lineTo(w * 0.84f, h * 0.54f)
                }
                drawPath(mid, tint, style = stroke)
                val bot = Path().apply {
                    moveTo(w * 0.16f, h * 0.70f)
                    lineTo(w * 0.50f, h * 0.87f)
                    lineTo(w * 0.84f, h * 0.70f)
                }
                drawPath(bot, tint, style = stroke)
            }
            OrinIconType.SETTINGS -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rOuter = w * 0.38f
                val rInner = w * 0.28f
                val teeth = 8
                val gear = Path()
                for (i in 0 until teeth * 2) {
                    val angle = (i * PI / teeth) - PI / 2.0
                    val r = if (i % 2 == 0) rOuter else rInner
                    val x = cx + (cos(angle) * r).toFloat()
                    val y = cy + (sin(angle) * r).toFloat()
                    if (i == 0) gear.moveTo(x, y) else gear.lineTo(x, y)
                }
                gear.close()
                drawPath(gear, tint, style = stroke)
                drawCircle(tint, w * 0.12f, Offset(cx, cy), style = if (filled) Stroke(sw * 1.4f) else stroke)
            }
            OrinIconType.PLAY -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.18f)
                    lineTo(w * 0.80f, h * 0.50f)
                    lineTo(w * 0.28f, h * 0.82f)
                    close()
                }
                drawPath(p, tint)
            }
            OrinIconType.PAUSE -> {
                val barW = w * 0.19f
                val r = CornerRadius(barW * 0.35f, barW * 0.35f)
                drawRoundRect(tint, Offset(w * 0.24f, h * 0.20f), Size(barW, h * 0.60f), r)
                drawRoundRect(tint, Offset(w * 0.57f, h * 0.20f), Size(barW, h * 0.60f), r)
            }
            OrinIconType.NEXT -> {
                val p1 = Path().apply {
                    moveTo(w * 0.16f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.50f)
                    lineTo(w * 0.16f, h * 0.76f)
                    close()
                }
                val p2 = Path().apply {
                    moveTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.86f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.76f)
                    close()
                }
                drawPath(p1, tint)
                drawPath(p2, tint)
            }
            OrinIconType.PREV -> {
                val p1 = Path().apply {
                    moveTo(w * 0.84f, h * 0.24f)
                    lineTo(w * 0.48f, h * 0.50f)
                    lineTo(w * 0.84f, h * 0.76f)
                    close()
                }
                val p2 = Path().apply {
                    moveTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.14f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.76f)
                    close()
                }
                drawPath(p1, tint)
                drawPath(p2, tint)
            }
            OrinIconType.BACK -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.22f)
                    lineTo(w * 0.34f, h * 0.50f)
                    lineTo(w * 0.62f, h * 0.78f)
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.CHEVRON_RIGHT -> {
                val p = Path().apply {
                    moveTo(w * 0.38f, h * 0.24f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.38f, h * 0.76f)
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.SEARCH -> {
                drawCircle(tint, w * 0.27f, Offset(w * 0.44f, h * 0.44f), style = stroke)
                drawLine(tint, Offset(w * 0.64f, h * 0.64f), Offset(w * 0.84f, h * 0.84f), sw, StrokeCap.Round)
            }
            OrinIconType.CHECK -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.53f)
                    lineTo(w * 0.41f, h * 0.74f)
                    lineTo(w * 0.82f, h * 0.28f)
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.PLUS -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.78f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), sw, StrokeCap.Round)
            }
            OrinIconType.MINUS -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), sw, StrokeCap.Round)
            }
            OrinIconType.TRASH -> {
                drawLine(tint, Offset(w * 0.20f, h * 0.28f), Offset(w * 0.80f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.62f, h * 0.18f), sw, StrokeCap.Round)
                val body = Path().apply {
                    moveTo(w * 0.27f, h * 0.28f)
                    lineTo(w * 0.32f, h * 0.82f)
                    lineTo(w * 0.68f, h * 0.82f)
                    lineTo(w * 0.73f, h * 0.28f)
                }
                drawPath(body, tint, style = stroke)
            }
            OrinIconType.EDIT -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.78f)
                    lineTo(w * 0.26f, h * 0.58f)
                    lineTo(w * 0.67f, h * 0.17f)
                    lineTo(w * 0.83f, h * 0.33f)
                    lineTo(w * 0.42f, h * 0.74f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.UPLOAD -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.20f), sw, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(w * 0.30f, h * 0.38f)
                    lineTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.70f, h * 0.38f)
                }
                drawPath(arrow, tint, style = stroke)
                val tray = Path().apply {
                    moveTo(w * 0.20f, h * 0.68f)
                    lineTo(w * 0.20f, h * 0.82f)
                    lineTo(w * 0.80f, h * 0.82f)
                    lineTo(w * 0.80f, h * 0.68f)
                }
                drawPath(tray, tint, style = stroke)
            }
            OrinIconType.DOWNLOAD -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.66f), sw, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(w * 0.30f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.68f)
                    lineTo(w * 0.70f, h * 0.48f)
                }
                drawPath(arrow, tint, style = stroke)
                val tray = Path().apply {
                    moveTo(w * 0.20f, h * 0.68f)
                    lineTo(w * 0.20f, h * 0.82f)
                    lineTo(w * 0.80f, h * 0.82f)
                    lineTo(w * 0.80f, h * 0.68f)
                }
                drawPath(tray, tint, style = stroke)
            }
            OrinIconType.REFRESH -> {
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    style = stroke
                )
                val p = Path().apply {
                    moveTo(w * 0.68f, h * 0.14f)
                    lineTo(w * 0.76f, h * 0.34f)
                    lineTo(w * 0.55f, h * 0.34f)
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.BLUETOOTH -> {
                val p = Path().apply {
                    moveTo(w * 0.30f, h * 0.32f)
                    lineTo(w * 0.72f, h * 0.68f)
                    lineTo(w * 0.50f, h * 0.86f)
                    lineTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.72f, h * 0.32f)
                    lineTo(w * 0.30f, h * 0.68f)
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.CPU, OrinIconType.CHIP -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.27f, h * 0.27f),
                    size = Size(w * 0.46f, h * 0.46f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawRect(tint, Offset(w * 0.41f, h * 0.41f), Size(w * 0.18f, h * 0.18f), style = stroke)
                val pins = floatArrayOf(0.38f, 0.50f, 0.62f)
                for (p in pins) {
                    drawLine(tint, Offset(w * p, h * 0.15f), Offset(w * p, h * 0.27f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * p, h * 0.73f), Offset(w * p, h * 0.85f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.15f, h * p), Offset(w * 0.27f, h * p), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.73f, h * p), Offset(w * 0.85f, h * p), sw, StrokeCap.Round)
                }
            }
            OrinIconType.SPEAKER -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.24f, h * 0.14f),
                    size = Size(w * 0.52f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawCircle(tint, w * 0.055f, Offset(w * 0.50f, h * 0.34f), style = stroke)
                drawCircle(tint, w * 0.14f, Offset(w * 0.50f, h * 0.62f), style = stroke)
            }
            OrinIconType.BOOK -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.20f)
                    lineTo(w * 0.46f, h * 0.26f)
                    lineTo(w * 0.50f, h * 0.80f)
                    lineTo(w * 0.20f, h * 0.74f)
                    close()
                }
                val q = Path().apply {
                    moveTo(w * 0.80f, h * 0.20f)
                    lineTo(w * 0.54f, h * 0.26f)
                    lineTo(w * 0.50f, h * 0.80f)
                    lineTo(w * 0.80f, h * 0.74f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawPath(q, tint, style = stroke)
            }
            OrinIconType.CLOSE -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), sw, StrokeCap.Round)
            }
            OrinIconType.SHIELD -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.78f, h * 0.54f)
                    quadraticTo(w * 0.72f, h * 0.76f, w * 0.50f, h * 0.86f)
                    quadraticTo(w * 0.28f, h * 0.76f, w * 0.22f, h * 0.54f)
                    lineTo(w * 0.18f, h * 0.26f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }
            OrinIconType.DOT -> {
                drawCircle(tint, w * 0.22f, Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}
