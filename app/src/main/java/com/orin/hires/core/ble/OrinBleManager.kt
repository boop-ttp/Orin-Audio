package com.orin.hires.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import com.orin.hires.core.protocol.AckPacket
import com.orin.hires.core.protocol.BoardHardwareInfo
import com.orin.hires.core.protocol.BoardHeartbeat
import com.orin.hires.core.protocol.FrameParser
import com.orin.hires.core.protocol.OrinFrame
import com.orin.hires.core.protocol.OrinPayloads
import com.orin.hires.core.protocol.OrinProtocol
import com.orin.hires.core.protocol.SyncChunk
import com.orin.hires.core.protocol.TelemetryPacket
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

enum class BleConnectionPhase {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    NEGOTIATING,
    SYNCING,
    READY,
    OTA_HANDOFF,
    ERROR
}

data class ScannedDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val isOrinMatch: Boolean
)

sealed interface BleEvent {
    data class Telemetry(val packet: TelemetryPacket) : BleEvent
    data class Heartbeat(val packet: BoardHeartbeat) : BleEvent
    data class BoardInfo(val info: BoardHardwareInfo) : BleEvent
    data class SyncData(val chunk: SyncChunk) : BleEvent
    data class Ack(val packet: AckPacket) : BleEvent
    data class Message(val text: String) : BleEvent
}

@SuppressLint("MissingPermission")
class OrinBleManager(
    private val context: Context,
    private val onSaveLastAddress: (String) -> Unit,
    private val getLastAddress: () -> String?
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val serviceUuid = UUID.fromString(OrinProtocol.SERVICE_UUID)
    private val controlUuid = UUID.fromString(OrinProtocol.CHAR_CONTROL_UUID)
    private val telemetryUuid = UUID.fromString(OrinProtocol.CHAR_TELEMETRY_UUID)
    private val stateUuid = UUID.fromString(OrinProtocol.CHAR_STATE_UUID)
    private val cccdUuid = UUID.fromString(OrinProtocol.CCCD_UUID)

    private val gattMutex = Mutex()
    private val seqGen = AtomicInteger(0)
    private val pendingAcks = ConcurrentHashMap<Int, CompletableDeferred<AckPacket>>()
    private val frameParser = FrameParser()

    private var gatt: BluetoothGatt? = null
    private var controlChar: BluetoothGattCharacteristic? = null
    private var telemetryChar: BluetoothGattCharacteristic? = null
    private var stateChar: BluetoothGattCharacteristic? = null

    private var pendingWriteDone: CompletableDeferred<Boolean>? = null
    private var pendingDescriptorDone: CompletableDeferred<Boolean>? = null
    private var pendingServicesDone: CompletableDeferred<Boolean>? = null
    private var pendingMtuDone: CompletableDeferred<Int>? = null

    private var scanJob: Job? = null
    private var reconnectJob: Job? = null
    private var heartbeatWatchdogJob: Job? = null
    private var activeScanCallback: ScanCallback? = null

    private var intentionalDisconnect = false
    private var reconnectAttempt = 0
    private var negotiatedMtu = 23
    private var lastHeartbeatMs = 0L

    private val _phase = MutableStateFlow(BleConnectionPhase.DISCONNECTED)
    val phase: StateFlow<BleConnectionPhase> = _phase.asStateFlow()

    private val _connectedName = MutableStateFlow<String?>(null)
    val connectedName: StateFlow<String?> = _connectedName.asStateFlow()

    private val _connectedAddress = MutableStateFlow<String?>(null)
    val connectedAddress: StateFlow<String?> = _connectedAddress.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedDevice>> = _scannedDevices.asStateFlow()

    private val _events = MutableSharedFlow<BleEvent>(extraBufferCapacity = 96)
    val events: SharedFlow<BleEvent> = _events.asSharedFlow()

    private val _lastMtu = MutableStateFlow(23)
    val lastMtu: StateFlow<Int> = _lastMtu.asStateFlow()

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun startScan(timeoutMs: Long = 10_000L, includeAllFallback: Boolean = true) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _lastError.value = "Bluetooth đang tắt. Vui lòng bật Bluetooth trước."
            _phase.value = BleConnectionPhase.ERROR
            return
        }
        stopScan()
        _lastError.value = null
        _scannedDevices.value = emptyList()
        if (_phase.value == BleConnectionPhase.DISCONNECTED || _phase.value == BleConnectionPhase.ERROR) {
            _phase.value = BleConnectionPhase.SCANNING
        }

        val scanner = btAdapter.bluetoothLeScanner ?: run {
            _lastError.value = "Thiết bị không sẵn sàng BLE Scanner."
            _phase.value = BleConnectionPhase.ERROR
            return
        }

        val found = LinkedHashMap<String, ScannedDevice>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val addr = device.address ?: return
                val uuids = result.scanRecord?.serviceUuids.orEmpty()
                val matchesUuid = uuids.any { it.uuid == serviceUuid }
                val rawName = result.scanRecord?.deviceName ?: safeDeviceName(device) ?: ""
                val displayName = rawName.ifBlank { if (matchesUuid) "ORIN-CTRL" else addr }
                val isMatch = matchesUuid || displayName.contains("ORIN", ignoreCase = true)
                if (!includeAllFallback && !isMatch) return
                found[addr] = ScannedDevice(displayName, addr, result.rssi, isMatch)
                _scannedDevices.value = found.values.sortedWith(
                    compareByDescending<ScannedDevice> { it.isOrinMatch }
                        .thenByDescending { it.rssi }
                )
            }

            override fun onScanFailed(errorCode: Int) {
                _lastError.value = "Quét BLE lỗi (mã $errorCode)."
                if (_phase.value == BleConnectionPhase.SCANNING) {
                    _phase.value = BleConnectionPhase.DISCONNECTED
                }
            }
        }

        activeScanCallback = callback
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            if (includeAllFallback) {
                scanner.startScan(null, settings, callback)
            } else {
                val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(serviceUuid)).build()
                scanner.startScan(listOf(filter), settings, callback)
            }
        }.onFailure { err ->
            _lastError.value = "Không thể quét BLE: ${err.localizedMessage ?: "thiếu quyền"}."
            _phase.value = BleConnectionPhase.ERROR
            return
        }

        scanJob?.cancel()
        scanJob = scope.launch {
            delay(timeoutMs)
            stopScan()
            if (_phase.value == BleConnectionPhase.SCANNING) {
                _phase.value = BleConnectionPhase.DISCONNECTED
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        val cb = activeScanCallback ?: return
        activeScanCallback = null
        runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
    }

    fun autoReconnectIfSaved() {
        val saved = getLastAddress() ?: return
        if (!isBluetoothEnabled()) return
        if (_phase.value == BleConnectionPhase.READY || _phase.value == BleConnectionPhase.CONNECTING) return
        connect(saved)
    }

    fun connect(address: String) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _lastError.value = "Bluetooth đang tắt."
            _phase.value = BleConnectionPhase.ERROR
            return
        }
        stopScan()
        reconnectJob?.cancel()
        intentionalDisconnect = false
        _lastError.value = null
        _phase.value = BleConnectionPhase.CONNECTING

        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull() ?: run {
            _lastError.value = "Địa chỉ MAC không hợp lệ."
            _phase.value = BleConnectionPhase.ERROR
            return
        }

        scope.launch {
            gattMutex.withLock {
                closeGattLocked()
                frameParser.reset()
                _connectedAddress.value = address
                _connectedName.value = safeDeviceName(device) ?: "ORIN-CTRL"
                gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                } else {
                    device.connectGatt(context, false, gattCallback)
                }
            }
        }
    }

    fun disconnect(forOta: Boolean = false) {
        intentionalDisconnect = true
        reconnectJob?.cancel()
        heartbeatWatchdogJob?.cancel()
        stopScan()
        _phase.value = if (forOta) BleConnectionPhase.OTA_HANDOFF else BleConnectionPhase.DISCONNECTED
        scope.launch {
            gattMutex.withLock {
                failPendingOperations()
                closeGattLocked()
            }
        }
    }

    suspend fun sendCommand(
        cmd: Int,
        payload: ByteArray = ByteArray(0),
        requireAck: Boolean = true,
        timeoutMs: Long = 400L,
        maxRetries: Int = 2
    ): Boolean {
        if (_phase.value != BleConnectionPhase.READY && _phase.value != BleConnectionPhase.SYNCING) {
            return false
        }
        val attempts = if (requireAck) (maxRetries + 1) else 1
        repeat(attempts) {
            val seq = seqGen.incrementAndGet() and 0xFF
            val frameBytes = OrinFrame(cmd = cmd, seq = seq, payload = payload).encode()
            val ackDeferred = if (requireAck) {
                CompletableDeferred<AckPacket>().also { pendingAcks[seq] = it }
            } else {
                null
            }

            val writeOk = writeFrameChunked(frameBytes, withResponse = requireAck)
            if (!writeOk) {
                pendingAcks.remove(seq)
                if (!requireAck) return false
                delay(80)
                return@repeat
            }

            if (!requireAck) return true
            val ack = withTimeoutOrNull(timeoutMs) { ackDeferred?.await() }
            pendingAcks.remove(seq)
            if (ack != null && ack.ok) return true
            delay(60)
        }
        return false
    }

    private suspend fun writeFrameChunked(bytes: ByteArray, withResponse: Boolean): Boolean =
        gattMutex.withLock {
            val activeGatt = gatt ?: return@withLock false
            val ch = controlChar ?: return@withLock false
            val chunkSize = (negotiatedMtu - 3).coerceAtLeast(20)
            var offset = 0
            while (offset < bytes.size) {
                val end = minOf(offset + chunkSize, bytes.size)
                val slice = bytes.copyOfRange(offset, end)
                val done = CompletableDeferred<Boolean>()
                pendingWriteDone = done

                val writeType = if (withResponse) {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                }

                val dispatched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    activeGatt.writeCharacteristic(ch, slice, writeType) == BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    ch.writeType = writeType
                    @Suppress("DEPRECATION")
                    ch.value = slice
                    @Suppress("DEPRECATION")
                    activeGatt.writeCharacteristic(ch)
                }

                if (!dispatched) {
                    pendingWriteDone = null
                    return@withLock false
                }

                val result = withTimeoutOrNull(600L) { done.await() } ?: false
                pendingWriteDone = null
                if (!result) return@withLock false
                offset = end
            }
            true
        }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gattRef: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                reconnectAttempt = 0
                _lastError.value = null
                _phase.value = BleConnectionPhase.NEGOTIATING
                scope.launch { performHandshake(gattRef) }
            } else {
                val droppedAddr = _connectedAddress.value
                scope.launch {
                    failPendingOperations()
                    gattMutex.withLock {
                        closeGattLocked()
                    }
                    heartbeatWatchdogJob?.cancel()
                    if (intentionalDisconnect) {
                        if (_phase.value != BleConnectionPhase.OTA_HANDOFF) {
                            _phase.value = BleConnectionPhase.DISCONNECTED
                        }
                    } else {
                        _lastError.value = when (status) {
                            8 -> "Hết thời gian kết nối với S3 (lỗi 8)."
                            133 -> "Tắc phiên BLE Android (lỗi 133), đang dọn và nối lại..."
                            else -> "Mất kết nối BLE (mã $status)."
                        }
                        _phase.value = BleConnectionPhase.DISCONNECTED
                        if (droppedAddr != null) scheduleReconnect(droppedAddr)
                    }
                }
            }
        }

        override fun onMtuChanged(gattRef: BluetoothGatt, mtu: Int, status: Int) {
            negotiatedMtu = if (status == BluetoothGatt.GATT_SUCCESS) mtu.coerceAtLeast(23) else 23
            _lastMtu.value = negotiatedMtu
            pendingMtuDone?.complete(negotiatedMtu)
        }

        override fun onServicesDiscovered(gattRef: BluetoothGatt, status: Int) {
            pendingServicesDone?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicWrite(
            gattRef: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            pendingWriteDone?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(
            gattRef: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            pendingDescriptorDone?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicChanged(
            gattRef: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(value)
        }

        @Deprecated("Legacy callback for API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gattRef: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val bytes = characteristic.value ?: return
                handleIncomingBytes(bytes)
            }
        }
    }

    private suspend fun performHandshake(gattRef: BluetoothGatt) {
        delay(180)
        // 1. Negotiate MTU 247 (gracefully keeps lower MTU if controller limits it)
        val mtuWait = CompletableDeferred<Int>().also { pendingMtuDone = it }
        val mtuSent = runCatching { gattRef.requestMtu(247) }.getOrDefault(false)
        if (mtuSent) {
            withTimeoutOrNull(1800L) { mtuWait.await() }
        }
        pendingMtuDone = null

        // 2. Discover Services
        val svcWait = CompletableDeferred<Boolean>().also { pendingServicesDone = it }
        val svcSent = runCatching { gattRef.discoverServices() }.getOrDefault(false)
        val discovered = if (svcSent) withTimeoutOrNull(3500L) { svcWait.await() } ?: false else false
        pendingServicesDone = null
        if (!discovered) {
            _lastError.value = "Không đọc được dịch vụ BLE trên S3."
            disconnect()
            return
        }

        val service = gattRef.getService(serviceUuid)
        if (service == null) {
            _lastError.value = "Thiết bị này không có Service Orin Audio."
            disconnect()
            return
        }

        controlChar = service.getCharacteristic(controlUuid)
        telemetryChar = service.getCharacteristic(telemetryUuid)
        stateChar = service.getCharacteristic(stateUuid)

        if (controlChar == null || stateChar == null) {
            _lastError.value = "Thiếu kênh BLE Control/State trên firmware S3."
            disconnect()
            return
        }

        // 3. Sequentially enable CCCD notifications
        telemetryChar?.let { enableNotifyLocked(gattRef, it) }
        val stateNotifyOk = stateChar?.let { enableNotifyLocked(gattRef, it) } ?: false
        if (!stateNotifyOk) {
            _lastError.value = "Không bật được kênh Notify State."
            disconnect()
            return
        }

        // 4. Request full state snapshot before unlocking UI writes
        _phase.value = BleConnectionPhase.SYNCING
        lastHeartbeatMs = System.currentTimeMillis()
        _connectedAddress.value?.let(onSaveLastAddress)
        sendCommand(OrinProtocol.CMD_SYNC_ALL, requireAck = false)

        // Allow firmware up to 1.2s to deliver CHUNK_SYNC_DONE; mark READY gracefully once active
        delay(1200)
        if (_phase.value == BleConnectionPhase.SYNCING) {
            _phase.value = BleConnectionPhase.READY
        }
        startHeartbeatWatchdog()
    }

    private suspend fun enableNotifyLocked(
        gattRef: BluetoothGatt,
        ch: BluetoothGattCharacteristic
    ): Boolean = gattMutex.withLock {
        runCatching { gattRef.setCharacteristicNotification(ch, true) }.getOrDefault(false)
        val desc = ch.getDescriptor(cccdUuid) ?: return@withLock true
        val done = CompletableDeferred<Boolean>()
        pendingDescriptorDone = done
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gattRef.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gattRef.writeDescriptor(desc)
        }
        val res = if (ok) withTimeoutOrNull(1500L) { done.await() } ?: false else false
        pendingDescriptorDone = null
        res
    }

    private fun handleIncomingBytes(chunk: ByteArray) {
        val frames = frameParser.feed(chunk)
        for (frame in frames) {
            when (frame.cmd) {
                OrinProtocol.CMD_ACK -> {
                    OrinPayloads.decodeAck(frame.payload)?.let { ack ->
                        pendingAcks.remove(ack.ackedSeq)?.complete(ack)
                        _events.tryEmit(BleEvent.Ack(ack))
                    }
                }
                OrinProtocol.EVT_TELEMETRY -> {
                    OrinPayloads.decodeTelemetry(frame.payload)?.let {
                        _events.tryEmit(BleEvent.Telemetry(it))
                    }
                }
                OrinProtocol.EVT_STATE_HEARTBEAT -> {
                    lastHeartbeatMs = System.currentTimeMillis()
                    OrinPayloads.decodeHeartbeat(frame.payload)?.let {
                        _events.tryEmit(BleEvent.Heartbeat(it))
                    }
                }
                OrinProtocol.EVT_BOARD_INFO -> {
                    OrinPayloads.decodeBoardInfo(frame.payload)?.let {
                        _connectedName.value = it.bleCtrlName
                        _events.tryEmit(BleEvent.BoardInfo(it))
                    }
                }
                OrinProtocol.EVT_SYNC_CHUNK -> {
                    OrinPayloads.decodeSyncChunk(frame.payload)?.let { sync ->
                        _events.tryEmit(BleEvent.SyncData(sync))
                        if (sync is SyncChunk.Done && _phase.value == BleConnectionPhase.SYNCING) {
                            _phase.value = BleConnectionPhase.READY
                        }
                    }
                }
            }
        }
    }

    private fun startHeartbeatWatchdog() {
        heartbeatWatchdogJob?.cancel()
        heartbeatWatchdogJob = scope.launch {
            while (!intentionalDisconnect && (_phase.value == BleConnectionPhase.READY || _phase.value == BleConnectionPhase.SYNCING)) {
                delay(3000)
                if (System.currentTimeMillis() - lastHeartbeatMs > 4500) {
                    sendCommand(OrinProtocol.CMD_PING, requireAck = false)
                }
            }
        }
    }

    private fun scheduleReconnect(address: String) {
        reconnectJob?.cancel()
        val delays = longArrayOf(1000L, 2000L, 4000L, 8000L)
        if (reconnectAttempt >= delays.size) return
        val waitMs = delays[reconnectAttempt++]
        reconnectJob = scope.launch {
            delay(waitMs)
            if (!intentionalDisconnect && isBluetoothEnabled() && _phase.value == BleConnectionPhase.DISCONNECTED) {
                connect(address)
            }
        }
    }

    private fun closeGattLocked() {
        controlChar = null
        telemetryChar = null
        stateChar = null
        val old = gatt
        gatt = null
        if (old != null) {
            runCatching { old.disconnect() }
            runCatching { old.close() }
        }
    }

    private fun failPendingOperations() {
        pendingWriteDone?.complete(false)
        pendingDescriptorDone?.complete(false)
        pendingServicesDone?.complete(false)
        pendingMtuDone?.complete(23)
        pendingAcks.values.forEach { it.complete(AckPacket(0, 0, 0xFF)) }
        pendingAcks.clear()
    }

    private fun safeDeviceName(device: BluetoothDevice): String? =
        runCatching { device.name }.getOrNull()
}
