package com.orin.audio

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
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.util.UUID

enum class BleConnState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED
}

data class OrinDeviceUi(
    val state: BleConnState = BleConnState.DISCONNECTED,
    val deviceName: String = "",
    val deviceAddress: String = "",
    val serviceUuid: String = "",
    val lastTelemetry: String = "",
    val statusNote: String = "Chưa kết nối loa",
    val rssi: Int = 0
)

@SuppressLint("MissingPermission")
class OrinBleManager(private val context: Context) {

    companion object {
        // Primary Orin-Audio app UUID + Drive Orin-Acoustic-DSP fallback UUID
        val SERVICE_UUID_PRIMARY: UUID = UUID.fromString("9f1e0001-6a4b-4c2d-9e8a-0f1a2b3c4d5e")
        val SERVICE_UUID_ALT: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val SUPPORTED_SERVICES = setOf(SERVICE_UUID_PRIMARY, SERVICE_UUID_ALT)
        private const val SCAN_TIMEOUT_MS = 12_000L
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter

    private var activeGatt: BluetoothGatt? = null
    private var rxWriteChar: BluetoothGattCharacteristic? = null
    private var txNotifyChar: BluetoothGattCharacteristic? = null
    private var isScanning = false

    private val _uiState = MutableStateFlow(OrinDeviceUi())
    val uiState: StateFlow<OrinDeviceUi> = _uiState.asStateFlow()

    private val scanTimeoutRunnable = Runnable {
        if (isScanning && _uiState.value.state == BleConnState.SCANNING) {
            stopScanInternal()
            _uiState.value = _uiState.value.copy(
                state = BleConnState.DISCONNECTED,
                statusNote = "Không tìm thấy loa Orin trong vùng phủ sóng"
            )
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val advName = result.scanRecord?.deviceName ?: device.name ?: ""
            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid } ?: emptyList()

            val matchByUuid = uuids.any { it in SUPPORTED_SERVICES }
            val matchByName = advName.contains("Orin", ignoreCase = true)

            if (matchByUuid || matchByName) {
                stopScanInternal()
                connectToDevice(device, advName.ifBlank { "Orin DSP" }, result.rssi)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            stopScanInternal()
            _uiState.value = _uiState.value.copy(
                state = BleConnState.DISCONNECTED,
                statusNote = "Lỗi quét BLE ($errorCode)"
            )
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS && newState != BluetoothProfile.STATE_CONNECTED) {
                closeGattInternal()
                _uiState.value = _uiState.value.copy(
                    state = BleConnState.DISCONNECTED,
                    statusNote = "Mất kết nối (mã $status)"
                )
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _uiState.value = _uiState.value.copy(
                        state = BleConnState.CONNECTING,
                        statusNote = "Đã bắt tay, đang đọc dịch vụ DSP..."
                    )
                    mainHandler.post {
                        if (!gatt.requestMtu(247)) {
                            gatt.discoverServices()
                        }
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGattInternal()
                    _uiState.value = _uiState.value.copy(
                        state = BleConnState.DISCONNECTED,
                        serviceUuid = "",
                        statusNote = "Đã ngắt kết nối loa"
                    )
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            mainHandler.post {
                gatt.discoverServices()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeGattInternal()
                _uiState.value = _uiState.value.copy(
                    state = BleConnState.DISCONNECTED,
                    statusNote = "Không đọc được GATT ($status)"
                )
                return
            }

            val targetService = SUPPORTED_SERVICES.firstNotNullOfOrNull { gatt.getService(it) }
            if (targetService == null) {
                closeGattInternal()
                _uiState.value = _uiState.value.copy(
                    state = BleConnState.DISCONNECTED,
                    statusNote = "Sai Service UUID Orin trên thiết bị"
                )
                return
            }

            rxWriteChar = targetService.characteristics.firstOrNull { ch ->
                val p = ch.properties
                (p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                    (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
            }
            txNotifyChar = targetService.characteristics.firstOrNull { ch ->
                val p = ch.properties
                (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                    (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
            }

            if (rxWriteChar == null) {
                closeGattInternal()
                _uiState.value = _uiState.value.copy(
                    state = BleConnState.DISCONNECTED,
                    statusNote = "Không tìm thấy kênh ghi RX trên ESP32-S3"
                )
                return
            }

            txNotifyChar?.let { notifyChar ->
                gatt.setCharacteristicNotification(notifyChar, true)
                val cccd = notifyChar.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    writeDescriptorCompat(gatt, cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                }
            }

            _uiState.value = _uiState.value.copy(
                state = BleConnState.CONNECTED,
                serviceUuid = targetService.uuid.toString(),
                statusNote = "Đã khóa kết nối 1-1"
            )
            sendCommand("SYNC")
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                val data = characteristic.value ?: return
                handleTelemetry(data)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleTelemetry(value)
        }
    }

    private fun handleTelemetry(bytes: ByteArray) {
        val text = String(bytes, StandardCharsets.UTF_8).trim()
        if (text.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(lastTelemetry = text)
        }
    }

    fun startScanAndConnect() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _uiState.value = _uiState.value.copy(
                state = BleConnState.DISCONNECTED,
                statusNote = "Hãy bật Bluetooth trên điện thoại"
            )
            return
        }

        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _uiState.value = _uiState.value.copy(
                state = BleConnState.DISCONNECTED,
                statusNote = "BLE Scanner không sẵn sàng"
            )
            return
        }

        disconnect()
        isScanning = true
        _uiState.value = _uiState.value.copy(
            state = BleConnState.SCANNING,
            statusNote = "Đang tìm Orin DSP..."
        )

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanner.startScan(null, settings, scanCallback)
        mainHandler.removeCallbacks(scanTimeoutRunnable)
        mainHandler.postDelayed(scanTimeoutRunnable, SCAN_TIMEOUT_MS)
    }

    private fun stopScanInternal() {
        mainHandler.removeCallbacks(scanTimeoutRunnable)
        if (isScanning) {
            try {
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: Exception) {
            }
            isScanning = false
        }
    }

    private fun connectToDevice(device: BluetoothDevice, label: String, rssi: Int) {
        _uiState.value = _uiState.value.copy(
            state = BleConnState.CONNECTING,
            deviceName = label,
            deviceAddress = device.address,
            rssi = rssi,
            statusNote = "Đang kết nối $label..."
        )
        activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnect() {
        stopScanInternal()
        closeGattInternal()
        _uiState.value = _uiState.value.copy(
            state = BleConnState.DISCONNECTED,
            serviceUuid = "",
            lastTelemetry = "",
            statusNote = "Đã ngắt kết nối"
        )
    }

    private fun closeGattInternal() {
        rxWriteChar = null
        txNotifyChar = null
        val g = activeGatt
        activeGatt = null
        if (g != null) {
            try {
                g.disconnect()
                g.close()
            } catch (_: Exception) {
            }
        }
    }

    fun sendCommand(cmd: String): Boolean {
        val gatt = activeGatt ?: return false
        val ch = rxWriteChar ?: return false
        val payload = (cmd.trim() + "\n").toByteArray(StandardCharsets.UTF_8)
        val writeType = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(ch, payload, writeType) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            ch.value = payload
            ch.writeType = writeType
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(ch)
        }
    }

    private fun writeDescriptorCompat(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        value: ByteArray
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, value)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }
}
