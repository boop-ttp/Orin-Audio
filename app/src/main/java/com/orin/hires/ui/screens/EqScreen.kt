package com.orin.hires.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.core.protocol.EqBand
import com.orin.hires.core.protocol.TestEqState
import com.orin.hires.data.OrinUiState
import com.orin.hires.data.formatFreq
import com.orin.hires.data.formatGain
import com.orin.hires.ui.components.EqResponseGraph
import com.orin.hires.ui.glass.GlassPopoverOverlay
import com.orin.hires.ui.glass.GroupedInsetCard
import com.orin.hires.ui.glass.InsetDivider
import com.orin.hires.ui.glass.LiquidGlassSurface
import com.orin.hires.ui.glass.LockedHorizontalSlider
import com.orin.hires.ui.glass.OrinIcon
import com.orin.hires.ui.glass.OrinIconType
import com.orin.hires.ui.glass.PillToggle
import com.orin.hires.ui.glass.SectionHeader
import com.orin.hires.ui.glass.StatusPillBadge
import com.orin.hires.ui.theme.OrinTheme
import java.util.Locale
import kotlin.math.abs

private data class BandGroup(val title: String, val indices: IntRange)

private val EqGroups = listOf(
    BandGroup("Siêu trầm · 25 – 63 Hz", 0..4),
    BandGroup("Bass · 80 – 250 Hz", 5..10),
    BandGroup("Mid · 315 – 1.25 kHz (cộng hưởng 500–1k)", 11..17),
    BandGroup("High-Mid · 1.6 – 5 kHz", 18..23),
    BandGroup("Treble · 6.3 – 20 kHz", 24..29)
)

@Composable
fun EqScreen(
    state: OrinUiState,
    bottomPadding: Dp,
    onSelectBand: (Int?) -> Unit,
    onUpdateBand: (EqBand, Boolean) -> Unit,
    onResetBand: (Int) -> Unit,
    onUpdateTestEq: (TestEqState, Boolean) -> Unit,
    onApplyTestEq: () -> Unit,
    onToggleRaw: (Boolean) -> Unit
) {
    val colors = OrinTheme.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val listState = rememberLazyListState()

    val showPinnedMini by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 1 ||
                (listState.firstVisibleItemIndex == 1 && listState.firstVisibleItemScrollOffset > 180)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topInset + 14.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Item 0: Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "EQ 30 cần",
                            color = colors.textPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp
                        )
                        Text(
                            text = "Đồ thị chỉ quan sát · chạm từng nút để chỉnh",
                            color = colors.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (state.rawMode) colors.chipSelectedFill else colors.surfaceCard)
                            .clickable { onToggleRaw(!state.rawMode) }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (state.rawMode) "RAW ON" else "RAW",
                            color = if (state.rawMode) colors.chipSelectedText else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Item 1: Read-only full EQ graph
            item {
                GroupedInsetCard(cornerRadius = 26.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Đáp tuyến tổng hợp", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            StatusPillBadge(
                                text = "CHẶN KÉO ĐỒ THỊ",
                                tint = colors.textSecondary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        EqResponseGraph(
                            bands = state.bands,
                            selectedBandIndex = state.selectedBandIndex,
                            testEq = state.testEq,
                            hpfEnabled = state.effects.hpfEnabled,
                            hpfFreqHz = state.effects.hpfFreqHz,
                            hpfSlopeDb = state.effects.hpfSlopeDb,
                            loudnessBoostDb = if (state.effects.loudnessEnabled) state.loudnessBoostDb else 0f,
                            rawMode = state.rawMode,
                            compact = false
                        )
                    }
                }
            }

            // Item 2: Independent Test EQ bar (+15 dB max)
            item {
                val test = state.testEq
                GroupedInsetCard(cornerRadius = 24.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Thanh Test EQ", color = colors.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Dò cộng hưởng độc lập · tối đa +15 dB", color = colors.textSecondary, fontSize = 12.sp)
                            }
                            PillToggle(
                                checked = test.enabled,
                                onCheckedChange = { onUpdateTestEq(test.copy(enabled = it), true) }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        SliderLabelRow("Tần số", "${formatFreq(test.freqHz)} Hz")
                        LockedHorizontalSlider(
                            value = kotlin.math.ln(test.freqHz.coerceIn(20f, 20000f)),
                            valueRange = kotlin.math.ln(20f)..kotlin.math.ln(20000f),
                            defaultValue = kotlin.math.ln(800f),
                            onValueChange = { onUpdateTestEq(test.copy(freqHz = kotlin.math.exp(it)), false) },
                            onValueChangeFinished = { onUpdateTestEq(test.copy(freqHz = kotlin.math.exp(it)), true) }
                        )
                        Spacer(Modifier.height(6.dp))
                        SliderLabelRow("Độ rộng Q", String.format(Locale.US, "%.2f", test.q))
                        LockedHorizontalSlider(
                            value = test.q,
                            valueRange = 0.3f..12f,
                            defaultValue = 2.5f,
                            onValueChange = { onUpdateTestEq(test.copy(q = it), false) },
                            onValueChangeFinished = { onUpdateTestEq(test.copy(q = it), true) }
                        )
                        Spacer(Modifier.height(6.dp))
                        SliderLabelRow("Gain", "${formatGain(test.gainDb)} dB")
                        LockedHorizontalSlider(
                            value = test.gainDb,
                            valueRange = -15f..15f,
                            defaultValue = 0f,
                            onValueChange = { onUpdateTestEq(test.copy(gainDb = it), false) },
                            onValueChangeFinished = { onUpdateTestEq(test.copy(gainDb = it), true) }
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.accentSoft)
                                    .clickable { onUpdateTestEq(TestEqState(), true) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Đặt lại", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.chipSelectedFill)
                                    .clickable(onClick = onApplyTestEq)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Áp vào cần gần nhất", color = colors.chipSelectedText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 30 EQ Bands grouped vertically (all keep Hz / Q / Gain visible)
            EqGroups.forEach { group ->
                item {
                    Column {
                        SectionHeader(group.title)
                        GroupedInsetCard {
                            val list = group.indices.toList()
                            list.forEachIndexed { pos, idx ->
                                val band = state.bands[idx]
                                EqBandRow(
                                    band = band,
                                    selected = idx == state.selectedBandIndex,
                                    onClick = { onSelectBand(idx) }
                                )
                                if (pos < list.lastIndex) InsetDivider(indentStart = 16.dp)
                            }
                        }
                    }
                }
            }
        }

        // Pinned floating Liquid Glass mini graph when scrolled down
        AnimatedVisibility(
            visible = showPinnedMini,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topInset + 8.dp, start = 16.dp, end = 16.dp)
        ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                tint = colors.glassChromeTint,
                blurRadius = 22.dp,
                refraction = 9.dp,
                elevation = 12.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Đáp tuyến 30 cần", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (state.rawMode) "RAW MODE" else "MAX +15 dB",
                            color = if (state.rawMode) colors.warning else colors.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    EqResponseGraph(
                        bands = state.bands,
                        selectedBandIndex = state.selectedBandIndex,
                        testEq = state.testEq,
                        hpfEnabled = state.effects.hpfEnabled,
                        hpfFreqHz = state.effects.hpfFreqHz,
                        hpfSlopeDb = state.effects.hpfSlopeDb,
                        loudnessBoostDb = if (state.effects.loudnessEnabled) state.loudnessBoostDb else 0f,
                        rawMode = state.rawMode,
                        compact = true
                    )
                }
            }
        }

        // Edit Sheet for selected EQ band (prevents accidental scroll jumps)
        val selIdx = state.selectedBandIndex
        if (selIdx != null && selIdx in state.bands.indices) {
            val band = state.bands[selIdx]
            GlassPopoverOverlay(onDismiss = { onSelectBand(null) }) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Cần #${band.index + 1} · ${formatFreq(band.freqHz)} Hz",
                                color = colors.textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Chạm đúp thanh trượt để đặt lại mặc định",
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        PillToggle(
                            checked = band.enabled,
                            onCheckedChange = { onUpdateBand(band.copy(enabled = it), true) }
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    EqResponseGraph(
                        bands = state.bands,
                        selectedBandIndex = selIdx,
                        testEq = state.testEq,
                        hpfEnabled = state.effects.hpfEnabled,
                        hpfFreqHz = state.effects.hpfFreqHz,
                        hpfSlopeDb = state.effects.hpfSlopeDb,
                        loudnessBoostDb = if (state.effects.loudnessEnabled) state.loudnessBoostDb else 0f,
                        rawMode = state.rawMode,
                        compact = true
                    )

                    Spacer(Modifier.height(14.dp))
                    SliderLabelRow("Gain", "${formatGain(band.gainDb)} dB")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StepBtn(OrinIconType.MINUS) {
                            onUpdateBand(band.copy(gainDb = (band.gainDb - 0.5f).coerceIn(-15f, 15f)), true)
                        }
                        LockedHorizontalSlider(
                            value = band.gainDb,
                            valueRange = -15f..15f,
                            defaultValue = 0f,
                            onValueChange = { onUpdateBand(band.copy(gainDb = it), false) },
                            onValueChangeFinished = { onUpdateBand(band.copy(gainDb = it), true) },
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                        )
                        StepBtn(OrinIconType.PLUS) {
                            onUpdateBand(band.copy(gainDb = (band.gainDb + 0.5f).coerceIn(-15f, 15f)), true)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    SliderLabelRow("Tần số", "${formatFreq(band.freqHz)} Hz")
                    LockedHorizontalSlider(
                        value = kotlin.math.ln(band.freqHz.coerceIn(20f, 20000f)),
                        valueRange = kotlin.math.ln(20f)..kotlin.math.ln(20000f),
                        defaultValue = kotlin.math.ln(com.orin.hires.core.protocol.OrinProtocol.ISO_30_FREQS[selIdx]),
                        onValueChange = { onUpdateBand(band.copy(freqHz = kotlin.math.exp(it)), false) },
                        onValueChangeFinished = { onUpdateBand(band.copy(freqHz = kotlin.math.exp(it)), true) }
                    )

                    Spacer(Modifier.height(10.dp))
                    SliderLabelRow("Q", String.format(Locale.US, "%.2f", band.q))
                    LockedHorizontalSlider(
                        value = band.q,
                        valueRange = 0.3f..12f,
                        defaultValue = 2.0f,
                        onValueChange = { onUpdateBand(band.copy(q = it), false) },
                        onValueChangeFinished = { onUpdateBand(band.copy(q = it), true) }
                    )

                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.accentSoft)
                                .clickable { onResetBand(selIdx) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Đặt lại", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.chipSelectedFill)
                                .clickable { onSelectBand(null) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Xong", color = colors.chipSelectedText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqBandRow(
    band: EqBand,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = OrinTheme.colors
    val alpha = if (band.enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) colors.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${band.index + 1}".padStart(2, '0'),
            color = colors.textTertiary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${formatFreq(band.freqHz)} Hz",
                color = colors.textPrimary.copy(alpha = alpha),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = String.format(Locale.US, "Q %.2f", band.q),
                color = colors.textSecondary.copy(alpha = alpha),
                fontSize = 11.5.sp
            )
        }
        // Compact centered gain meter bar
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(colors.divider.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            val mag = (abs(band.gainDb) / 15f).coerceIn(0f, 1f)
            if (mag > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(mag)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (band.enabled) colors.accent else colors.textTertiary)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "${formatGain(band.gainDb)} dB",
            color = if (abs(band.gainDb) > 0.05f && band.enabled) colors.textPrimary else colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(62.dp)
        )
    }
}

@Composable
internal fun SliderLabelRow(label: String, value: String) {
    val colors = OrinTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = colors.textSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Text(value, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StepBtn(icon: OrinIconType, onClick: () -> Unit) {
    val colors = OrinTheme.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(colors.accentSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        OrinIcon(type = icon, tint = colors.textPrimary, size = 14.dp, strokeWidthDp = 2.0.dp)
    }
}
