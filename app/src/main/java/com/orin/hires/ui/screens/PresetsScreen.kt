package com.orin.hires.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.data.OrinUiState
import com.orin.hires.data.PresetRecord
import com.orin.hires.ui.glass.GlassPopoverOverlay
import com.orin.hires.ui.glass.GlassRow
import com.orin.hires.ui.glass.GroupedInsetCard
import com.orin.hires.ui.glass.InsetDivider
import com.orin.hires.ui.glass.OrinIcon
import com.orin.hires.ui.glass.OrinIconType
import com.orin.hires.ui.glass.SectionHeader
import com.orin.hires.ui.theme.OrinTheme

@Composable
fun PresetsScreen(
    state: OrinUiState,
    bottomPadding: Dp,
    onLoadPreset: (PresetRecord) -> Unit,
    onSaveNew: (String, String) -> Unit,
    onRename: (Int, String) -> Unit,
    onDelete: (Int) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val colors = OrinTheme.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var query by remember { mutableStateOf("") }
    var showCreateSheet by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<PresetRecord?>(null) }

    val filtered = remember(state.presets, query) {
        if (query.isBlank()) state.presets
        else state.presets.filter {
            it.name.contains(query, ignoreCase = true) || it.note.contains(query, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preset",
                        color = colors.textPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.chipSelectedFill)
                            .clickable { showCreateSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        OrinIcon(OrinIconType.PLUS, tint = colors.chipSelectedText, size = 18.dp, strokeWidthDp = 2.1.dp)
                    }
                }
            }

            // Rounded search pill matching reference Settings/Library screen
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surfaceCard)
                        .border(0.75.dp, colors.divider, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrinIcon(OrinIconType.SEARCH, tint = colors.textTertiary, size = 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Tìm preset", color = colors.textTertiary, fontSize = 14.5.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.5.sp),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        OrinIcon(
                            OrinIconType.CLOSE,
                            tint = colors.textSecondary,
                            size = 15.dp,
                            modifier = Modifier.clickable { query = "" }
                        )
                    }
                }
            }

            item {
                Column {
                    SectionHeader("Bộ cấu hình (${filtered.size})")
                    GroupedInsetCard {
                        if (filtered.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Chưa có preset phù hợp", color = colors.textSecondary, fontSize = 13.5.sp)
                            }
                        } else {
                            filtered.forEachIndexed { i, preset ->
                                val active = preset.id == state.activePresetId
                                GlassRow(
                                    title = preset.name,
                                    subtitle = preset.note.ifBlank { "HPF ${preset.effects.hpfFreqHz} Hz · Lưu Flash S3" },
                                    icon = OrinIconType.LAYERS,
                                    badgeText = if (active) "ĐANG DÙNG" else null,
                                    onClick = { onLoadPreset(preset) },
                                    trailingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable { editingPreset = preset },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            OrinIcon(OrinIconType.EDIT, tint = colors.textSecondary, size = 16.dp)
                                        }
                                    }
                                )
                                if (i < filtered.lastIndex) InsetDivider()
                            }
                        }
                    }
                }
            }

            item {
                Column {
                    SectionHeader("Sao lưu điện thoại")
                    GroupedInsetCard {
                        GlassRow(
                            title = "Xuất file JSON dự phòng",
                            subtitle = "Lưu toàn bộ EQ và hiệu ứng vào bộ nhớ máy",
                            icon = OrinIconType.DOWNLOAD,
                            showChevron = true,
                            onClick = onExportBackup
                        )
                        InsetDivider()
                        GlassRow(
                            title = "Nhập file JSON",
                            subtitle = "Khôi phục danh sách preset đã lưu",
                            icon = OrinIconType.UPLOAD,
                            showChevron = true,
                            onClick = onImportBackup
                        )
                    }
                }
            }
        }

        if (showCreateSheet) {
            var name by remember { mutableStateOf("") }
            var note by remember { mutableStateOf("") }
            GlassPopoverOverlay(onDismiss = { showCreateSheet = false }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Lưu preset mới", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Lưu 30 cần EQ và toàn bộ 4 hiệu ứng + limiter hiện tại.", color = colors.textSecondary, fontSize = 12.5.sp)
                    GlassTextInput(value = name, onValueChange = { name = it }, placeholder = "Tên preset (vd: Phòng ngủ tối)")
                    GlassTextInput(value = note, onValueChange = { note = it }, placeholder = "Ghi chú ngắn (tùy chọn)")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.accentSoft)
                                .clickable { showCreateSheet = false }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Hủy", color = colors.textPrimary, fontWeight = FontWeight.Medium) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.chipSelectedFill)
                                .clickable {
                                    if (name.isNotBlank()) {
                                        onSaveNew(name, note)
                                        showCreateSheet = false
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Lưu", color = colors.chipSelectedText, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        val edit = editingPreset
        if (edit != null) {
            var name by remember(edit.id) { mutableStateOf(edit.name) }
            GlassPopoverOverlay(onDismiss = { editingPreset = null }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Quản lý preset", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    GlassTextInput(value = name, onValueChange = { name = it }, placeholder = "Tên mới")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.danger.copy(alpha = 0.14f))
                                .clickable {
                                    onDelete(edit.id)
                                    editingPreset = null
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OrinIcon(OrinIconType.TRASH, tint = colors.danger, size = 15.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("Xóa", color = colors.danger, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.chipSelectedFill)
                                .clickable {
                                    onRename(edit.id, name)
                                    editingPreset = null
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Lưu tên mới", color = colors.chipSelectedText, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GlassTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val colors = OrinTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.accentSoft)
            .border(0.75.dp, colors.divider, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = colors.textTertiary, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.5.sp),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
