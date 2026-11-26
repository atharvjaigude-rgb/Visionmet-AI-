package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.ArduinoConnectionMode
import com.example.model.ArduinoConnectionState
import com.example.model.HardwareDeviceItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

class ArduinoHardwareManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _connectionState =
        MutableStateFlow<ArduinoConnectionState>(ArduinoConnectionState.Disconnected())
    val connectionState: StateFlow<ArduinoConnectionState> = _connectionState.asStateFlow()

    private val _bluetoothDevices = MutableStateFlow<List<HardwareDeviceItem>>(emptyList())
    val bluetoothDevices: StateFlow<List<HardwareDeviceItem>> = _bluetoothDevices.asStateFlow()

    private val _usbDevices = MutableStateFlow<List<HardwareDeviceItem>>(emptyList())
    val usbDevices: StateFlow<List<HardwareDeviceItem>> = _usbDevices.asStateFlow()

    private val _isScanningBluetooth = MutableStateFlow(false)
    val isScanningBluetooth: StateFlow<Boolean> = _isScanningBluetooth.asStateFlow()

    private val _lastSignalSent = MutableStateFlow('0')
    val lastSignalSent: StateFlow<Char> = _lastSignalSent.asStateFlow()

    private val _isBuzzerTesting = MutableStateFlow(false)
    val isBuzzerTesting: StateFlow<Boolean> = _isBuzzerTesting.asStateFlow()

    private var btSocket: BluetoothSocket? = null
    private var btOutputStream: OutputStream? = null

    private var usbConnection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var usbOutEndpoint: UsbEndpoint? = null
    private var pendingUsbDevice: UsbDevice? = null

    private var lastDangerStateSent: Boolean? = null
    private var lastTransmitTimeMs: Long = 0L
    private var buzzerTestJob: Job? = null

    private val discoveredDevicesMap = linkedMapOf<String, HardwareDeviceItem>()

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(
                                BluetoothDevice.EXTRA_DEVICE,
                                BluetoothDevice::class.java
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                    if (device != null && hasBluetoothConnectPermission()) {
                        val name = device.name ?: "Unnamed Bluetooth"
                        val addr = device.address ?: return
                        val paired = device.bondState == BluetoothDevice.BOND_BONDED
                        discoveredDevicesMap[addr] = HardwareDeviceItem(
                            id = addr,
                            name = name,
                            detail = if (paired) "$addr • Paired" else "$addr • Nearby",
                            isPairedOrAttached = paired
                        )
                        _bluetoothDevices.value = discoveredDevicesMap.values.toList()
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanningBluetooth.value = false
                }
            }
        }
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_PERMISSION -> {
                    val device: UsbDevice? =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(
                                UsbManager.EXTRA_DEVICE,
                                UsbDevice::class.java
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        }
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        scope.launch { openUsbSerialConnection(device) }
                    } else {
                        _connectionState.value =
                            ArduinoConnectionState.Error("USB permission denied by user")
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    refreshUsbDevices()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val detached: UsbDevice? =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(
                                UsbManager.EXTRA_DEVICE,
                                UsbDevice::class.java
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        }
                    if (detached != null && pendingUsbDevice?.deviceId == detached.deviceId) {
                        closeUsb()
                        _connectionState.value =
                            ArduinoConnectionState.Disconnected("USB device unplugged")
                    }
                    refreshUsbDevices()
                }
            }
        }
    }

    init {
        val btFilter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ContextCompat.registerReceiver(
            context,
            bluetoothReceiver,
            btFilter,
            ContextCompat.RECEIVER_EXPORTED
        )

        val usbFilter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(
            context,
            usbReceiver,
            usbFilter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_SCAN
                ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBluetoothDevices() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _bluetoothDevices.value = emptyList()
            return
        }
        if (!hasBluetoothConnectPermission()) {
            _bluetoothDevices.value = emptyList()
            return
        }
        try {
            val bonded = adapter.bondedDevices.orEmpty()
            for (device in bonded) {
                val addr = device.address ?: continue
                val name = device.name ?: "Bluetooth Device"
                discoveredDevicesMap[addr] = HardwareDeviceItem(
                    id = addr,
                    name = name,
                    detail = "$addr • Paired",
                    isPairedOrAttached = true
                )
            }
            _bluetoothDevices.value = discoveredDevicesMap.values
                .sortedWith(compareByDescending<HardwareDeviceItem> {
                    it.name.contains("HC-", ignoreCase = true) ||
                        it.name.contains("Arduino", ignoreCase = true)
                }.thenByDescending { it.isPairedOrAttached })
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing BT permission on refresh", se)
        }
    }

    @SuppressLint("MissingPermission")
    fun startBluetoothDiscovery() {
        val adapter = bluetoothAdapter ?: run {
            _connectionState.value =
                ArduinoConnectionState.Error("Bluetooth hardware not available")
            return
        }
        if (!adapter.isEnabled) {
            _connectionState.value =
                ArduinoConnectionState.Error("Turn on Bluetooth in system settings")
            return
        }
        if (!hasBluetoothPermissions()) {
            _connectionState.value =
                ArduinoConnectionState.Error("Grant Nearby Devices permission to scan")
            return
        }
        refreshBluetoothDevices()
        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            _isScanningBluetooth.value = adapter.startDiscovery()
        } catch (se: SecurityException) {
            _isScanningBluetooth.value = false
            _connectionState.value =
                ArduinoConnectionState.Error("Bluetooth scan permission denied")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBluetoothDiscovery() {
        try {
            if (hasBluetoothPermissions() && bluetoothAdapter?.isDiscovering == true) {
                bluetoothAdapter.cancelDiscovery()
            }
        } catch (_: SecurityException) {
        } finally {
            _isScanningBluetooth.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun connectBluetooth(address: String) {
        val adapter = bluetoothAdapter ?: run {
            _connectionState.value =
                ArduinoConnectionState.Error("Bluetooth not supported on this device")
            return
        }
        if (!adapter.isEnabled) {
            _connectionState.value =
                ArduinoConnectionState.Error("Bluetooth is turned off")
            return
        }
        if (!hasBluetoothConnectPermission()) {
            _connectionState.value =
                ArduinoConnectionState.Error("Bluetooth Connect permission required")
            return
        }

        scope.launch {
            disconnectInternal()
            val device: BluetoothDevice = try {
                adapter.getRemoteDevice(address)
            } catch (e: IllegalArgumentException) {
                _connectionState.value = ArduinoConnectionState.Error("Invalid Bluetooth address")
                return@launch
            }

            val displayName = try {
                device.name ?: address
            } catch (_: SecurityException) {
                address
            }
            _connectionState.value = ArduinoConnectionState.Connecting(displayName)

            try {
                stopBluetoothDiscovery()
                val socket = try {
                    device.createRfcommSocketToServiceRecord(SPP_UUID).apply { connect() }
                } catch (primaryEx: IOException) {
                    Log.w(TAG, "Standard SPP connect failed, trying RFCOMM channel 1", primaryEx)
                    val fallbackMethod = device.javaClass.getMethod(
                        "createRfcommSocket",
                        Int::class.javaPrimitiveType
                    )
                    (fallbackMethod.invoke(device, 1) as BluetoothSocket).apply { connect() }
                }
                btSocket = socket
                btOutputStream = socket.outputStream
                lastDangerStateSent = null
                _connectionState.value = ArduinoConnectionState.Connected(
                    deviceName = displayName,
                    mode = ArduinoConnectionMode.BLUETOOTH_SPP
                )
            } catch (e: Exception) {
                Log.e(TAG, "Bluetooth SPP connection failed", e)
                closeBluetooth()
                _connectionState.value = ArduinoConnectionState.Error(
                    "Could not reach $displayName. Ensure HC-05/HC-06 is powered and paired."
                )
            }
        }
    }

    fun refreshUsbDevices() {
        val manager = usbManager ?: run {
            _usbDevices.value = emptyList()
            return
        }
        val list = manager.deviceList.values.map { dev ->
            val label = dev.productName ?: describeUsbVendor(dev.vendorId)
            HardwareDeviceItem(
                id = dev.deviceName,
                name = label,
                detail = "VID:0x%04X PID:0x%04X • %s".format(
                    dev.vendorId,
                    dev.productId,
                    if (manager.hasPermission(dev)) "Ready" else "Needs USB permission"
                ),
                isPairedOrAttached = true
            )
        }
        _usbDevices.value = list
    }

    fun connectUsbDevice(deviceNameId: String) {
        val manager = usbManager ?: run {
            _connectionState.value = ArduinoConnectionState.Error("USB Host not supported")
            return
        }
        val device = manager.deviceList[deviceNameId] ?: run {
            _connectionState.value = ArduinoConnectionState.Error("USB device not found")
            refreshUsbDevices()
            return
        }
        pendingUsbDevice = device
        val displayName = device.productName ?: describeUsbVendor(device.vendorId)
        _connectionState.value = ArduinoConnectionState.Connecting(displayName)

        if (manager.hasPermission(device)) {
            scope.launch { openUsbSerialConnection(device) }
        } else {
            val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pi = PendingIntent.getBroadcast(context, 0, intent, flags)
            manager.requestPermission(device, pi)
        }
    }

    private suspend fun openUsbSerialConnection(device: UsbDevice) = withContext(Dispatchers.IO) {
        disconnectInternal()
        val manager = usbManager ?: return@withContext
        val displayName = device.productName ?: describeUsbVendor(device.vendorId)
        try {
            val connection = manager.openDevice(device) ?: run {
                _connectionState.value =
                    ArduinoConnectionState.Error("Failed to open USB device $displayName")
                return@withContext
            }

            // Prefer CDC Data interface, else first interface with bulk OUT endpoint
            var selectedIntf: UsbInterface? = null
            var selectedOut: UsbEndpoint? = null

            for (i in 0 until device.interfaceCount) {
                val intf = device.getInterface(i)
                for (e in 0 until intf.endpointCount) {
                    val ep = intf.getEndpoint(e)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                        ep.direction == UsbConstants.USB_DIR_OUT
                    ) {
                        if (intf.interfaceClass == UsbConstants.USB_CLASS_CDC_DATA ||
                            selectedIntf == null
                        ) {
                            selectedIntf = intf
                            selectedOut = ep
                        }
                    }
                }
            }

            if (selectedIntf == null || selectedOut == null) {
                connection.close()
                _connectionState.value =
                    ArduinoConnectionState.Error("No serial bulk OUT endpoint found on $displayName")
                return@withContext
            }

            if (!connection.claimInterface(selectedIntf, true)) {
                connection.close()
                _connectionState.value =
                    ArduinoConnectionState.Error("Could not claim USB interface")
                return@withContext
            }

            // Configure 9600 8N1 for common Arduino USB-Serial bridges
            configureSerialBaud9600(connection, device.vendorId, selectedIntf.id)

            usbConnection = connection
            usbInterface = selectedIntf
            usbOutEndpoint = selectedOut
            pendingUsbDevice = device
            lastDangerStateSent = null

            _connectionState.value = ArduinoConnectionState.Connected(
                deviceName = displayName,
                mode = ArduinoConnectionMode.USB_OTG
            )
            refreshUsbDevices()
        } catch (e: Exception) {
            Log.e(TAG, "USB serial open failed", e)
            closeUsb()
            _connectionState.value =
                ArduinoConnectionState.Error("USB connection error: ${e.message ?: "unknown"}")
        }
    }

    private fun configureSerialBaud9600(
        connection: UsbDeviceConnection,
        vendorId: Int,
        interfaceIndex: Int
    ) {
        when (vendorId) {
            0x1A86 -> {
                // CH340 / CH341 9600 baud init
                connection.controlTransfer(0x40, 0xA1, 0, 0, null, 0, 500)
                connection.controlTransfer(0x40, 0x9A, 0x1312, 0xB202, null, 0, 500)
                connection.controlTransfer(0x40, 0x9A, 0x0F2C, 0x0008, null, 0, 500)
            }
            0x10C4 -> {
                // CP210x 9600 baud
                connection.controlTransfer(0x41, 0x00, 0x0001, interfaceIndex, null, 0, 500)
                val baudBytes = byteArrayOf(0x80.toByte(), 0x25, 0x00, 0x00) // 9600 LE
                connection.controlTransfer(0x41, 0x1E, 0, interfaceIndex, baudBytes, 4, 500)
            }
            0x0403 -> {
                // FTDI 9600 baud
                connection.controlTransfer(0x40, 0x00, 0x0000, 0, null, 0, 500)
                connection.controlTransfer(0x40, 0x03, 0x4138, 0, null, 0, 500)
            }
            else -> {
                // Standard USB CDC-ACM (Arduino Uno R3 ATmega16U2 / R4)
                val lineCoding = byteArrayOf(
                    0x80.toByte(), 0x25, 0x00, 0x00, // 9600 baud little-endian
                    0x00, // 1 stop bit
                    0x00, // No parity
                    0x08  // 8 data bits
                )
                connection.controlTransfer(0x21, 0x20, 0, 0, lineCoding, lineCoding.size, 500)
                connection.controlTransfer(0x21, 0x22, 0x03, 0, null, 0, 500)
            }
        }
    }

    fun sendObstacleSignal(inDangerZone: Boolean) {
        if (_isBuzzerTesting.value) return
        val now = System.currentTimeMillis()
        val stateChanged = lastDangerStateSent != inDangerZone
        val keepAliveDue = (now - lastTransmitTimeMs) > 1500L
        if (!stateChanged && !keepAliveDue) return

        val signalChar = if (inDangerZone) '1' else '0'
        lastDangerStateSent = inDangerZone
        lastTransmitTimeMs = now
        _lastSignalSent.value = signalChar

        if (isConnected()) {
            scope.launch { writeByte(signalChar) }
        }
    }

    fun testBuzzer(): Boolean {
        triggerHapticPulse()
        val connected = isConnected()
        buzzerTestJob?.cancel()
        buzzerTestJob = scope.launch {
            _isBuzzerTesting.value = true
            _lastSignalSent.value = '1'
            if (connected) {
                writeByte('1')
            }
            delay(800L)
            _lastSignalSent.value = '0'
            lastDangerStateSent = false
            if (connected) {
                writeByte('0')
            }
            _isBuzzerTesting.value = false
        }
        return connected
    }

    fun isConnected(): Boolean = _connectionState.value is ArduinoConnectionState.Connected

    private fun writeByte(signal: Char) {
        val bytes = byteArrayOf(signal.code.toByte())
        btOutputStream?.let { stream ->
            try {
                stream.write(bytes)
                stream.flush()
            } catch (e: IOException) {
                Log.e(TAG, "Bluetooth write failed", e)
                closeBluetooth()
                _connectionState.value =
                    ArduinoConnectionState.Error("Bluetooth link lost while transmitting")
            }
            return
        }

        val conn = usbConnection
        val ep = usbOutEndpoint
        if (conn != null && ep != null) {
            val written = conn.bulkTransfer(ep, bytes, bytes.size, 300)
            if (written < 0) {
                Log.e(TAG, "USB bulkTransfer failed: $written")
                closeUsb()
                _connectionState.value =
                    ArduinoConnectionState.Error("USB serial write failed")
            }
        }
    }

    fun disconnect() {
        scope.launch {
            if (isConnected()) {
                writeByte('0')
            }
            disconnectInternal()
            _lastSignalSent.value = '0'
            _connectionState.value = ArduinoConnectionState.Disconnected("Disconnected")
        }
    }

    private fun disconnectInternal() {
        closeBluetooth()
        closeUsb()
        lastDangerStateSent = null
    }

    private fun closeBluetooth() {
        try {
            btOutputStream?.close()
        } catch (_: IOException) {
        }
        try {
            btSocket?.close()
        } catch (_: IOException) {
        }
        btOutputStream = null
        btSocket = null
    }

    private fun closeUsb() {
        try {
            val conn = usbConnection
            val intf = usbInterface
            if (conn != null && intf != null) {
                conn.releaseInterface(intf)
            }
            conn?.close()
        } catch (_: Exception) {
        }
        usbConnection = null
        usbInterface = null
        usbOutEndpoint = null
    }

    fun triggerHapticPulse() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm =
                    context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(
                        VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(90L)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        buzzerTestJob?.cancel()
        disconnectInternal()
        try {
            context.unregisterReceiver(bluetoothReceiver)
        } catch (_: IllegalArgumentException) {
        }
        try {
            context.unregisterReceiver(usbReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun describeUsbVendor(vid: Int): String = when (vid) {
        0x2341, 0x2A03 -> "Arduino Uno (USB CDC)"
        0x1A86 -> "Arduino Clone (CH340 Serial)"
        0x10C4 -> "USB Serial Bridge (CP2102)"
        0x0403 -> "USB Serial Bridge (FTDI)"
        else -> "USB Serial Device"
    }

    companion object {
        private const val TAG = "ArduinoHardwareManager"
        private const val ACTION_USB_PERMISSION = "com.aistudio.visionai.USB_PERMISSION"
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
