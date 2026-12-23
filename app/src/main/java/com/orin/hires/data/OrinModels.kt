package com.orin.hires.data

import com.orin.hires.core.ble.BleConnectionPhase
import com.orin.hires.core.ble.ScannedDevice
import com.orin.hires.core.protocol.BoardHardwareInfo
import com.orin.hires.core.protocol.EqBand
import com.orin.hires.core.protocol.OrinProtocol
import com.orin.hires.core.protocol.TestEqState

enum class OrinTab {
    OVERVIEW, EQ, EFFECTS, PRESETS, SYSTEM
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class SystemSubPage {
    MAIN, S3_INFO, WROOM_INFO, DAC_INFO, GUIDE
}

data class EffectsState(
    val hpfEnabled: Boolean = true,
    val hpfFreqHz: Int = 35,
    val hpfSlopeDb: Int = 24,
    val loudnessEnabled: Boolean = true,
    val loudnessPct: Int = 65,
    val widenerEnabled: Boolean = false,
    val widenerPct: Int = 25,
    val reverbEnabled: Boolean = false,
    val reverbPct: Int = 25,
    val limiterEnabled: Boolean = true,
    val limiterCeilingDb: Float = -0.5f
)

data class PresetRecord(
    val id: Int,
    val name: String,
    val note: String = "",
    val bands: List<EqBand> = OrinProtocol.defaultBands(),
    val effects: EffectsState = EffectsState()
)

data class OrinUiState(
    val currentTab: OrinTab = OrinTab.OVERVIEW,
    val systemSubPage: SystemSubPage = SystemSubPage.MAIN,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val demoMode: Boolean = false,

    val blePhase: BleConnectionPhase = BleConnectionPhase.DISCONNECTED,
    val bleName: String? = null,
    val bleAddress: String? = null,
    val savedMac: String? = null,
    val bleMtu: Int = 23,
    val bleError: String? = null,
    val scannedDevices: List<ScannedDevice> = emptyList(),
    val permissionsGranted: Boolean = false,

    val wroomLinked: Boolean = false,
    val isPlaying: Boolean = false,
    val codec: String = "—",
    val sampleRateHz: Int = OrinProtocol.DEFAULT_SAMPLE_RATE,
    val avrcpVolume: Int = 0,
    val loudnessBoostDb: Float = 0f,
    val uartCrcErrors: Int = 0,
    val rawMode: Boolean = false,

    val outLeftDbfs: Float = -60f,
    val outRightDbfs: Float = -60f,
    val outLeftHoldDbfs: Float = -60f,
    val outRightHoldDbfs: Float = -60f,
    val limiterGrDb: Float = 0f,
    val cpuCore1Pct: Int = 0,
    val freeHeapKb: Int = 0,
    val freePsramKb: Int = 0,
    val fftBins: List<Float> = List(36) { 0.03f },

    val bands: List<EqBand> = OrinProtocol.defaultBands(),
    val selectedBandIndex: Int? = null,
    val testEq: TestEqState = TestEqState(),
    val effects: EffectsState = EffectsState(),

    val activePresetId: Int? = null,
    val presets: List<PresetRecord> = emptyList(),

    val boardInfo: BoardHardwareInfo = BoardHardwareInfo(
        s3Fw = "—",
        wroomFw = "—",
        audioBtName = "ORIN HI-RES",
        bleCtrlName = "ORIN-CTRL",
        s3Chip = "ESP32-S3-N16R8",
        flashMb = 16,
        psramMb = 8,
        dacFormat = "48 kHz / 32-bit I2S",
        pinSummary = "S3(15/16/17)→DAC | WROOM(27/26/25/4)→S3(4/5/6/18)"
    ),

    val otaInProgress: Boolean = false,
    val otaProgress: Float = 0f,
    val otaStatus: String? = null,
    val otaEndpoint: String = "http://192.168.4.1/update",

    val toastMessage: String? = null
) {
    val isConnectedOrDemo: Boolean
        get() = demoMode || blePhase == BleConnectionPhase.READY || blePhase == BleConnectionPhase.SYNCING
}
