package com.orin.hires.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.core.ble.BleConnectionPhase
import com.orin.hires.core.protocol.OrinProtocol
import com.orin.hires.data.OrinTab
import com.orin.hires.data.OrinUiState
import com.orin.hires.data.PresetRecord
import com.orin.hires.ui.components.FftSpectrumView
import com.orin.hires.ui.components.OutputMeterRow
import com.orin.hires.ui.glass.GlassChip
import com.orin.hires.ui.glass.GlassRow
import com.orin.hires.ui.glass.GroupedInsetCard
import com.orin.hires.ui.glass.InsetDivider
import com.orin.hires.ui.glass.OrinIcon
import com.orin.hires.ui.glass.OrinIconType
import com.orin.hires.ui.glass.SectionHeader
import com.orin.hires.ui.glass.StatusPillBadge
import com.orin.hires.ui.theme.OrinTheme
import java.util.Locale

@Composable
fun OverviewScreen(
    state: OrinUiState,
    bottomPadding: Dp,
    onToggleRaw: (Boolean) -> Unit,
    onToggleHpf: (Boolean) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
    onToggleWidener: (Boolean) -> Unit,
    onToggleReverb: (Boolean) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onMediaControl: (Int) -> Unit,
    onLoadPreset: (PresetRecord) -> Unit,
    onOpenTab: (OrinTab) -> Unit,
    onOpenSystemConnect: () -> Unit
) {
    val colors = OrinTheme.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val (connLabel, connTint) = when {
        state.demoMode -> "DEMO" to colors.warning
        state.blePhase == BleConnectionPhase.READY -> "ĐÃ KẾT NỐI" to colors.positive
        state.blePhase == BleConnectionPhase.SYNCING -> "ĐỒNG BỘ" to colors.warning
        state.blePhase == BleConnectionPhase.CONNECTING || state.blePhase == BleConnectionPhase.NEGOTIATING -> "ĐANG NỐI" to colors.warning
        state.blePhase == BleConnectionPhase.OTA_HANDOFF -> "OTA WIFI" to colors.warning
        else -> "CHƯA NỐI" to colors.textSecondary
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = topInset + 14.dp,
            bottom = bottomPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Tổng quan",
                        color = colors.textPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                    Text(
                        text = state.boardInfo.audioBtName,
                        color = colors.textSecondary,
                        fontSize = 13.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceCard)
                        .clickable(onClick = onOpenSystemConnect)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(connTint)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = connLabel,
                            color = colors.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
            }
        }

        // Live FFT + OUT L / R
        item {
            GroupedInsetCard(cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Phổ tần & Ngõ ra",
                            color = colors.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPillBadge(
                            text = if (state.rawMode) "RAW · VẪN ĐO" else "DSP ACTIVE",
                            tint = if (state.rawMode) colors.warning else colors.textPrimary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    FftSpectrumView(bins = state.fftBins, rawMode = state.rawMode, height = 116.dp)
                    Spacer(Modifier.height(14.dp))
                    OutputMeterRow("OUT L", state.outLeftDbfs, state.outLeftHoldDbfs)
                    Spacer(Modifier.height(8.dp))
                    OutputMeterRow("OUT R", state.outRightDbfs, state.outRightHoldDbfs)
                }
            }
        }

        // Quick horizontal toggle chips (matches reference video chip bar)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip("Raw Mode", state.rawMode, onClick = { onToggleRaw(!state.rawMode) })
                GlassChip("Cắt bass", state.effects.hpfEnabled, onClick = { onToggleHpf(!state.effects.hpfEnabled) })
                GlassChip("Bù bass", state.effects.loudnessEnabled, onClick = { onToggleLoudness(!state.effects.loudnessEnabled) })
                GlassChip("Không gian", state.effects.widenerEnabled, onClick = { onToggleWidener(!state.effects.widenerEnabled) })
                GlassChip("Tạo vang", state.effects.reverbEnabled, onClick = { onToggleReverb(!state.effects.reverbEnabled) })
                GlassChip("Limiter", state.effects.limiterEnabled, onClick = { onToggleLimiter(!state.effects.limiterEnabled) })
            }
        }

        // Live 2-column metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompactStatCard(
                        label = "CODEC",
                        value = state.codec,
                        sub = if (state.isConnectedOrDemo) "${state.sampleRateHz / 1000} kHz" else "Chưa nhận luồng",
                        modifier = Modifier.weight(1f)
                    )
                    CompactStatCard(
                        label = "AVRCP VOL",
                        value = if (state.isConnectedOrDemo) "${state.avrcpVolume}/127" else "—",
                        sub = if (state.effects.loudnessEnabled && state.loudnessBoostDb > 0.05f) {
                            String.format(Locale.US, "Bù +%.1f dB", state.loudnessBoostDb)
                        } else {
                            "Không bù trầm"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompactStatCard(
                        label = "CORE 1 DSP",
                        value = if (state.isConnectedOrDemo) "${state.cpuCore1Pct}%" else "—",
                        sub = if (state.isConnectedOrDemo) "PSRAM ${state.freePsramKb / 1024} MB" else "ESP32-S3-N16R8",
                        modifier = Modifier.weight(1f)
                    )
                    CompactStatCard(
                        label = "UART CRC8",
                        value = if (state.isConnectedOrDemo) (if (state.wroomLinked) "OK" else "MẤT LINK") else "—",
                        sub = "Lỗi gói: ${state.uartCrcErrors}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Playback transport bar (includes Prev)
        item {
            GroupedInsetCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Phát nhạc Bluetooth", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (state.wroomLinked) "Chuyển tiếp S3 → WROOM" else "Chờ liên kết WROOM",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundIconBtn(OrinIconType.PREV) { onMediaControl(OrinProtocol.MEDIA_PREV) }
                        RoundIconBtn(
                            if (state.isPlaying) OrinIconType.PAUSE else OrinIconType.PLAY,
                            prominent = true
                        ) { onMediaControl(OrinProtocol.MEDIA_PLAY_PAUSE) }
                        RoundIconBtn(OrinIconType.NEXT) { onMediaControl(OrinProtocol.MEDIA_NEXT) }
                    }
                }
            }
        }

        // Limiter & protection status
        item {
            GroupedInsetCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bảo vệ ngõ ra · Soft Limiter", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (state.effects.limiterEnabled) {
                                String.format(Locale.US, "GR %.1f dB", state.limiterGrDb)
                            } else {
                                "Đã tắt"
                            },
                            color = if (state.limiterGrDb < -2.5f) colors.warning else colors.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val grNorm = ((-state.limiterGrDb) / 12f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.divider.copy(alpha = 0.2f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(grNorm)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (grNorm > 0.45f) colors.warning else colors.accent)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = String.format(Locale.US, "Trần %.1f dB · Hạn chế hụt bass khi đánh lớn", state.effects.limiterCeilingDb),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Recent presets
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Preset nhanh")
                    Text(
                        text = "Tất cả",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable { onOpenTab(OrinTab.PRESETS) }
                            .padding(end = 10.dp, bottom = 6.dp)
                    )
                }
                GroupedInsetCard {
                    val items = state.presets.take(4)
                    items.forEachIndexed { idx, preset ->
                        GlassRow(
                            title = preset.name,
                            subtitle = preset.note.ifBlank { "Lưu trên Flash NVS" },
                            icon = OrinIconType.LAYERS,
                            badgeText = if (preset.id == state.activePresetId) "ĐANG DÙNG" else null,
                            showChevron = true,
                            onClick = { onLoadPreset(preset) }
                        )
                        if (idx < items.lastIndex) InsetDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactStatCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    GroupedInsetCard(modifier = modifier, cornerRadius = 22.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                color = colors.textTertiary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                color = colors.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoundIconBtn(
    icon: OrinIconType,
    prominent: Boolean = false,
    onClick: () -> Unit
) {
    val colors = OrinTheme.colors
    Box(
        modifier = Modifier
            .size(if (prominent) 42.dp else 36.dp)
            .clip(CircleShape)
            .background(if (prominent) colors.accent else colors.accentSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        OrinIcon(
            type = icon,
            tint = if (prominent) colors.chipSelectedText else colors.textPrimary,
            size = if (prominent) 17.dp else 15.dp
        )
    }
}
