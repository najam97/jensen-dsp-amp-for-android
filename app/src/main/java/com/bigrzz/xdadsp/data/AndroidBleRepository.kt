package com.bigrzz.xdadsp.data

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class NearbyAmp(
    val device: BluetoothDevice,
    val name: String,
    val address: String,
    val rssi: Int,
)

data class BleUiState(
    val status: String = "Bluetooth not connected",
    val scanning: Boolean = false,
    val devices: List<NearbyAmp> = emptyList(),
    val connectedName: String? = null,
    val ready: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val pendingWrites: Int = 0,
    val lastWrite: String? = null,
    val lastNotification: String? = null,
    val error: String? = null,
)

class AndroidBleRepository(private val context: Context) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("0000ae00-0000-1000-8000-00805f9b34fb")
        val WRITE_UUID: UUID = UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb")
        val NOTIFY_UUID: UUID = UUID.fromString("0000ae02-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private const val SCAN_MILLIS = 10_000L
    }

    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val _state = MutableStateFlow(BleUiState())
    val state: StateFlow<BleUiState> = _state.asStateFlow()

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    @Volatile private var activeGatt: BluetoothGatt? = null
    @Volatile private var writeCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile private var connectWaiter: CompletableDeferred<Unit>? = null
    @Volatile private var writeWaiter: CompletableDeferred<Int>? = null
    @Volatile private var intentionalDisconnect = false
    private val writer = SerializedBleWriter(::writeCharacteristic)

    fun hasRequiredPermissions(): Boolean {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    suspend fun scan() {
        if (!hasRequiredPermissions()) {
            _state.update { it.copy(error = "Bluetooth permission is required to scan.") }
            return
        }
        val currentAdapter = adapter
        if (currentAdapter == null) {
            _state.update { it.copy(error = "This device does not provide Bluetooth.") }
            return
        }
        if (!currentAdapter.isEnabled) {
            _state.update { it.copy(error = "Turn on Bluetooth, then scan again.") }
            return
        }
        val currentScanner = currentAdapter.bluetoothLeScanner
        if (currentScanner == null) {
            _state.update { it.copy(error = "Bluetooth scanning is unavailable.") }
            return
        }
        stopScan()
        scanner = currentScanner
        _state.update { it.copy(status = "Scanning nearby Bluetooth devices…", scanning = true, devices = emptyList(), error = null) }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                val name = try {
                    device.name ?: result.scanRecord?.deviceName ?: "Unnamed BLE device"
                } catch (_: SecurityException) {
                    "Bluetooth device"
                }
                val item = NearbyAmp(device, name, device.address, result.rssi)
                _state.update { current ->
                    val next = current.devices.filterNot { it.address == item.address } + item
                    current.copy(devices = next.sortedByDescending { it.rssi })
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _state.update {
                    it.copy(
                        scanning = false,
                        status = "Scan failed",
                        error = "Android BLE scan failed (code $errorCode).",
                    )
                }
            }
        }
        scanCallback = callback
        try {
            currentScanner.startScan(callback)
            delay(SCAN_MILLIS)
            if (_state.value.scanning) {
                _state.update {
                    it.copy(status = if (it.devices.isEmpty()) "No devices found" else "Select an amplifier")
                }
            }
        } catch (error: SecurityException) {
            _state.update { it.copy(status = "Permission needed", error = error.message ?: "Bluetooth permission was denied.") }
        } catch (error: IllegalStateException) {
            _state.update { it.copy(status = "Scan unavailable", error = error.message ?: "Android rejected the BLE scan.") }
        } finally {
            stopScan()
        }
    }

    private fun stopScan() {
        val currentScanner = scanner
        val currentCallback = scanCallback
        if (currentScanner != null && currentCallback != null) {
            try {
                currentScanner.stopScan(currentCallback)
            } catch (_: SecurityException) {
                _state.update { it.copy(error = "Bluetooth permission was revoked while scanning.") }
            }
        }
        scanner = null
        scanCallback = null
        _state.update { if (it.scanning) it.copy(scanning = false) else it }
    }

    suspend fun connect(device: BluetoothDevice) {
        if (!hasRequiredPermissions()) {
            throw IllegalStateException("Bluetooth permission is required to connect.")
        }
        val currentAdapter = adapter ?: throw IllegalStateException("This device does not provide Bluetooth.")
        if (!currentAdapter.isEnabled) throw IllegalStateException("Turn on Bluetooth, then reconnect.")
        disconnect()
        stopScan()
        intentionalDisconnect = false
        val waiter = CompletableDeferred<Unit>()
        connectWaiter = waiter
        _state.update { it.copy(status = "Connecting…", error = null, connectedName = null, ready = false) }
        try {
            val gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
                ?: throw IllegalStateException("Android could not start a GATT connection.")
            activeGatt = gatt
            withTimeout(25_000L) { waiter.await() }
        } catch (error: Exception) {
            _state.update {
                it.copy(status = "Connection failed", ready = false, error = error.message ?: "Could not connect to the amplifier.")
            }
            closeGatt()
            throw error
        } finally {
            if (connectWaiter === waiter) connectWaiter = null
        }
    }

    fun disconnect() {
        intentionalDisconnect = true
        stopScan()
        val gatt = activeGatt
        activeGatt = null
        writeCharacteristic = null
        writeWaiter?.completeExceptionally(IllegalStateException("Disconnected during GATT write."))
        writeWaiter = null
        connectWaiter?.completeExceptionally(IllegalStateException("Connection was cancelled."))
        connectWaiter = null
        if (gatt != null) {
            try {
                gatt.disconnect()
                gatt.close()
            } catch (_: SecurityException) {
                _state.update { it.copy(error = "Bluetooth permission was revoked before disconnect.") }
            }
        }
        _state.update {
            it.copy(status = "Bluetooth not connected", connectedName = null, ready = false, notificationsEnabled = false)
        }
    }

    suspend fun writeFrames(frames: List<ByteArray>) {
        if (!_state.value.ready) throw IllegalStateException("Connect to an amplifier before sending controls.")
        for (frame in frames) {
            _state.update { it.copy(pendingWrites = it.pendingWrites + 1, error = null) }
            try {
                writer.write(frame)
                _state.update {
                    it.copy(
                        pendingWrites = (it.pendingWrites - 1).coerceAtLeast(0),
                        lastWrite = "GATT write callback received; DSP state is not readable.",
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        pendingWrites = (it.pendingWrites - 1).coerceAtLeast(0),
                        error = error.message ?: "Bluetooth write failed.",
                    )
                }
                throw error
            }
        }
    }

    private suspend fun writeCharacteristic(bytes: ByteArray) {
        val gatt = activeGatt ?: throw IllegalStateException("The GATT connection is no longer available.")
        val characteristic = writeCharacteristic
            ?: throw IllegalStateException("AE01 write characteristic was not discovered.")
        val completion = CompletableDeferred<Int>()
        writeWaiter = completion
        try {
            val noResponse =
                (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
            val writeType = if (noResponse) {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }
            val started = if (Build.VERSION.SDK_INT >= 33) {
                gatt.writeCharacteristic(characteristic, bytes, writeType) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                characteristic.value = bytes.copyOf()
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(characteristic)
            }
            if (!started) throw IllegalStateException("Android rejected the AE01 write request.")
            val status = withTimeout(6_000L) { completion.await() }
            if (status != BluetoothGatt.GATT_SUCCESS) {
                throw IllegalStateException("AE01 write callback returned GATT status $status.")
            }
            if (noResponse) delay(50L)
        } catch (error: TimeoutCancellationException) {
            _state.update {
                it.copy(
                    status = "GATT write timed out",
                    ready = false,
                    error = "AE01 did not complete its write callback; reconnect before sending more data.",
                )
            }
            closeGatt()
            throw IllegalStateException("AE01 write callback timed out.", error)
        } finally {
            if (writeWaiter === completion) writeWaiter = null
        }
    }

    private fun closeGatt() {
        val gatt = activeGatt
        activeGatt = null
        writeCharacteristic = null
        if (gatt != null) {
            try {
                gatt.close()
            } catch (_: SecurityException) {
                _state.update { it.copy(error = "Bluetooth permission was revoked before the GATT connection closed.") }
            }
        }
    }

    private fun failConnection(gatt: BluetoothGatt, message: String) {
        _state.update { it.copy(status = "Connection failed", ready = false, error = message) }
        connectWaiter?.completeExceptionally(IllegalStateException(message))
        if (activeGatt === gatt) closeGatt()
    }

    private fun markReady(gatt: BluetoothGatt, notifications: Boolean) {
        val name = try {
            gatt.device.name ?: "Jensen amplifier"
        } catch (_: SecurityException) {
            "Jensen amplifier"
        }
        _state.update {
            it.copy(
                status = "Connected · $name",
                connectedName = name,
                ready = true,
                notificationsEnabled = notifications,
                error = null,
            )
        }
        connectWaiter?.complete(Unit)
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failConnection(gatt, "GATT connection failed (status $status).")
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    activeGatt = gatt
                    _state.update { it.copy(status = "Connected; negotiating BLE packet size…") }
                    if (!gatt.requestMtu(64)) {
                        failConnection(gatt, "Android could not request an MTU large enough for DSP packets.")
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (activeGatt === gatt) {
                        activeGatt = null
                        writeCharacteristic = null
                        writeWaiter?.completeExceptionally(IllegalStateException("Amplifier disconnected during write."))
                        writeWaiter = null
                        _state.update {
                            it.copy(
                                status = if (intentionalDisconnect) "Bluetooth not connected" else "Amplifier disconnected",
                                ready = false,
                                connectedName = null,
                                notificationsEnabled = false,
                                error = if (intentionalDisconnect) it.error else "The amplifier disconnected. Reconnect to continue.",
                            )
                        }
                        try {
                            gatt.close()
                        } catch (_: SecurityException) {
                            _state.update { it.copy(error = "Bluetooth permission was revoked before the GATT connection closed.") }
                        }
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (activeGatt !== gatt) return
            if (status != BluetoothGatt.GATT_SUCCESS || mtu < 33) {
                failConnection(
                    gatt,
                    "The amplifier negotiated MTU $mtu; at least 33 bytes are required for an unfragmented JLBT frame.",
                )
                return
            }
            _state.update { it.copy(status = "BLE packet size ready; discovering Jensen service…") }
            if (!gatt.discoverServices()) failConnection(gatt, "Android could not discover GATT services.")
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failConnection(gatt, "GATT service discovery failed (status $status).")
                return
            }
            val service = gatt.getService(SERVICE_UUID)
            if (service == null) {
                failConnection(gatt, "Jensen AE00 service was not found.")
                return
            }
            val writerCharacteristic = service.getCharacteristic(WRITE_UUID)
            if (writerCharacteristic == null ||
                (writerCharacteristic.properties and (
                    BluetoothGattCharacteristic.PROPERTY_WRITE or
                        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
                    )) == 0
            ) {
                failConnection(gatt, "AE01 is missing or is not writable.")
                return
            }
            writeCharacteristic = writerCharacteristic
            val notifyCharacteristic = service.getCharacteristic(NOTIFY_UUID)
            if (notifyCharacteristic == null) {
                markReady(gatt, false)
                return
            }
            val canNotify =
                (notifyCharacteristic.properties and (
                    BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                        BluetoothGattCharacteristic.PROPERTY_INDICATE
                    )) != 0
            if (!canNotify) {
                markReady(gatt, false)
                return
            }
            if (!gatt.setCharacteristicNotification(notifyCharacteristic, true)) {
                markReady(gatt, false)
                return
            }
            val descriptor = notifyCharacteristic.getDescriptor(CCCD_UUID)
            if (descriptor == null) {
                markReady(gatt, false)
                return
            }
            val enabledValue = if ((notifyCharacteristic.properties and
                BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            ) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            @Suppress("DEPRECATION")
            descriptor.value = enabledValue
            val started = if (Build.VERSION.SDK_INT >= 33) {
                gatt.writeDescriptor(descriptor, enabledValue) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
            if (!started) {
                markReady(gatt, false)
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (descriptor.uuid != CCCD_UUID) return
            markReady(gatt, status == BluetoothGatt.GATT_SUCCESS)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            writeWaiter?.complete(status)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            updateNotification(characteristic.value ?: byteArrayOf())
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            updateNotification(value)
        }
    }

    private fun updateNotification(value: ByteArray) {
        _state.update { it.copy(lastNotification = value.joinToString(" ") { byte -> "%02X".format(byte.toInt() and 0xFF) }) }
    }
}
