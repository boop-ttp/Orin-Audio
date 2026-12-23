package com.orin.hires.ui.glass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.orin.hires.ui.theme.OrinTheme

@Immutable
class LiquidBackdropState(
    val layer: GraphicsLayer,
    val rootOffset: MutableState<Offset>,
    val size: MutableState<IntSize>
)

val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdropState?> { null }

/**
 * AGSL shader simulating iOS 26 Liquid Glass edge refraction (convex lens rim)
 * with subtle Fresnel specular highlight and restrained dispersion.
 */
private const val LIQUID_REFRACTION_AGSL = """
uniform shader inputShader;
uniform float2 resolution;
uniform float cornerRadius;
uniform float refractionPx;
uniform float isDark;

float roundedBoxSdf(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = resolution * 0.5;
    float r = min(cornerRadius, min(halfSize.x, halfSize.y));
    float2 centered = fragCoord - halfSize;
    float dist = roundedBoxSdf(centered, halfSize, r);

    // Distance inward from edge [0..edgeBand]
    float edgeBand = clamp(min(halfSize.x, halfSize.y) * 0.72, 10.0, 42.0);
    float edgeFactor = 1.0 - smoothstep(0.0, edgeBand, max(0.0, -dist));
    float bend = edgeFactor * edgeFactor * refractionPx;

    float2 n = normalize(centered + float2(0.0001, 0.0001));
    float2 uvBase = clamp(fragCoord - n * bend, float2(0.0), resolution - float2(1.0));
    float2 uvR = clamp(fragCoord - n * (bend * 1.12), float2(0.0), resolution - float2(1.0));
    float2 uvB = clamp(fragCoord - n * (bend * 0.88), float2(0.0), resolution - float2(1.0));

    half4 cG = inputShader.eval(uvBase);
    half rCh = inputShader.eval(uvR).r;
    half bCh = inputShader.eval(uvB).b;
    half3 color = half3(rCh, cG.g, bCh);

    // Subtle specular caustic rim biased toward top-left
    float rimMask = 1.0 - smoothstep(0.0, 3.2, abs(dist + 1.0));
    float lightDir = clamp(dot(-n, normalize(float2(0.62, 0.78))), 0.0, 1.0);
    float backRim = clamp(dot(n, normalize(float2(0.58, 0.81))), 0.0, 1.0);
    float spec = rimMask * (lightDir * 0.42 + backRim * 0.14);
    float sheenAmt = mix(spec * 0.65, spec * 0.45, isDark);

    // Crisp luminous tint shift inside glass thickness
    half3 lift = mix(half3(0.045, 0.045, 0.05), half3(0.03, 0.03, 0.035), half(isDark));
    color = clamp(color + lift * half(0.4 + edgeFactor * 0.6) + half3(half(sheenAmt)), 0.0, 1.0);

    return half4(color, cG.a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildRefractionRenderEffect(
    widthPx: Float,
    heightPx: Float,
    cornerPx: Float,
    blurPx: Float,
    refractionPx: Float,
    isDark: Boolean
): AndroidRenderEffect? = runCatching {
    val shader = RuntimeShader(LIQUID_REFRACTION_AGSL).apply {
        setFloatUniform("resolution", widthPx.coerceAtLeast(4f), heightPx.coerceAtLeast(4f))
        setFloatUniform("cornerRadius", cornerPx.coerceAtLeast(1f))
        setFloatUniform("refractionPx", refractionPx)
        setFloatUniform("isDark", if (isDark) 1f else 0f)
    }
    val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "inputShader")
    val blurEffect = AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
    AndroidRenderEffect.createChainEffect(lensEffect, blurEffect)
}.getOrNull()

fun Modifier.recordLiquidBackdrop(state: LiquidBackdropState): Modifier = this
    .onGloballyPositioned { coords ->
        state.rootOffset.value = coords.positionInRoot()
    }
    .onSizeChanged { newSize ->
        state.size.value = newSize
    }
    .drawWithContent {
        state.layer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(state.layer)
    }

/**
 * Translucent Liquid Glass panel that samples the live scrolling backdrop behind it
 * (Android 13+: real blur + AGSL convex lens refraction; Android 12: blur; older: tinted glass).
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    tint: Color = OrinTheme.colors.glassChromeTint,
    blurRadius: Dp = 18.dp,
    refraction: Dp = 9.dp,
    elevation: Dp = 12.dp,
    drawRimBorder: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = OrinTheme.colors
    val backdrop = LocalLiquidBackdrop.current
    val shape = RoundedCornerShape(cornerRadius)
    val density = LocalDensity.current

    val myRootPos = remember { mutableStateOf(Offset.Zero) }
    val mySize = remember { mutableStateOf(IntSize.Zero) }

    val cornerPx = with(density) { cornerRadius.toPx() }
    val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
    val refractionPx = with(density) { refraction.toPx() }

    val renderEffect = remember(mySize.value, cornerPx, blurPx, refractionPx, colors.isDark) {
        val w = mySize.value.width.toFloat()
        val h = mySize.value.height.toFloat()
        if (w < 4f || h < 4f) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (buildRefractionRenderEffect(w, h, cornerPx, blurPx, refractionPx, colors.isDark)
                ?: AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP))
                .asComposeRenderEffect()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        } else {
            null
        }
    }

    val rimBrush = remember(colors.glassRimTop, colors.glassRimBottom) {
        Brush.linearGradient(
            colors = listOf(colors.glassRimTop, colors.glassRimBottom, colors.glassRimTop.copy(alpha = 0.25f))
        )
    }

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = colors.glassShadow,
                spotColor = colors.glassShadow
            )
            .clip(shape)
            .onGloballyPositioned { coords ->
                myRootPos.value = coords.positionInRoot()
            }
            .onSizeChanged { newSize ->
                mySize.value = newSize
            }
    ) {
        // Real refracted backdrop slice
        if (backdrop != null && backdrop.size.value.width > 0 && backdrop.size.value.height > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        this.renderEffect = renderEffect
                        clip = true
                        this.shape = shape
                    }
                    .drawBehind {
                        val bPos = backdrop.rootOffset.value
                        val mPos = myRootPos.value
                        withTransform({
                            translate(left = bPos.x - mPos.x, top = bPos.y - mPos.y)
                        }) {
                            drawLayer(backdrop.layer)
                        }
                    }
            )
        }

        // Glass material tint + specular rim
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.verticalGradient(
                        listOf(
                            tint.copy(alpha = (tint.alpha + 0.08f).coerceAtMost(0.95f)),
                            tint.copy(alpha = (tint.alpha - 0.05f).coerceAtLeast(0.28f))
                        )
                    ),
                    shape = shape
                )
                .then(
                    if (drawRimBorder) Modifier.border(0.85.dp, rimBrush, shape) else Modifier
                ),
            content = content
        )
    }
}
