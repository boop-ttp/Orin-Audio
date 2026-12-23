package com.orin.hires.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.ui.theme.OrinTheme
import kotlin.math.abs

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    val colors = OrinTheme.colors
    Text(
        text = text.uppercase(),
        color = colors.textTertiary,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        modifier = modifier.padding(start = 18.dp, bottom = 8.dp, top = 4.dp)
    )
}

@Composable
fun GroupedInsetCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = OrinTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val rim = remember(colors.glassRimTop, colors.glassRimBottom) {
        Brush.verticalGradient(
            listOf(colors.glassRimTop.copy(alpha = if (colors.isDark) 0.35f else 0.9f), colors.glassRimBottom.copy(alpha = 0.14f))
        )
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 6.dp else 4.dp,
                shape = shape,
                ambientColor = colors.glassShadow.copy(alpha = 0.35f),
                spotColor = colors.glassShadow.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(colors.surfaceCard)
            .border(0.75.dp, rim, shape),
        content = content
    )
}

@Composable
fun InsetDivider(indentStart: Dp = 54.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentStart, end = 16.dp)
            .height(0.6.dp)
            .background(OrinTheme.colors.divider)
    )
}

@Composable
fun StatusPillBadge(
    text: String,
    tint: Color = OrinTheme.colors.textSecondary,
    container: Color = OrinTheme.colors.accentSoft
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            maxLines = 1
        )
    }
}

@Composable
fun GlassRow(
    title: String,
    subtitle: String? = null,
    icon: OrinIconType? = null,
    trailingText: String? = null,
    badgeText: String? = null,
    badgeTint: Color = OrinTheme.colors.textPrimary,
    showChevron: Boolean = false,
    titleColor: Color = OrinTheme.colors.textPrimary,
    onClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = OrinTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier.size(26.dp),
                contentAlignment = Alignment.Center
            ) {
                OrinIcon(type = icon, tint = colors.textPrimary, size = 19.dp, strokeWidthDp = 1.75.dp)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = titleColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (badgeText != null) {
                    Spacer(Modifier.width(8.dp))
                    StatusPillBadge(text = badgeText, tint = badgeTint)
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(10.dp))
            trailingContent()
        } else {
            if (trailingText != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trailingText,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    maxLines = 1
                )
            }
            if (showChevron) {
                Spacer(Modifier.width(6.dp))
                OrinIcon(type = OrinIconType.CHEVRON_RIGHT, tint = colors.textTertiary, size = 15.dp)
            }
        }
    }
}

@Composable
fun PillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.switchOnTrack else colors.switchOffTrack,
        label = "toggleTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 480f),
        label = "toggleThumb"
    )
    val thumbColor = if (checked && colors.isDark) Color.Black else Color.White

    Box(
        modifier = modifier
            .width(46.dp)
            .height(27.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(23.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.chipSelectedFill else colors.chipFill)
            .border(
                width = 0.75.dp,
                color = if (selected) Color.Transparent else colors.divider,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.chipSelectedText else colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun HeroMetricCard(
    eyebrow: String,
    bigValue: String,
    title: String,
    subtitle: String,
    darkStyle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val shape = RoundedCornerShape(24.dp)
    val bg = if (darkStyle) colors.heroDarkBg else colors.surfaceCard
    val mainText = if (darkStyle) colors.heroDarkText else colors.textPrimary
    val subText = if (darkStyle) colors.heroDarkSub else colors.textSecondary
    val rim = if (darkStyle && colors.isDark) Color(0x33FFFFFF) else colors.divider

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.75.dp, rim, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = eyebrow.uppercase(),
            color = subText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
        Column {
            Text(
                text = bigValue,
                color = mainText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                maxLines = 1
            )
            Text(
                text = title,
                color = mainText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Text(
            text = subtitle,
            color = subText,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Scroll-safe horizontal slider:
 * - Yields vertical drags to LazyColumn so scrolling never spikes speaker gain.
 * - Double-tap resets to [defaultValue] with haptic feedback.
 */
@Composable
fun LockedHorizontalSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit = {},
    defaultValue: Float? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentValue by rememberUpdatedState(value)
    val currentRange by rememberUpdatedState(valueRange)
    val onChange by rememberUpdatedState(onValueChange)
    val onFinish by rememberUpdatedState(onValueChangeFinished)
    val currentDefault by rememberUpdatedState(defaultValue)
    val isEnabled by rememberUpdatedState(enabled)

    var dragging by remember { mutableStateOf(false) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val thumbSize by animateDpAsState(
        targetValue = if (dragging) 26.dp else 21.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "sliderThumb"
    )

    val norm = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f))
        .coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!isEnabled) return@awaitEachGesture
                    val startPos = down.position
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val padPx = with(density) { 12.dp.toPx() }
                    val trackW = (widthPx - padPx * 2f).coerceAtLeast(1f)

                    fun mapX(x: Float): Float {
                        val f = ((x - padPx) / trackW).coerceIn(0f, 1f)
                        return currentRange.start + f * (currentRange.endInclusive - currentRange.start)
                    }

                    var lockedHorizontal = false
                    var moved = false
                    var latestVal = currentValue

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break

                        if (!change.pressed) {
                            if (lockedHorizontal) {
                                change.consume()
                                dragging = false
                                onFinish(latestVal)
                            } else if (!moved) {
                                val now = System.currentTimeMillis()
                                val def = currentDefault
                                if (def != null && now - lastTapMs <= viewConfiguration.doubleTapTimeoutMillis) {
                                    lastTapMs = 0L
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onChange(def)
                                    onFinish(def)
                                } else {
                                    lastTapMs = now
                                }
                            }
                            break
                        }

                        val dx = abs(change.position.x - startPos.x)
                        val dy = abs(change.position.y - startPos.y)
                        val slop = viewConfiguration.touchSlop * 0.65f

                        if (!lockedHorizontal) {
                            if (dy > slop && dy > dx * 0.9f) {
                                // Yield completely to parent LazyColumn vertical scroll!
                                break
                            }
                            if (dx > slop && dx > dy * 1.15f) {
                                lockedHorizontal = true
                                moved = true
                                dragging = true
                            }
                        }

                        if (lockedHorizontal) {
                            change.consume()
                            val next = mapX(change.position.x)
                            latestVal = next
                            onChange(next)
                        }
                    }
                    dragging = false
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val usableW = (maxWidth - 24.dp).coerceAtLeast(1.dp)
        // Base track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(colors.divider.copy(alpha = if (colors.isDark) 0.25f else 0.14f))
        )
        // Active track
        Box(
            modifier = Modifier
                .padding(start = 12.dp)
                .width(usableW * norm)
                .height(5.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) colors.accent else colors.textTertiary.copy(alpha = 0.4f)
                )
        )
        // Thumb droplet
        Box(
            modifier = Modifier
                .offset(x = 12.dp + usableW * norm - thumbSize / 2)
                .size(thumbSize)
                .shadow(if (dragging) 8.dp else 3.dp, CircleShape)
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0xFFF5F5F7) else Color.White)
                .border(0.75.dp, colors.divider, CircleShape)
        )
    }
}

@Composable
fun GlassPopoverOverlay(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = OrinTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.28f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 22.dp)
                .clickable(enabled = false) {},
            cornerRadius = 28.dp,
            tint = colors.surfaceElevated,
            blurRadius = 26.dp,
            refraction = 10.dp,
            elevation = 20.dp
        ) {
            Box(modifier = Modifier.padding(20.dp)) {
                content()
            }
        }
    }
}
