package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MultilingualTtsManager
import com.example.data.SettingsRepository
import com.example.hardware.ArduinoHardwareManager
import com.example.model.AlertLanguage
import com.example.model.ArduinoConnectionMode
import com.example.model.ArduinoConnectionState
import com.example.model.DetectedObstacle
import com.example.model.DetectionSensitivity
import com.example.model.HardwareDeviceItem
import com.example.model.ObstacleCategory
import com.example.model.VisionSettings
import com.example.vision.FrameAnalysisResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VisionUiState(
    val settings: VisionSettings = VisionSettings(),
    val detectedObstacles: List<DetectedObstacle> = emptyList(),
    val primaryDangerObstacle: DetectedObstacle? = null,
    val frameWidth: Int = 480,
    val frameHeight: Int = 640,
    val inferenceTimeMs: Long = 0L,
    val arduinoState: ArduinoConnectionState = ArduinoConnectionState.Disconnected(),
    val bluetoothDevices: List<HardwareDeviceItem> = emptyList(),
    val usbDevices: List<HardwareDeviceItem> = emptyList(),
    val isScanningBluetooth: Boolean = false,
    val lastSignalSent: Char = '0',
    val isBuzzerTesting: Boolean = false,
    val ttsReady: Boolean = false,
    val ttsLocaleStatus: String = "Initializing voice engine…",
    val isCooldownActive: Boolean = false,
    val statusBannerMessage: String? = null
)

class VisionViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    val ttsManager = MultilingualTtsManager(application)
    val hardwareManager = ArduinoHardwareManager(application)

    private val _frameResult = MutableStateFlow(
        FrameAnalysisResult(
            obstacles = emptyList(),
            frameWidth = 480,
            frameHeight = 640,
            inferenceTimeMs = 0L
        )
    )
    private val _bannerMessage = MutableStateFlow<String?>(null)

    private val settingsFlow: StateFlow<VisionSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = VisionSettings()
        )

    private data class CoreTelemetry(
        val settings: VisionSettings,
        val frame: FrameAnalysisResult,
        val arduinoState: ArduinoConnectionState,
        val lastSignal: Char,
        val isTesting: Boolean
    )

    private data class DeviceInventory(
        val btDevices: List<HardwareDeviceItem>,
        val usbDevices: List<HardwareDeviceItem>,
        val isScanning: Boolean,
        val ttsReady: Boolean,
        val ttsStatus: String,
        val cooldownActive: Boolean,
        val banner: String?
    )

    private val coreTelemetryFlow = combine(
        settingsFlow,
        _frameResult,
        hardwareManager.connectionState,
        hardwareManager.lastSignalSent,
        hardwareManager.isBuzzerTesting
    ) { settings, frame, arduino, signal, testing ->
        CoreTelemetry(settings, frame, arduino, signal, testing)
    }

    private val deviceInventoryFlow = combine(
        hardwareManager.bluetoothDevices,
        hardwareManager.usbDevices,
        hardwareManager.isScanningBluetooth,
        ttsManager.isReady,
        ttsManager.localeStatus,
        ttsManager.isCooldownActive,
        _bannerMessage
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        DeviceInventory(
            btDevices = args[0] as List<HardwareDeviceItem>,
            usbDevices = args[1] as List<HardwareDeviceItem>,
            isScanning = args[2] as Boolean,
            ttsReady = args[3] as Boolean,
            ttsStatus = args[4] as String,
            cooldownActive = args[5] as Boolean,
            banner = args[6] as String?
        )
    }

    val uiState: StateFlow<VisionUiState> = combine(
        coreTelemetryFlow,
        deviceInventoryFlow
    ) { core, inv ->
        val primaryDanger = core.frame.obstacles
            .firstOrNull { it.isInDangerZone && it.isFilterEnabled }
        VisionUiState(
            settings = core.settings,
            detectedObstacles = core.frame.obstacles,
            primaryDangerObstacle = primaryDanger,
            frameWidth = core.frame.frameWidth,
            frameHeight = core.frame.frameHeight,
            inferenceTimeMs = core.frame.inferenceTimeMs,
            arduinoState = core.arduinoState,
            bluetoothDevices = inv.btDevices,
            usbDevices = inv.usbDevices,
            isScanningBluetooth = inv.isScanning,
            lastSignalSent = core.lastSignal,
            isBuzzerTesting = core.isTesting,
            ttsReady = inv.ttsReady,
            ttsLocaleStatus = inv.ttsStatus,
            isCooldownActive = inv.cooldownActive,
            statusBannerMessage = inv.banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = VisionUiState()
    )

    private var wasDangerActiveLastFrame = false

    init {
        viewModelScope.launch {
            settingsFlow.collect { settings ->
                ttsManager.applyLanguage(settings.language)
            }
        }
        hardwareManager.refreshUsbDevices()
        if (hardwareManager.hasBluetoothPermissions()) {
            hardwareManager.refreshBluetoothDevices()
        }
    }

    fun currentSettings(): VisionSettings = settingsFlow.value

    fun onFrameAnalyzed(result: FrameAnalysisResult) {
        _frameResult.value = result
        val settings = settingsFlow.value
        val dangerObstacle = result.obstacles
            .firstOrNull { it.isInDangerZone && it.isFilterEnabled }

        val hasDanger = dangerObstacle != null
        hardwareManager.sendObstacleSignal(hasDanger)
        ttsManager.refreshCooldownFlag(settings.cooldownSeconds)

        if (dangerObstacle != null) {
            if (!wasDangerActiveLastFrame) {
                hardwareManager.triggerHapticPulse()
            }
            if (!settings.voiceMuted) {
                ttsManager.speakObstacleAlert(
                    category = dangerObstacle.category,
                    language = settings.language,
                    cooldownSeconds = settings.cooldownSeconds,
                    speechRate = settings.speechRate,
                    speechVolume = settings.speechVolume
                )
            }
        }
        wasDangerActiveLastFrame = hasDanger
    }

    fun selectLanguage(language: AlertLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
            val s = settingsFlow.value
            ttsManager.speakLanguageSelected(language, s.speechRate, s.speechVolume)
        }
    }

    fun selectSensitivityPreset(sensitivity: DetectionSensitivity) {
        viewModelScope.launch {
            settingsRepository.setThresholdPercent(sensitivity.defaultThresholdPercent)
            val s = settingsFlow.value
            ttsManager.speakSensitivitySelected(sensitivity, s.language, s.speechRate, s.speechVolume)
        }
    }

    fun updateThresholdPercent(percent: Int, announce: Boolean) {
        viewModelScope.launch {
            settingsRepository.setThresholdPercent(percent)
            if (announce) {
                val s = settingsFlow.value
                val derived = DetectionSensitivity.fromThresholdPercent(percent)
                ttsManager.speakSensitivitySelected(derived, s.language, s.speechRate, s.speechVolume)
            }
        }
    }

    fun updateCooldownSeconds(seconds: Float, announce: Boolean) {
        viewModelScope.launch {
            settingsRepository.setCooldownSeconds(seconds)
            if (announce) {
                val s = settingsFlow.value
                ttsManager.speakCooldownSelected(seconds, s.language, s.speechRate, s.speechVolume)
            }
        }
    }

    fun updateSpeechRate(rate: Float, announce: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSpeechRate(rate)
            if (announce) {
                val s = settingsFlow.value
                ttsManager.speakSpeechRateUpdated(rate, s.language, s.speechVolume)
            }
        }
    }

    fun updateSpeechVolume(volume: Float, announce: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSpeechVolume(volume)
            if (announce) {
                val s = settingsFlow.value
                ttsManager.speakVolumeUpdated(volume, s.language, s.speechRate)
            }
        }
    }

    fun toggleVoiceMuted() {
        viewModelScope.launch {
            val s = settingsFlow.value
            val nextMuted = !s.voiceMuted
            settingsRepository.setVoiceMuted(nextMuted)
            ttsManager.speakVoiceMuteToggled(nextMuted, s.language, s.speechRate, s.speechVolume)
        }
    }

    fun toggleCategoryFilter(category: ObstacleCategory, enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setCategoryEnabled(category, enabled)
            val s = settingsFlow.value
            ttsManager.speakCategoryToggled(category, enabled, s.language, s.speechRate, s.speechVolume)
        }
    }

    fun selectArduinoMode(mode: ArduinoConnectionMode) {
        viewModelScope.launch {
            settingsRepository.setArduinoMode(mode)
            if (mode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                hardwareManager.refreshBluetoothDevices()
            } else {
                hardwareManager.refreshUsbDevices()
            }
            val s = settingsFlow.value
            val phrase = when (s.language) {
                AlertLanguage.ENGLISH ->
                    if (mode == ArduinoConnectionMode.BLUETOOTH_SPP) "Bluetooth mode selected"
                    else "USB serial mode selected"
                AlertLanguage.HINDI ->
                    if (mode == ArduinoConnectionMode.BLUETOOTH_SPP) "ब्लूटूथ मोड चुना गया"
                    else "यूएसबी सीरियल मोड चुना गया"
                AlertLanguage.MARATHI ->
                    if (mode == ArduinoConnectionMode.BLUETOOTH_SPP) "ब्लूटूथ मोड निवडला आहे"
                    else "यूएसबी सिरीयल मोड निवडला आहे"
            }
            ttsManager.speakConfirmation(phrase, s.language, s.speechRate, s.speechVolume)
        }
    }

    fun refreshBluetoothDevices() {
        hardwareManager.refreshBluetoothDevices()
    }

    fun startBluetoothScan() {
        hardwareManager.startBluetoothDiscovery()
    }

    fun refreshUsbDevices() {
        hardwareManager.refreshUsbDevices()
    }

    fun connectBluetoothDevice(address: String) {
        viewModelScope.launch {
            settingsRepository.setPreferredBluetoothAddress(address)
        }
        hardwareManager.connectBluetooth(address)
    }

    fun connectUsbDevice(deviceId: String) {
        hardwareManager.connectUsbDevice(deviceId)
    }

    fun disconnectArduino() {
        hardwareManager.disconnect()
    }

    fun testBuzzer() {
        val connected = hardwareManager.testBuzzer()
        val s = settingsFlow.value
        val message = if (connected) {
            "Pin 8 Buzzer HIGH ('1') sent"
        } else {
            "Simulated Pin 8 trigger — connect Arduino in Settings"
        }
        _bannerMessage.value = message

        val spoken = when (s.language) {
            AlertLanguage.ENGLISH ->
                if (connected) "Testing buzzer" else "Arduino not connected"
            AlertLanguage.HINDI ->
                if (connected) "बज़र टेस्ट हो रहा है" else "आर्डुइनो जुड़ा नहीं है"
            AlertLanguage.MARATHI ->
                if (connected) "बझर तपासणी सुरू आहे" else "आर्डुइनो जोडलेले नाही"
        }
        ttsManager.speakConfirmation(spoken, s.language, s.speechRate, s.speechVolume)
    }

    fun clearBannerMessage() {
        _bannerMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
        hardwareManager.release()
    }
}
