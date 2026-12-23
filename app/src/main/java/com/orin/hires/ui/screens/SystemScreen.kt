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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orin.hires.BuildConfig
import com.orin.hires.core.ble.BleConnectionPhase
import com.orin.hires.core.protocol.OrinPayloads
import com.orin.hires.core.protocol.OrinProtocol
import com.orin.hires.data.OrinUiState
import com.orin.hires.data.SystemSubPage
import com.orin.hires.data.ThemeMode
import com.orin.hires.ui.glass.FloatingBackButton
import com.orin.hires.ui.glass.GlassPopoverOverlay
import com.orin.hires.ui.glass.GlassRow
import com.orin.hires.ui.glass.GroupedInsetCard
import com.orin.hires.ui.glass.HeroMetricCard
import com.orin.hires.ui.glass.InsetDivider
import com.orin.hires.ui.glass.OrinIcon
import com.orin.hires.ui.glass.OrinIconType
import com.orin.hires.ui.glass.PillToggle
import com.orin.hires.ui.glass.SectionHeader
import com.orin.hires.ui.glass.StatusPillBadge
import com.orin.hires.ui.theme.OrinTheme

@Composable
fun SystemScreen(
    state: OrinUiState,
    bottomPadding: Dp,
    openScannerOnEntry: Boolean,
    onConsumeOpenScanner: () -> Unit,
    onOpenSubPage: (SystemSubPage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onRequestPermissions: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectTo: (String) -> Unit,
    onDisconnect: () -> Unit,
    onForgetSaved: () -> Unit,
    onSyncAll: () -> Unit,
    onRenameAudioBt: (String) -> Unit,
    onRenameBleCtrl: (String) -> Unit,
    onSetOtaEndpoint: (String) -> Unit,
    onEnterOtaMode: () -> Unit,
    onPickOtaBinary: () -> Unit,
    onResetFactory: () -> Unit,
    onToggleDemo: (Boolean) -> Unit
) {
    when (state.systemSubPage) {
        SystemSubPage.MAIN -> SystemMainPage(
            state = state,
            bottomPadding = bottomPadding,
            openScannerOnEntry = openScannerOnEntry,
            onConsumeOpenScanner = onConsumeOpenScanner,
            onOpenSubPage = onOpenSubPage,
            onSetThemeMode = onSetThemeMode,
            onRequestPermissions = onRequestPermissions,
            onStartScan = onStartScan,
            onStopScan = onStopScan,
            onConnectTo = onConnectTo,
            onDisconnect = onDisconnect,
            onForgetSaved = onForgetSaved,
            onSyncAll = onSyncAll,
            onRenameAudioBt = onRenameAudioBt,
            onRenameBleCtrl = onRenameBleCtrl,
            onSetOtaEndpoint = onSetOtaEndpoint,
            onEnterOtaMode = onEnterOtaMode,
            onPickOtaBinary = onPickOtaBinary,
            onResetFactory = onResetFactory,
            onToggleDemo = onToggleDemo
        )
        SystemSubPage.S3_INFO -> HardwareInfoPage(
            title = "ESP32-S3 (Core DSP)",
            bottomPadding = bottomPadding,
            onBack = { onOpenSubPage(SystemSubPage.MAIN) }
        ) {
            SectionHeader("Thông số mạch")
            GroupedInsetCard {
                GlassRow("Mã chip", trailingText = state.boardInfo.s3Chip)
                InsetDivider(16.dp)
                GlassRow("Flash / PSRAM", trailingText = "${state.boardInfo.flashMb} MB / ${state.boardInfo.psramMb} MB OPI")
                InsetDivider(16.dp)
                GlassRow("Firmware S3", trailingText = state.boardInfo.s3Fw)
                InsetDivider(16.dp)
                GlassRow("Tên điều khiển BLE", trailingText = state.boardInfo.bleCtrlName)
                InsetDivider(16.dp)
                GlassRow("MTU đàm phán", trailingText = "${state.bleMtu} byte")
                InsetDivider(16.dp)
                GlassRow("Tải Core 1 DSP", trailingText = if (state.isConnectedOrDemo) "${state.cpuCore1Pct}%" else "—")
                InsetDivider(16.dp)
                GlassRow("Heap / PSRAM trống", trailingText = if (state.isConnectedOrDemo) "${state.freeHeapKb} KB / ${state.freePsramKb / 1024} MB" else "—")
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("Sơ đồ chân đang hàn")
            GroupedInsetCard {
                GlassRow("WROOM GPIO 27 → S3 GPIO 4", subtitle = "I2S BCK đầu vào")
                InsetDivider(16.dp)
                GlassRow("WROOM GPIO 26 → S3 GPIO 5", subtitle = "I2S WS / LRCK đầu vào")
                InsetDivider(16.dp)
                GlassRow("WROOM GPIO 25 → S3 GPIO 6", subtitle = "I2S DOUT → DIN đầu vào")
                InsetDivider(16.dp)
                GlassRow("WROOM GPIO 4 → S3 GPIO 18", subtitle = "Đường điều khiển UART")
                InsetDivider(16.dp)
                GlassRow("S3 GPIO 8 → WROOM GPIO 16", subtitle = "Tùy chọn hàn thêm cho UART 2 chiều chuẩn")
            }
        }
        SystemSubPage.WROOM_INFO -> HardwareInfoPage(
            title = "ESP32-WROOM (BT Audio)",
            bottomPadding = bottomPadding,
            onBack = { onOpenSubPage(SystemSubPage.MAIN) }
        ) {
            SectionHeader("Trạng thái liên kết")
            GroupedInsetCard {
                GlassRow(
                    "Đồng bộ với S3",
                    badgeText = if (state.wroomLinked) "ĐÃ ĐỒNG BỘ" else "MẤT LINK",
                    badgeTint = if (state.wroomLinked) OrinTheme.colors.positive else OrinTheme.colors.textSecondary
                )
                InsetDivider(16.dp)
                GlassRow("Tên loa Bluetooth", trailingText = state.boardInfo.audioBtName)
                InsetDivider(16.dp)
                GlassRow("Codec đang nhận", trailingText = state.codec)
                InsetDivider(16.dp)
                GlassRow("Sample Rate", trailingText = if (state.isConnectedOrDemo) "${state.sampleRateHz} Hz" else "—")
                InsetDivider(16.dp)
                GlassRow("AVRCP Volume thô", trailingText = if (state.isConnectedOrDemo) "${state.avrcpVolume} / 127" else "—")
                InsetDivider(16.dp)
                GlassRow("Lỗi khung UART CRC8", trailingText = "${state.uartCrcErrors}")
                InsetDivider(16.dp)
                GlassRow("Firmware WROOM", trailingText = state.boardInfo.wroomFw)
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("Lưu ý đổi tên Bluetooth")
            GroupedInsetCard {
                GlassRow(
                    "Tên loa trên điện thoại",
                    subtitle = "Sau khi đổi tên WROOM, mạch khởi động lại Bluetooth ngắn. Nếu điện thoại còn hiện tên cũ, hãy quên thiết bị rồi ghép lại một lần."
                )
            }
        }
        SystemSubPage.DAC_INFO -> HardwareInfoPage(
            title = "DAC PCM5102A",
            bottomPadding = bottomPadding,
            onBack = { onOpenSubPage(SystemSubPage.MAIN) }
        ) {
            SectionHeader("Định dạng & chân xuất")
            GroupedInsetCard {
                GlassRow("Định dạng I2S", trailingText = state.boardInfo.dacFormat)
                InsetDivider(16.dp)
                GlassRow("S3 GPIO 15 → DAC BCK", subtitle = "Bit clock (BCLK)")
                InsetDivider(16.dp)
                GlassRow("S3 GPIO 16 → DAC LCK", subtitle = "Word select (LRCK / WS)")
                InsetDivider(16.dp)
                GlassRow("S3 GPIO 17 → DAC DIN", subtitle = "Dữ liệu âm thanh (SDATA / DATA)")
                InsetDivider(16.dp)
                GlassRow("Nguồn DAC", subtitle = "5V hoặc 3V3 → VIN · Mass chung GND")
            }
        }
        SystemSubPage.GUIDE -> GuidePage(
            bottomPadding = bottomPadding,
            onBack = { onOpenSubPage(SystemSubPage.MAIN) }
        )
    }
}

@Composable
private fun SystemMainPage(
    state: OrinUiState,
    bottomPadding: Dp,
    openScannerOnEntry: Boolean,
    onConsumeOpenScanner: () -> Unit,
    onOpenSubPage: (SystemSubPage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onRequestPermissions: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectTo: (String) -> Unit,
    onDisconnect: () -> Unit,
    onForgetSaved: () -> Unit,
    onSyncAll: () -> Unit,
    onRenameAudioBt: (String) -> Unit,
    onRenameBleCtrl: (String) -> Unit,
    onSetOtaEndpoint: (String) -> Unit,
    onEnterOtaMode: () -> Unit,
    onPickOtaBinary: () -> Unit,
    onResetFactory: () -> Unit,
    onToggleDemo: (Boolean) -> Unit
) {
    val colors = OrinTheme.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var showScannerSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) } // "audio" | "ble"
    var showOtaSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(openScannerOnEntry) {
        if (openScannerOnEntry) {
            showScannerSheet = true
            onConsumeOpenScanner()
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
                Text(
                    text = "Hệ thống",
                    color = colors.textPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
                )
            }

            // Swipeable Hero Metric Cards (like Library card in reference video)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricCard(
                        eyebrow = "Core 1 · DSP",
                        bigValue = if (state.isConnectedOrDemo) "${state.cpuCore1Pct}%" else "—",
                        title = "Tải xử lý S3",
                        subtitle = "30 EQ · FFT · Reverb",
                        darkStyle = true,
                        modifier = Modifier.width(190.dp).height(136.dp)
                    )
                    HeroMetricCard(
                        eyebrow = "Bộ nhớ S3",
                        bigValue = if (state.isConnectedOrDemo) "${state.freePsramKb / 1024} MB" else "8 MB",
                        title = "PSRAM OPI",
                        subtitle = if (state.isConnectedOrDemo) "Heap trống ${state.freeHeapKb} KB" else "Flash 16 MB",
                        darkStyle = false,
                        modifier = Modifier.width(190.dp).height(136.dp)
                    )
                    HeroMetricCard(
                        eyebrow = "UART CRC8",
                        bigValue = "${state.uartCrcErrors}",
                        title = "Lỗi gói tin",
                        subtitle = if (state.wroomLinked) "WROOM đồng bộ" else "Chờ liên kết",
                        darkStyle = false,
                        modifier = Modifier.width(190.dp).height(136.dp)
                    )
                }
            }

            // Theme Mode
            item {
                Column {
                    SectionHeader("Giao diện")
                    GroupedInsetCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    ThemeMode.SYSTEM to "Hệ thống",
                                    ThemeMode.LIGHT to "Sáng",
                                    ThemeMode.DARK to "Tối"
                                ).forEach { (mode, label) ->
                                    val selected = state.themeMode == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) colors.chipSelectedFill else colors.accentSoft)
                                            .clickable { onSetThemeMode(mode) }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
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
            }

            // Connections & Hardware
            item {
                Column {
                    SectionHeader("Kết nối & Mạch")
                    GroupedInsetCard {
                        GlassRow(
                            title = "Kết nối BLE (S3)",
                            subtitle = when {
                                state.blePhase == BleConnectionPhase.READY -> "${state.bleName ?: "ORIN-CTRL"} · ${state.bleAddress.orEmpty()}"
                                !state.savedMac.isNullOrBlank() -> "MAC đã lưu: ${state.savedMac}"
                                else -> "Quét theo Service UUID Orin Audio"
                            },
                            icon = OrinIconType.BLUETOOTH,
                            badgeText = if (state.blePhase == BleConnectionPhase.READY) "READY" else null,
                            badgeTint = colors.positive,
                            showChevron = true,
                            onClick = { showScannerSheet = true }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "ESP32-S3 (Core DSP)",
                            subtitle = "${state.boardInfo.s3Chip} · 16 MB / 8 MB",
                            icon = OrinIconType.CPU,
                            showChevron = true,
                            onClick = { onOpenSubPage(SystemSubPage.S3_INFO) }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "ESP32-WROOM (Bluetooth)",
                            subtitle = if (state.wroomLinked) "Đã đồng bộ · ${state.codec} · Vol ${state.avrcpVolume}" else "Chưa nhận phản hồi UART",
                            icon = OrinIconType.CHIP,
                            showChevron = true,
                            onClick = { onOpenSubPage(SystemSubPage.WROOM_INFO) }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "DAC PCM5102A",
                            subtitle = state.boardInfo.dacFormat,
                            icon = OrinIconType.SPEAKER,
                            showChevron = true,
                            onClick = { onOpenSubPage(SystemSubPage.DAC_INFO) }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "Tên loa Bluetooth (WROOM)",
                            subtitle = "Hiển thị khi ghép nhạc · tối đa 24 byte",
                            icon = OrinIconType.EDIT,
                            trailingText = state.boardInfo.audioBtName,
                            showChevron = true,
                            onClick = { renameTarget = "audio" }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "Tên điều khiển BLE (S3)",
                            subtitle = "Tên kênh app · không mất kết nối khi đổi",
                            icon = OrinIconType.EDIT,
                            trailingText = state.boardInfo.bleCtrlName,
                            showChevron = true,
                            onClick = { renameTarget = "ble" }
                        )
                    }
                }
            }

            // Maintenance & OTA
            item {
                Column {
                    SectionHeader("Bảo trì & Cập nhật")
                    GroupedInsetCard {
                        GlassRow(
                            title = "Cập nhật Wi-Fi OTA",
                            subtitle = "Tạm tắt DSP/BT để nạp file .bin không tháo loa",
                            icon = OrinIconType.UPLOAD,
                            showChevron = true,
                            onClick = { showOtaSheet = true }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "Đồng bộ lại từ S3",
                            subtitle = "Tải lại 30 EQ, hiệu ứng và preset từ Flash NVS",
                            icon = OrinIconType.REFRESH,
                            onClick = onSyncAll
                        )
                        InsetDivider()
                        GlassRow(
                            title = "Khôi phục cấu hình gốc",
                            subtitle = "Đặt toàn bộ EQ về 0 dB và hiệu ứng mặc định",
                            icon = OrinIconType.TRASH,
                            titleColor = colors.danger,
                            onClick = { showResetConfirm = true }
                        )
                        InsetDivider()
                        GlassRow(
                            title = "Chế độ xem thử (Demo)",
                            subtitle = "Mô phỏng FFT/Vol để test giao diện khi chưa nối mạch",
                            icon = OrinIconType.SHIELD,
                            trailingContent = {
                                PillToggle(checked = state.demoMode, onCheckedChange = onToggleDemo)
                            }
                        )
                    }
                }
            }

            // Guide
            item {
                Column {
                    SectionHeader("Hỗ trợ")
                    GroupedInsetCard {
                        GlassRow(
                            title = "Hướng dẫn sử dụng",
                            subtitle = "Kết nối 2 mạch, EQ, 4 hiệu ứng, OTA và xử lý lỗi",
                            icon = OrinIconType.BOOK,
                            showChevron = true,
                            onClick = { onOpenSubPage(SystemSubPage.GUIDE) }
                        )
                    }
                }
            }

            // Minimalist footer matching reference video
            item {
                Text(
                    text = "Orin Audio  App v${BuildConfig.VERSION_NAME} · S3 ${state.boardInfo.s3Fw} · WROOM ${state.boardInfo.wroomFw}",
                    color = colors.textTertiary,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                )
            }
        }

        // BLE Scanner Sheet
        if (showScannerSheet) {
            GlassPopoverOverlay(onDismiss = {
                onStopScan()
                showScannerSheet = false
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Kết nối BLE S3", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        StatusPillBadge(state.blePhase.name)
                    }
                    if (!state.permissionsGranted) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.warning.copy(alpha = 0.14f))
                                .clickable(onClick = onRequestPermissions)
                                .padding(12.dp)
                        ) {
                            Text(
                                "Chưa cấp quyền Thiết bị ở gần (BLE). Chạm để cấp quyền.",
                                color = colors.warning,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (state.bleError != null) {
                        Text(state.bleError, color = colors.danger, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.chipSelectedFill)
                                .clickable { onStartScan() }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (state.blePhase == BleConnectionPhase.SCANNING) "Đang quét..." else "Quét thiết bị",
                                color = colors.chipSelectedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (state.blePhase == BleConnectionPhase.READY || state.blePhase == BleConnectionPhase.CONNECTING || state.blePhase == BleConnectionPhase.NEGOTIATING || state.blePhase == BleConnectionPhase.SYNCING) {
                            Box(
                                modifier = Modifier
                                    .weight(0.75f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.accentSoft)
                                    .clickable { onDisconnect() }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("Ngắt", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                        }
                    }
                    if (state.scannedDevices.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.scannedDevices.take(6).forEach { dev ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.accentSoft)
                                        .clickable {
                                            onConnectTo(dev.address)
                                            showScannerSheet = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dev.name, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text(dev.address, color = colors.textSecondary, fontSize = 11.5.sp)
                                    }
                                    if (dev.isOrinMatch) {
                                        StatusPillBadge("ORIN", tint = colors.positive)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text("${dev.rssi} dBm", color = colors.textSecondary, fontSize = 11.5.sp)
                                }
                            }
                        }
                    } else {
                        Text(
                            "Giữ mạch S3 đang cấp nguồn. Lọc ưu tiên Service UUID Orin Audio.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (!state.savedMac.isNullOrBlank()) {
                        Text(
                            text = "Quên MAC đã lưu (${state.savedMac})",
                            color = colors.danger,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable {
                                    onForgetSaved()
                                    showScannerSheet = false
                                }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Rename Bluetooth / BLE Sheet
        if (renameTarget != null) {
            val isAudio = renameTarget == "audio"
            val initial = if (isAudio) state.boardInfo.audioBtName else state.boardInfo.bleCtrlName
            var text by remember(renameTarget) { mutableStateOf(initial) }
            val byteLen = OrinPayloads.utf8ByteCount(text)

            GlassPopoverOverlay(onDismiss = { renameTarget = null }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isAudio) "Đổi tên loa (WROOM)" else "Đổi tên BLE (S3)",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAudio) {
                            "Tên phát nhạc A2DP. Mạch sẽ khởi động lại Bluetooth ngắn."
                        } else {
                            "Tên kênh điều khiển app. App vẫn giữ kết nối theo UUID/MAC."
                        },
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                    GlassTextInput(value = text, onValueChange = { text = it }, placeholder = if (isAudio) "Orin Audio" else "ORIN-CTRL")
                    Text(
                        text = "$byteLen / ${OrinProtocol.MAX_BT_NAME_BYTES} byte UTF-8",
                        color = if (byteLen > OrinProtocol.MAX_BT_NAME_BYTES) colors.danger else colors.textSecondary,
                        fontSize = 11.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.accentSoft)
                                .clickable { renameTarget = null }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Hủy", color = colors.textPrimary, fontWeight = FontWeight.Medium) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.chipSelectedFill)
                                .clickable {
                                    if (text.isNotBlank()) {
                                        if (isAudio) onRenameAudioBt(text) else onRenameBleCtrl(text)
                                        renameTarget = null
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Cập nhật", color = colors.chipSelectedText, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        // Wi-Fi OTA Sheet
        if (showOtaSheet) {
            var url by remember(showOtaSheet) { mutableStateOf(state.otaEndpoint) }
            GlassPopoverOverlay(onDismiss = { if (!state.otaInProgress) showOtaSheet = false }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Cập nhật Wi-Fi OTA", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("1. Bật chế độ OTA trên S3 (tạm ngắt DSP/BT).\n2. Kết nối điện thoại vào Wi-Fi AP của loa.\n3. Chọn tệp firmware .bin để nạp trực tiếp.", color = colors.textSecondary, fontSize = 12.5.sp)
                    GlassTextInput(value = url, onValueChange = { url = it; onSetOtaEndpoint(it) }, placeholder = "http://192.168.4.1/update")
                    if (state.otaStatus != null) {
                        Text(state.otaStatus, color = colors.textPrimary, fontSize = 12.5.sp)
                    }
                    if (state.otaInProgress) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.divider.copy(alpha = 0.25f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(state.otaProgress.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accentSoft)
                                .clickable(enabled = !state.otaInProgress) { onEnterOtaMode() }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Bật Wi-Fi OTA", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.chipSelectedFill)
                                .clickable(enabled = !state.otaInProgress) { onPickOtaBinary() }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Chọn .bin & nạp", color = colors.chipSelectedText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        // Factory Reset Confirmation
        if (showResetConfirm) {
            GlassPopoverOverlay(onDismiss = { showResetConfirm = false }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Khôi phục cấu hình gốc?", color = colors.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Đưa toàn bộ 30 cần EQ về 0 dB, tắt Tạo vang/Không gian và đặt HPF về 35 Hz.", color = colors.textSecondary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.accentSoft)
                                .clickable { showResetConfirm = false }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Hủy", color = colors.textPrimary, fontWeight = FontWeight.Medium) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.danger)
                                .clickable {
                                    onResetFactory()
                                    showResetConfirm = false
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Đặt lại", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareInfoPage(
    title: String,
    bottomPadding: Dp,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = OrinTheme.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topInset + 64.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(10.dp))
            }
            item { content() }
        }
        FloatingBackButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = topInset + 12.dp, start = 16.dp)
        )
    }
}

@Composable
private fun GuidePage(
    bottomPadding: Dp,
    onBack: () -> Unit
) {
    val guides = listOf(
        "1. Kết nối & đồng bộ 2 mạch" to "Chỉ kết nối BLE với ESP32-S3. S3 tự giao tiếp ngầm với WROOM qua UART CRC8 để lấy Codec, AVRCP Volume và chuyển lệnh Play/Pause/Next.",
        "2. Chỉnh 30 cần EQ & dò cộng hưởng" to "Đồ thị chỉ để quan sát (chặn kéo trực tiếp). Chạm từng nút để mở sheet chỉnh Hz/Q/Gain tối đa +15 dB. Dùng Thanh Test EQ quét vùng 500 Hz – 1 kHz rồi bấm Áp vào cần gần nhất. Raw Mode vẫn đo FFT thực tế.",
        "3. Bốn hiệu ứng & Soft Limiter" to "Cắt bass 35–42 Hz (24 dB/oct) giúp củ bass 5.25\" đỡ hụt khi đánh lớn. Bù bass động đọc AVRCP Volume 0–127. Mở rộng không gian chỉ tác động trên 150 Hz. Tạo vang lọc ấm 250 Hz – 5 kHz, chỉnh gọn bằng một thanh Độ vang.",
        "4. Đổi tên BT, Preset & OTA" to "Tên loa (WROOM) và tên BLE (S3) đổi độc lập, tối đa 24 byte UTF-8. Nên xuất JSON dự phòng sau mỗi lần cân loa chuẩn. Wi-Fi chỉ bật tạm khi vào chế độ OTA.",
        "5. Xử lý nhanh lỗi thường gặp" to "Nếu BLE lỗi 133: tắt/bật lại Bluetooth trên điện thoại. Nếu WROOM báo Mất link: kiểm tra dây UART và mass chung GND giữa hai mạch. Nếu đổi tên loa chưa thấy đổi: quên thiết bị cũ trong cài đặt Bluetooth máy."
    )

    HardwareInfoPage(title = "Hướng dẫn sử dụng", bottomPadding = bottomPadding, onBack = onBack) {
        guides.forEach { (heading, body) ->
            GroupedInsetCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(heading, color = OrinTheme.colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(body, color = OrinTheme.colors.textSecondary, fontSize = 13.5.sp, lineHeight = 19.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
