package com.orin.hires.data

import android.content.Context
import android.net.Uri
import com.orin.hires.core.ble.BleConnectionPhase
import com.orin.hires.core.ble.BleEvent
import com.orin.hires.core.ble.OtaClient
import com.orin.hires.core.ble.OtaResult
import com.orin.hires.core.ble.OrinBleManager
import com.orin.hires.core.protocol.BoardHardwareInfo
import com.orin.hires.core.protocol.EqBand
import com.orin.hires.core.protocol.OrinPayloads
import com.orin.hires.core.protocol.OrinProtocol
import com.orin.hires.core.protocol.SyncChunk
import com.orin.hires.core.protocol.TestEqState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

class OrinRepository(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = LocalPresetStore(appContext)
    private val ble = OrinBleManager(
        context = appContext,
        onSaveLastAddress = { mac ->
            store.saveLastMac(mac)
            _state.update { it.copy(savedMac = mac) }
        },
        getLastAddress = { store.getLastMac() }
    )

    private val _state = MutableStateFlow(
        OrinUiState(
            themeMode = store.getThemeMode(),
            demoMode = store.getDemoMode(),
            savedMac = store.getLastMac(),
            presets = store.loadPresets(),
            activePresetId = 0,
            otaEndpoint = store.getOtaEndpoint()
        )
    )
    val state: StateFlow<OrinUiState> = _state.asStateFlow()

    private val lastSendTimes = HashMap<String, Long>()
    private var demoJob: Job? = null
    private var toastJob: Job? = null
    private var syncPresetsBuffer = ArrayList<PresetRecord>()

    init {
        observeBle()
        if (_state.value.demoMode) {
            startDemoEngine()
        }
    }

    private fun observeBle() {
        scope.launch {
            ble.phase.collect { phase ->
                if (phase == BleConnectionPhase.SYNCING) syncPresetsBuffer.clear()
                _state.update { it.copy(blePhase = phase) }
            }
        }
        scope.launch {
            ble.connectedName.collect { name ->
                _state.update { it.copy(bleName = name) }
            }
        }
        scope.launch {
            ble.connectedAddress.collect { addr ->
                _state.update { it.copy(bleAddress = addr) }
            }
        }
        scope.launch {
            ble.lastError.collect { err ->
                _state.update { it.copy(bleError = err) }
            }
        }
        scope.launch {
            ble.lastMtu.collect { mtu ->
                _state.update { it.copy(bleMtu = mtu) }
            }
        }
        scope.launch {
            ble.scannedDevices.collect { devices ->
                _state.update { it.copy(scannedDevices = devices) }
            }
        }
        scope.launch {
            ble.events.collect { event ->
                when (event) {
                    is BleEvent.Telemetry -> {
                        val p = event.packet
                        _state.update { s ->
                            s.copy(
                                outLeftDbfs = p.outLeftDbfs,
                                outRightDbfs = p.outRightDbfs,
                                outLeftHoldDbfs = max(p.outLeftDbfs, s.outLeftHoldDbfs - 0.35f),
                                outRightHoldDbfs = max(p.outRightDbfs, s.outRightHoldDbfs - 0.35f),
                                limiterGrDb = p.limiterGrDb,
                                cpuCore1Pct = p.cpuCore1Pct,
                                freeHeapKb = p.freeHeapKb,
                                freePsramKb = p.freePsramKb,
                                fftBins = if (p.fftBins.isNotEmpty()) p.fftBins else s.fftBins
                            )
                        }
                    }
                    is BleEvent.Heartbeat -> {
                        val h = event.packet
                        _state.update { s ->
                            s.copy(
                                wroomLinked = h.wroomLinked,
                                isPlaying = h.playing,
                                avrcpVolume = h.avrcpVolume,
                                loudnessBoostDb = h.loudnessBoostDb,
                                codec = h.codec,
                                sampleRateHz = h.sampleRateHz,
                                uartCrcErrors = h.uartCrcErrors,
                                rawMode = h.rawMode
                            )
                        }
                    }
                    is BleEvent.BoardInfo -> {
                        _state.update { it.copy(boardInfo = event.info) }
                    }
                    is BleEvent.SyncData -> handleSyncChunk(event.chunk)
                    is BleEvent.Ack -> Unit
                    is BleEvent.Message -> showToast(event.text)
                }
            }
        }
    }

    private fun handleSyncChunk(chunk: SyncChunk) {
        when (chunk) {
            is SyncChunk.EqBatch -> {
                _state.update { s ->
                    val next = s.bands.toMutableList()
                    for (b in chunk.bands) {
                        if (b.index in next.indices) next[b.index] = b
                    }
                    s.copy(bands = next)
                }
            }
            is SyncChunk.Summary -> {
                val sum = chunk.summary
                _state.update { s ->
                    s.copy(
                        testEq = sum.testEq,
                        rawMode = sum.rawMode,
                        effects = EffectsState(
                            hpfEnabled = sum.hpfEnabled,
                            hpfFreqHz = sum.hpfFreqHz,
                            hpfSlopeDb = sum.hpfSlopeDb,
                            loudnessEnabled = sum.loudnessEnabled,
                            loudnessPct = sum.loudnessPct,
                            widenerEnabled = sum.widenerEnabled,
                            widenerPct = sum.widenerPct,
                            reverbEnabled = sum.reverbEnabled,
                            reverbPct = sum.reverbPct,
                            limiterEnabled = sum.limiterEnabled,
                            limiterCeilingDb = sum.limiterCeilingDb
                        )
                    )
                }
            }
            is SyncChunk.PresetInfo -> {
                val idx = syncPresetsBuffer.indexOfFirst { it.id == chunk.meta.id }
                val rec = PresetRecord(id = chunk.meta.id, name = chunk.meta.name)
                if (idx >= 0) syncPresetsBuffer[idx] = rec else syncPresetsBuffer.add(rec)
            }
            is SyncChunk.Done -> {
                if (syncPresetsBuffer.isNotEmpty()) {
                    val synced = syncPresetsBuffer.toList()
                    syncPresetsBuffer.clear()
                    _state.update { it.copy(presets = synced) }
                }
                showToast("Đã đồng bộ hoàn chỉnh với S3")
            }
        }
    }

    fun setPermissionsGranted(granted: Boolean) {
        _state.update { it.copy(permissionsGranted = granted) }
        if (granted && !_state.value.demoMode) {
            ble.autoReconnectIfSaved()
        }
    }

    fun selectTab(tab: OrinTab) {
        _state.update {
            it.copy(
                currentTab = tab,
                systemSubPage = if (tab == OrinTab.SYSTEM) it.systemSubPage else SystemSubPage.MAIN
            )
        }
    }

    fun openSystemSubPage(page: SystemSubPage) {
        _state.update { it.copy(systemSubPage = page) }
    }

    fun setThemeMode(mode: ThemeMode) {
        store.saveThemeMode(mode)
        _state.update { it.copy(themeMode = mode) }
    }

    fun setDemoMode(enabled: Boolean) {
        store.saveDemoMode(enabled)
        _state.update { it.copy(demoMode = enabled) }
        if (enabled) {
            ble.disconnect()
            startDemoEngine()
            showToast("Đã bật chế độ xem thử (Demo)")
        } else {
            stopDemoEngine()
            _state.update {
                it.copy(
                    wroomLinked = false,
                    isPlaying = false,
                    codec = "—",
                    cpuCore1Pct = 0,
                    freeHeapKb = 0,
                    freePsramKb = 0,
                    fftBins = List(36) { 0.03f },
                    outLeftDbfs = -60f,
                    outRightDbfs = -60f,
                    outLeftHoldDbfs = -60f,
                    outRightHoldDbfs = -60f
                )
            }
            showToast("Đã tắt chế độ xem thử")
        }
    }

    private fun startDemoEngine() {
        demoJob?.cancel()
        _state.update { s ->
            val boost = computeLoudnessBoost(58, s.effects.loudnessEnabled, s.effects.loudnessPct)
            s.copy(
                wroomLinked = true,
                isPlaying = true,
                codec = "LDAC",
                sampleRateHz = 96000,
                avrcpVolume = 58,
                loudnessBoostDb = boost,
                uartCrcErrors = 0,
                cpuCore1Pct = 38,
                freeHeapKb = 194,
                freePsramKb = 6820,
                boardInfo = BoardHardwareInfo(
                    s3Fw = "1.0.0-demo",
                    wroomFw = "1.0.0-demo",
                    audioBtName = s.boardInfo.audioBtName,
                    bleCtrlName = s.boardInfo.bleCtrlName,
                    s3Chip = "ESP32-S3-N16R8",
                    flashMb = 16,
                    psramMb = 8,
                    dacFormat = "48 kHz / 32-bit I2S",
                    pinSummary = "S3(15/16/17)→DAC | WROOM(27/26/25/4)→S3(4/5/6/18)"
                )
            )
        }
        demoJob = scope.launch {
            var tick = 0f
            while (true) {
                val cur = _state.value
                val playing = cur.isPlaying
                val bins = List(36) { i ->
                    if (!playing) {
                        0.025f
                    } else {
                        val pos = i / 35f
                        val bassShape = (1f - pos * 0.72f)
                        val wave = 0.55f + 0.45f * sin(tick * 2.2f + i * 0.55f)
                        val shimmer = 0.5f + 0.5f * sin(tick * 4.1f - i * 0.9f)
                        (0.08f + bassShape * (0.48f * wave + 0.28f * shimmer)).coerceIn(0.03f, 0.98f)
                    }
                }
                val lDb = if (playing) (-13.5f + 5.5f * sin(tick * 2.7f)).coerceIn(-48f, -0.3f) else -58f
                val rDb = if (playing) (-14.0f + 5.2f * sin(tick * 2.9f + 0.5f)).coerceIn(-48f, -0.3f) else -58f
                val gr = if (playing && cur.effects.limiterEnabled && max(lDb, rDb) > -9.2f) {
                    -(max(lDb, rDb) + 9.2f) * 0.55f
                } else {
                    0f
                }
                _state.update { s ->
                    s.copy(
                        fftBins = bins,
                        outLeftDbfs = lDb,
                        outRightDbfs = rDb,
                        outLeftHoldDbfs = max(lDb, s.outLeftHoldDbfs - 0.35f),
                        outRightHoldDbfs = max(rDb, s.outRightHoldDbfs - 0.35f),
                        limiterGrDb = gr,
                        cpuCore1Pct = if (s.rawMode) 14 else 36 + (sin(tick * 0.6f) * 4).toInt(),
                        loudnessBoostDb = computeLoudnessBoost(s.avrcpVolume, s.effects.loudnessEnabled, s.effects.loudnessPct)
                    )
                }
                tick += 0.14f
                delay(48)
            }
        }
    }

    private fun stopDemoEngine() {
        demoJob?.cancel()
        demoJob = null
    }

    private fun computeLoudnessBoost(avrcpVol: Int, enabled: Boolean, intensityPct: Int): Float {
        if (!enabled || intensityPct <= 0) return 0f
        val normVol = (avrcpVol / 127f).coerceIn(0f, 1f)
        if (normVol >= 0.72f) return 0f
        val factor = 1f - (normVol / 0.72f)
        return (factor * (intensityPct / 100f) * 9.5f).coerceIn(0f, 10f)
    }

    // ── BLE Actions ──────────────────────────────────────────────────────────

    fun startScan() {
        if (!_state.value.permissionsGranted) {
            showToast("Cần cấp quyền Thiết bị ở gần (BLE) trước")
            return
        }
        ble.startScan(timeoutMs = 10_000L, includeAllFallback = true)
    }

    fun stopScan() = ble.stopScan()

    fun connectTo(address: String) {
        if (_state.value.demoMode) setDemoMode(false)
        ble.connect(address)
    }

    fun disconnectBle() = ble.disconnect(forOta = false)

    fun forgetSavedDevice() {
        store.saveLastMac(null)
        ble.disconnect(forOta = false)
        _state.update { it.copy(savedMac = null) }
        showToast("Đã quên địa chỉ MAC S3")
    }

    fun requestSyncAll() {
        if (_state.value.demoMode) {
            showToast("Đang ở chế độ xem thử (Demo)")
            return
        }
        scope.launch {
            val ok = ble.sendCommand(OrinProtocol.CMD_SYNC_ALL, requireAck = false)
            if (!ok) showToast("Chưa kết nối mạch S3")
        }
    }

    // ── Playback & DSP Controls ──────────────────────────────────────────────

    fun mediaControl(action: Int) {
        if (_state.value.demoMode) {
            if (action == OrinProtocol.MEDIA_PLAY_PAUSE) {
                _state.update { it.copy(isPlaying = !it.isPlaying) }
            } else {
                showToast(if (action == OrinProtocol.MEDIA_NEXT) "Demo: Bài tiếp theo" else "Demo: Bài trước")
            }
            return
        }
        sendCritical(OrinProtocol.CMD_MEDIA_CONTROL, OrinPayloads.encodeMediaControl(action))
    }

    fun setRawMode(enabled: Boolean) {
        _state.update { it.copy(rawMode = enabled) }
        sendCritical(OrinProtocol.CMD_SET_RAW_MODE, OrinPayloads.encodeBool(enabled))
    }

    fun selectBand(index: Int?) {
        _state.update { it.copy(selectedBandIndex = index) }
    }

    fun updateEqBand(band: EqBand, commit: Boolean = false) {
        _state.update { s ->
            val next = s.bands.toMutableList()
            if (band.index in next.indices) next[band.index] = band
            s.copy(bands = next, activePresetId = null)
        }
        sendSlider("eq_${band.index}", OrinProtocol.CMD_SET_EQ_BAND, OrinPayloads.encodeEqBand(band), commit)
    }

    fun resetEqBand(index: Int) {
        val current = _state.value.bands.getOrNull(index) ?: return
        val reset = current.copy(
            freqHz = OrinProtocol.ISO_30_FREQS[index],
            q = 2.0f,
            gainDb = 0f,
            enabled = true
        )
        updateEqBand(reset, commit = true)
    }

    fun updateTestEq(testEq: TestEqState, commit: Boolean = false) {
        _state.update { it.copy(testEq = testEq) }
        sendSlider("test_eq", OrinProtocol.CMD_SET_TEST_EQ, OrinPayloads.encodeTestEq(testEq), commit)
    }

    fun applyTestEqToNearestBand() {
        val test = _state.value.testEq
        val nearest = OrinProtocol.ISO_30_FREQS.indices.minByOrNull { idx ->
            abs(OrinProtocol.ISO_30_FREQS[idx] - test.freqHz)
        } ?: return
        updateEqBand(
            EqBand(nearest, test.freqHz, test.q, test.gainDb, enabled = true),
            commit = true
        )
        updateTestEq(test.copy(enabled = false, gainDb = 0f), commit = true)
        showToast("Đã áp vào cần #${nearest + 1} (${formatFreq(test.freqHz)})")
    }

    fun updateHpf(enabled: Boolean, freqHz: Int, slopeDb: Int, commit: Boolean = false) {
        val safeFreq = freqHz.coerceIn(1, 150)
        val safeSlope = if (slopeDb >= 24) 24 else 12
        _state.update {
            it.copy(effects = it.effects.copy(hpfEnabled = enabled, hpfFreqHz = safeFreq, hpfSlopeDb = safeSlope))
        }
        sendSlider("hpf", OrinProtocol.CMD_SET_HPF, OrinPayloads.encodeHpf(safeFreq, safeSlope, enabled), commit)
    }

    fun updateLoudness(enabled: Boolean, pct: Int, commit: Boolean = false) {
        val safePct = pct.coerceIn(0, 100)
        _state.update { s ->
            s.copy(
                effects = s.effects.copy(loudnessEnabled = enabled, loudnessPct = safePct),
                loudnessBoostDb = if (s.demoMode) computeLoudnessBoost(s.avrcpVolume, enabled, safePct) else s.loudnessBoostDb
            )
        }
        sendSlider("loud", OrinProtocol.CMD_SET_LOUDNESS, OrinPayloads.encodeTogglePct(enabled, safePct), commit)
    }

    fun updateWidener(enabled: Boolean, pct: Int, commit: Boolean = false) {
        val safePct = pct.coerceIn(0, 100)
        _state.update { it.copy(effects = it.effects.copy(widenerEnabled = enabled, widenerPct = safePct)) }
        sendSlider("wid", OrinProtocol.CMD_SET_WIDENER, OrinPayloads.encodeTogglePct(enabled, safePct), commit)
    }

    fun updateReverb(enabled: Boolean, pct: Int, commit: Boolean = false) {
        val safePct = pct.coerceIn(0, 100)
        _state.update { it.copy(effects = it.effects.copy(reverbEnabled = enabled, reverbPct = safePct)) }
        sendSlider("rev", OrinProtocol.CMD_SET_REVERB, OrinPayloads.encodeTogglePct(enabled, safePct), commit)
    }

    fun updateLimiter(enabled: Boolean, ceilingDb: Float, commit: Boolean = false) {
        val safeCeil = ceilingDb.coerceIn(-6f, 0f)
        _state.update { it.copy(effects = it.effects.copy(limiterEnabled = enabled, limiterCeilingDb = safeCeil)) }
        sendSlider("lim", OrinProtocol.CMD_SET_LIMITER, OrinPayloads.encodeLimiter(enabled, safeCeil), commit)
    }

    // ── Presets & Backup ─────────────────────────────────────────────────────

    fun saveCurrentAsPreset(name: String, note: String = "") {
        val clean = name.trim().ifBlank { return }
        val s = _state.value
        val nextId = ((s.presets.maxOfOrNull { it.id } ?: -1) + 1).coerceAtMost(31)
        val record = PresetRecord(
            id = nextId,
            name = clean,
            note = note.trim(),
            bands = s.bands,
            effects = s.effects
        )
        val updated = s.presets + record
        store.savePresets(updated)
        _state.update { it.copy(presets = updated, activePresetId = nextId) }
        sendCritical(OrinProtocol.CMD_PRESET_SAVE, OrinPayloads.encodePresetOp(nextId, clean))
        showToast("Đã lưu preset \"$clean\"")
    }

    fun loadPreset(preset: PresetRecord) {
        _state.update {
            it.copy(
                bands = preset.bands,
                effects = preset.effects,
                activePresetId = preset.id,
                rawMode = false
            )
        }
        sendCritical(OrinProtocol.CMD_PRESET_LOAD, OrinPayloads.encodePresetOp(preset.id))
        showToast("Đang dùng \"${preset.name}\"")
    }

    fun renamePreset(id: Int, newName: String) {
        val clean = newName.trim().ifBlank { return }
        val updated = _state.value.presets.map { if (it.id == id) it.copy(name = clean) else it }
        store.savePresets(updated)
        _state.update { it.copy(presets = updated) }
        sendCritical(OrinProtocol.CMD_PRESET_RENAME, OrinPayloads.encodePresetOp(id, clean))
    }

    fun deletePreset(id: Int) {
        val updated = _state.value.presets.filterNot { it.id == id }
        store.savePresets(updated)
        _state.update {
            it.copy(presets = updated, activePresetId = if (it.activePresetId == id) null else it.activePresetId)
        }
        sendCritical(OrinProtocol.CMD_PRESET_DELETE, OrinPayloads.encodePresetOp(id))
    }

    fun exportPresetsJson(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val json = store.encodePresetsJson(_state.value.presets)
                appContext.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                showToast("Đã xuất bản sao lưu preset JSON")
            }.onFailure {
                showToast("Không xuất được tệp sao lưu")
            }
        }
    }

    fun importPresetsJson(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val text = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Tệp trống")
                store.parsePresetsJson(text)
            }.onSuccess { loaded ->
                if (loaded.isNotEmpty()) {
                    store.savePresets(loaded)
                    _state.update { it.copy(presets = loaded) }
                    showToast("Đã nhập ${loaded.size} preset")
                }
            }.onFailure {
                showToast("Tệp JSON preset không hợp lệ")
            }
        }
    }

    // ── Bluetooth Names, Factory Reset & OTA ─────────────────────────────────

    fun renameAudioBt(name: String) {
        val clean = String(OrinPayloads.trimUtf8(name), Charsets.UTF_8).ifBlank { return }
        _state.update { it.copy(boardInfo = it.boardInfo.copy(audioBtName = clean)) }
        sendCritical(OrinProtocol.CMD_SET_AUDIO_BT_NAME, OrinPayloads.encodeName(clean))
        showToast("Đã gửi tên loa: $clean")
    }

    fun renameBleCtrl(name: String) {
        val clean = String(OrinPayloads.trimUtf8(name), Charsets.UTF_8).ifBlank { return }
        _state.update { it.copy(boardInfo = it.boardInfo.copy(bleCtrlName = clean)) }
        sendCritical(OrinProtocol.CMD_SET_BLE_NAME, OrinPayloads.encodeName(clean))
        showToast("Đã gửi tên BLE: $clean")
    }

    fun resetFactory() {
        _state.update {
            it.copy(
                bands = OrinProtocol.defaultBands(),
                testEq = TestEqState(),
                effects = EffectsState(),
                rawMode = false,
                activePresetId = null
            )
        }
        sendCritical(OrinProtocol.CMD_RESET_FACTORY, ByteArray(0))
        showToast("Đã đặt lại cấu hình DSP mặc định")
    }

    fun setOtaEndpoint(url: String) {
        store.saveOtaEndpoint(url)
        _state.update { it.copy(otaEndpoint = url.trim()) }
    }

    fun enterOtaMode() {
        if (_state.value.demoMode) {
            showToast("Chế độ xem thử không gửi lệnh OTA thật")
            return
        }
        scope.launch {
            val acked = ble.sendCommand(OrinProtocol.CMD_ENTER_OTA, requireAck = true, timeoutMs = 800L)
            if (acked) {
                ble.disconnect(forOta = true)
                _state.update {
                    it.copy(otaStatus = "S3 đã tắt DSP/BLE và bật Wi-Fi AP OTA. Kết nối Wi-Fi của loa rồi chọn file .bin.")
                }
            } else {
                showToast("S3 chưa phản hồi lệnh vào OTA")
            }
        }
    }

    fun uploadOtaFirmware(uri: Uri) {
        val url = _state.value.otaEndpoint
        scope.launch {
            _state.update { it.copy(otaInProgress = true, otaProgress = 0f, otaStatus = "Đang tải lên...") }
            val result = OtaClient.uploadFirmware(appContext, url, uri) { pct ->
                _state.update { it.copy(otaProgress = pct) }
            }
            when (result) {
                is OtaResult.Success -> _state.update {
                    it.copy(otaInProgress = false, otaProgress = 1f, otaStatus = result.message)
                }
                is OtaResult.Failure -> _state.update {
                    it.copy(otaInProgress = false, otaStatus = result.message)
                }
            }
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun sendCritical(cmd: Int, payload: ByteArray) {
        if (_state.value.demoMode || _state.value.blePhase != BleConnectionPhase.READY) return
        scope.launch { ble.sendCommand(cmd, payload, requireAck = true) }
    }

    private fun sendSlider(key: String, cmd: Int, payload: ByteArray, commit: Boolean) {
        if (_state.value.demoMode || _state.value.blePhase != BleConnectionPhase.READY) return
        val now = System.currentTimeMillis()
        val prev = lastSendTimes[key] ?: 0L
        if (!commit && now - prev < 35L) return
        lastSendTimes[key] = now
        scope.launch { ble.sendCommand(cmd, payload, requireAck = commit) }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _state.update { it.copy(toastMessage = message) }
        toastJob = scope.launch {
            delay(2600)
            _state.update { it.copy(toastMessage = null) }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _state.update { it.copy(toastMessage = null) }
    }
}

fun formatFreq(hz: Float): String = when {
    hz >= 1000f -> {
        val k = hz / 1000f
        if (k % 1f < 0.05f || k >= 10f) "${k.toInt()}k" else String.format(java.util.Locale.US, "%.1fk", k)
    }
    hz % 1f < 0.05f -> "${hz.toInt()}"
    else -> String.format(java.util.Locale.US, "%.1f", hz)
}

fun formatGain(db: Float): String {
    val rounded = if (abs(db) < 0.05f) 0f else db
    val sign = if (rounded > 0f) "+" else ""
    return "$sign${String.format(java.util.Locale.US, "%.1f", rounded)}"
}
