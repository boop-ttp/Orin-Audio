package com.orin.hires.ui.screens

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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.data.OrinUiState
import com.orin.hires.ui.components.HpfMiniGraph
import com.orin.hires.ui.glass.GroupedInsetCard
import com.orin.hires.ui.glass.LockedHorizontalSlider
import com.orin.hires.ui.glass.PillToggle
import com.orin.hires.ui.glass.StatusPillBadge
import com.orin.hires.ui.theme.OrinTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EffectsScreen(
    state: OrinUiState,
    bottomPadding: Dp,
    onUpdateHpf: (Boolean, Int, Int, Boolean) -> Unit,
    onUpdateLoudness: (Boolean, Int, Boolean) -> Unit,
    onUpdateWidener: (Boolean, Int, Boolean) -> Unit,
    onUpdateReverb: (Boolean, Int, Boolean) -> Unit,
    onUpdateLimiter: (Boolean, Float, Boolean) -> Unit
) {
    val colors = OrinTheme.colors
    val fx = state.effects
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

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
        item {
            Column(modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
                Text(
                    text = "Hiệu ứng",
                    color = colors.textPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                Text(
                    text = if (state.rawMode) "Đang bật Raw Mode — tạm bỏ qua DSP" else "Vuốt dọc cuộn · kéo ngang chỉnh · chạm đúp đặt lại",
                    color = if (state.rawMode) colors.warning else colors.textSecondary,
                    fontSize = 12.5.sp
                )
            }
        }

        // 1. Cắt bass (1 - 150 Hz)
        item {
            GroupedInsetCard(cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cắt bass", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Dải 1 – 150 Hz · dưới 15 Hz tự bypass mượt", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        PillToggle(
                            checked = fx.hpfEnabled,
                            onCheckedChange = { onUpdateHpf(it, fx.hpfFreqHz, fx.hpfSlopeDb, true) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HpfMiniGraph(freqHz = fx.hpfFreqHz, slopeDb = fx.hpfSlopeDb, enabled = fx.hpfEnabled)
                    Spacer(Modifier.height(12.dp))
                    SliderLabelRow(
                        "Tần số cắt",
                        if (fx.hpfFreqHz < 15) "${fx.hpfFreqHz} Hz (bypass)" else "${fx.hpfFreqHz} Hz"
                    )
                    LockedHorizontalSlider(
                        value = fx.hpfFreqHz.toFloat(),
                        valueRange = 1f..150f,
                        defaultValue = 35f,
                        enabled = fx.hpfEnabled,
                        onValueChange = { onUpdateHpf(fx.hpfEnabled, it.roundToInt(), fx.hpfSlopeDb, false) },
                        onValueChangeFinished = { onUpdateHpf(fx.hpfEnabled, it.roundToInt(), fx.hpfSlopeDb, true) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(12, 24).forEach { slope ->
                            val selected = fx.hpfSlopeDb == slope
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) colors.chipSelectedFill else colors.accentSoft)
                                    .clickable { onUpdateHpf(fx.hpfEnabled, fx.hpfFreqHz, slope, true) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$slope dB/oct",
                                    color = if (selected) colors.chipSelectedText else colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Bù bass khi mở nhỏ (theo AVRCP volume từ WROOM)
        item {
            GroupedInsetCard(cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bù bass động", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Tự bù theo AVRCP Volume từ WROOM", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        PillToggle(
                            checked = fx.loudnessEnabled,
                            onCheckedChange = { onUpdateLoudness(it, fx.loudnessPct, true) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPillBadge("VOL THÔ: ${if (state.isConnectedOrDemo) "${state.avrcpVolume}/127" else "—"}")
                        StatusPillBadge(
                            text = if (fx.loudnessEnabled) String.format(Locale.US, "ĐANG BÙ +%.1f dB", state.loudnessBoostDb) else "TẮT",
                            tint = colors.textPrimary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SliderLabelRow("Cường độ bù", "${fx.loudnessPct}%")
                    LockedHorizontalSlider(
                        value = fx.loudnessPct.toFloat(),
                        valueRange = 0f..100f,
                        defaultValue = 65f,
                        enabled = fx.loudnessEnabled,
                        onValueChange = { onUpdateLoudness(fx.loudnessEnabled, it.roundToInt(), false) },
                        onValueChangeFinished = { onUpdateLoudness(fx.loudnessEnabled, it.roundToInt(), true) }
                    )
                }
            }
        }

        // 3. Mở rộng không gian (M/S > 150 Hz)
        item {
            val widthFactor = 1f + (fx.widenerPct / 100f) * 0.6f
            GroupedInsetCard(cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mở rộng không gian", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Mid-Side trên 150 Hz · giữ bass mono", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        PillToggle(
                            checked = fx.widenerEnabled,
                            onCheckedChange = { onUpdateWidener(it, fx.widenerPct, true) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SliderLabelRow(
                        "Độ rộng",
                        String.format(Locale.US, "%d%% (%.2fx)", fx.widenerPct, widthFactor)
                    )
                    LockedHorizontalSlider(
                        value = fx.widenerPct.toFloat(),
                        valueRange = 0f..100f,
                        defaultValue = 25f,
                        enabled = fx.widenerEnabled,
                        onValueChange = { onUpdateWidener(fx.widenerEnabled, it.roundToInt(), false) },
                        onValueChangeFinished = { onUpdateWidener(fx.widenerEnabled, it.roundToInt(), true) }
                    )
                }
            }
        }

        // 4. Tạo vang nghe nhạc (Tối giản: chỉ Bật/Tắt + Độ vang)
        item {
            GroupedInsetCard(cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tạo vang", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Nghe nhạc · lọc ấm 250 Hz – 5 kHz", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        PillToggle(
                            checked = fx.reverbEnabled,
                            onCheckedChange = { onUpdateReverb(it, fx.reverbPct, true) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SliderLabelRow("Độ vang", "${fx.reverbPct}%")
                    LockedHorizontalSlider(
                        value = fx.reverbPct.toFloat(),
                        valueRange = 0f..100f,
                        defaultValue = 25f,
                        enabled = fx.reverbEnabled,
                        onValueChange = { onUpdateReverb(fx.reverbEnabled, it.roundToInt(), false) },
                        onValueChangeFinished = { onUpdateReverb(fx.reverbEnabled, it.roundToInt(), true) }
                    )
                }
            }
        }

        // 5. Soft Limiter
        item {
            GroupedInsetCard(cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Soft Limiter", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Chặn đỉnh tránh vỡ tiếng khi cộng hưởng +15 dB", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        PillToggle(
                            checked = fx.limiterEnabled,
                            onCheckedChange = { onUpdateLimiter(it, fx.limiterCeilingDb, true) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SliderLabelRow("Trần giới hạn", String.format(Locale.US, "%.1f dB", fx.limiterCeilingDb))
                    LockedHorizontalSlider(
                        value = fx.limiterCeilingDb,
                        valueRange = -6f..0f,
                        defaultValue = -0.5f,
                        enabled = fx.limiterEnabled,
                        onValueChange = { onUpdateLimiter(fx.limiterEnabled, it, false) },
                        onValueChangeFinished = { onUpdateLimiter(fx.limiterEnabled, it, true) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Mức nén thực tế", color = colors.textTertiary, fontSize = 11.5.sp)
                        Text(String.format(Locale.US, "%.1f dB", state.limiterGrDb), color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    val norm = ((-state.limiterGrDb) / 12f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(colors.divider.copy(alpha = 0.2f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(norm)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(if (norm > 0.45f) colors.warning else colors.accent)
                        )
                    }
                }
            }
        }
    }
}
