package com.orin.hires.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.core.ble.BleConnectionPhase
import com.orin.hires.data.OrinTab
import com.orin.hires.data.OrinUiState
import com.orin.hires.ui.theme.OrinTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val DockTabs = listOf(
    OrinTab.OVERVIEW to OrinIconType.HOME,
    OrinTab.EQ to OrinIconType.SLIDERS,
    OrinTab.EFFECTS to OrinIconType.WAVES,
    OrinTab.PRESETS to OrinIconType.LAYERS,
    OrinTab.SYSTEM to OrinIconType.SETTINGS
)

@Composable
fun FloatingBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    LiquidGlassSurface(
        modifier = modifier
            .size(42.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        cornerRadius = 21.dp,
        tint = colors.glassChromeTint,
        blurRadius = 18.dp,
        refraction = 8.dp,
        elevation = 8.dp
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            OrinIcon(
                type = OrinIconType.BACK,
                tint = colors.textPrimary,
                size = 20.dp,
                strokeWidthDp = 2.0.dp
            )
        }
    }
}

@Composable
fun FloatingMiniControlBar(
    state: OrinUiState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onTapBar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val statusLine = when {
        state.demoMode -> "Demo · ${state.codec} ${state.sampleRateHz / 1000} kHz"
        state.blePhase == BleConnectionPhase.READY ->
            "${state.codec} · ${if (state.wroomLinked) "WROOM OK" else "Mất WROOM"}"
        state.blePhase == BleConnectionPhase.SYNCING -> "Đang đồng bộ S3..."
        state.blePhase == BleConnectionPhase.CONNECTING || state.blePhase == BleConnectionPhase.NEGOTIATING ->
            "Đang kết nối S3..."
        state.blePhase == BleConnectionPhase.OTA_HANDOFF -> "Đang ở chế độ Wi-Fi OTA"
        else -> "Chưa kết nối loa"
    }

    val titleLine = if (state.isConnectedOrDemo) {
        "${state.boardInfo.audioBtName}  ·  Vol ${state.avrcpVolume}"
    } else {
        state.boardInfo.audioBtName
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
        cornerRadius = 29.dp,
        tint = colors.glassChromeTint,
        blurRadius = 20.dp,
        refraction = 9.dp,
        elevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onTapBar)
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact mini equalizer / link disc
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.isConnectedOrDemo) colors.accent else colors.divider
                    ),
                contentAlignment = Alignment.Center
            ) {
                OrinIcon(
                    type = OrinIconType.WAVES,
                    tint = if (state.isConnectedOrDemo) {
                        if (colors.isDark) Color.Black else Color.White
                    } else {
                        colors.textSecondary
                    },
                    size = 18.dp,
                    strokeWidthDp = 1.9.dp,
                    filled = state.isPlaying
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleLine,
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusLine,
                    color = if (state.rawMode && state.isConnectedOrDemo) colors.warning else colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                OrinIcon(
                    type = if (state.isPlaying) OrinIconType.PAUSE else OrinIconType.PLAY,
                    tint = colors.textPrimary,
                    size = 18.dp
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onNext),
                contentAlignment = Alignment.Center
            ) {
                OrinIcon(
                    type = OrinIconType.NEXT,
                    tint = colors.textPrimary,
                    size = 18.dp
                )
            }
        }
    }
}

/**
 * Icon-only 5-tab Liquid Glass Floating Dock with elastic glass droplet magnification
 * when tapped or dragged horizontally.
 */
@Composable
fun LiquidFloatingDock(
    selectedTab: OrinTab,
    onSelectTab: (OrinTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val selectedIndex = DockTabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val lensPos = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var hoverIndex by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            hoverIndex = selectedIndex
            lensPos.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f)
            )
        }
    }

    val dropletHeightExtra by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "dropletH"
    )
    val dropletWidthExtra by animateDpAsState(
        targetValue = if (isDragging) 18.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "dropletW"
    )
    val dropletElevation by animateFloatAsState(
        targetValue = if (isDragging) 18f else 0f,
        animationSpec = spring(stiffness = 400f),
        label = "dropletElev"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .pointerInput(DockTabs.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val totalW = size.width.toFloat().coerceAtLeast(1f)
                    val horizontalPad = with(density) { 6.dp.toPx() }
                    val usableW = (totalW - horizontalPad * 2f).coerceAtLeast(1f)
                    val slotW = usableW / DockTabs.size

                    fun posToFloatIndex(x: Float): Float =
                        ((x - horizontalPad) / slotW - 0.5f).coerceIn(0f, (DockTabs.size - 1).toFloat())

                    val startX = down.position.x
                    val initIdx = posToFloatIndex(startX).roundToInt().coerceIn(0, DockTabs.lastIndex)
                    var dragged = false

                    isDragging = true
                    hoverIndex = initIdx
                    scope.launch {
                        lensPos.animateTo(
                            initIdx.toFloat(),
                            spring(dampingRatio = 0.65f, stiffness = 500f)
                        )
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            val finalIdx = hoverIndex.coerceIn(0, DockTabs.lastIndex)
                            isDragging = false
                            if (finalIdx != currentSelectedIndex || !dragged) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(DockTabs[finalIdx].first)
                            }
                            scope.launch {
                                lensPos.animateTo(
                                    finalIdx.toFloat(),
                                    spring(dampingRatio = 0.60f, stiffness = 360f)
                                )
                            }
                            break
                        }

                        if (abs(change.position.x - startX) > viewConfiguration.touchSlop * 0.45f) {
                            dragged = true
                        }
                        if (dragged) {
                            change.consume()
                            val fIdx = posToFloatIndex(change.position.x)
                            scope.launch { lensPos.snapTo(fIdx) }
                            val nearest = fIdx.roundToInt().coerceIn(0, DockTabs.lastIndex)
                            if (nearest != hoverIndex) {
                                hoverIndex = nearest
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
            }
    ) {
        val dockWidth = maxWidth
        val padH = 6.dp
        val slotW = (dockWidth - padH * 2) / DockTabs.size
        val pillW = slotW + dropletWidthExtra
        val pillH = 50.dp + dropletHeightExtra

        // Outer glass capsule dock
        LiquidGlassSurface(
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 31.dp,
            tint = colors.glassChromeTint,
            blurRadius = 22.dp,
            refraction = 10.dp,
            elevation = 14.dp
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }

        // Elastic sliding liquid glass droplet pill (can expand past dock height while dragging)
        val dropletX = with(density) {
            (padH + slotW * lensPos.value - dropletWidthExtra / 2f).toPx()
        }
        val dropletY = with(density) {
            ((62.dp - pillH) / 2f).toPx()
        }
        val dropletShape = RoundedCornerShape(pillH / 2f)
        val dropletRim = remember(colors.isDark) {
            Brush.linearGradient(
                if (colors.isDark) {
                    listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF), Color(0x55FFFFFF))
                } else {
                    listOf(Color(0xF5FFFFFF), Color(0x28000000), Color(0xCCFFFFFF))
                }
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(dropletX.roundToInt(), dropletY.roundToInt()) }
                .width(pillW)
                .height(pillH)
                .shadow(
                    elevation = dropletElevation.dp,
                    shape = dropletShape,
                    ambientColor = colors.glassShadow,
                    spotColor = colors.glassShadow
                )
                .clip(dropletShape)
                .background(
                    brush = Brush.verticalGradient(
                        if (isDragging) {
                            if (colors.isDark) {
                                listOf(Color(0x54FFFFFF), Color(0x22FFFFFF))
                            } else {
                                listOf(Color(0xCCFDFDFE), Color(0x66E4E4EA))
                            }
                        } else {
                            listOf(colors.glassDropletTint, colors.glassDropletTint.copy(alpha = colors.glassDropletTint.alpha * 0.85f))
                        }
                    )
                )
                .border(
                    width = if (isDragging) 1.25.dp else 0.75.dp,
                    brush = dropletRim,
                    shape = dropletShape
                )
        )

        // 5 Icon-Only Slots (magnify icon directly inside liquid lens)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = padH),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            DockTabs.forEachIndexed { idx, (_, iconType) ->
                val dist = abs(lensPos.value - idx)
                val focus = (1f - dist).coerceIn(0f, 1f)
                val scale = 1f + focus * (if (isDragging) 0.24f else 0.08f)
                val active = focus > 0.45f

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    OrinIcon(
                        type = iconType,
                        tint = if (active) colors.textPrimary else colors.textSecondary,
                        size = 22.dp,
                        strokeWidthDp = if (active) 2.1.dp else 1.75.dp,
                        filled = active && iconType != OrinIconType.SETTINGS && iconType != OrinIconType.SLIDERS,
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                }
            }
        }
    }
}
