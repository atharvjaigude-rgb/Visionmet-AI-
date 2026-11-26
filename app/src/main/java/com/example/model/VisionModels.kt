package com.example.model

import java.util.Locale

enum class ObstacleCategory(
    val englishLabel: String,
    val hindiLabel: String,
    val marathiLabel: String
) {
    CHAIR(
        englishLabel = "Chair",
        hindiLabel = "कुर्सी",
        marathiLabel = "खुर्ची"
    ),
    TABLE(
        englishLabel = "Table",
        hindiLabel = "मेज़",
        marathiLabel = "टेबल"
    ),
    PERSON(
        englishLabel = "Person",
        hindiLabel = "व्यक्ति",
        marathiLabel = "व्यक्ती"
    ),
    OTHER(
        englishLabel = "Obstacle",
        hindiLabel = "रुकावट",
        marathiLabel = "अडथळा"
    );

    fun alertPhrase(language: AlertLanguage): String = when (language) {
        AlertLanguage.ENGLISH -> when (this) {
            CHAIR -> "Chair ahead"
            TABLE -> "Table ahead"
            PERSON -> "Person ahead"
            OTHER -> "Obstacle ahead"
        }
        AlertLanguage.HINDI -> when (this) {
            CHAIR -> "आगे कुर्सी है"
            TABLE -> "आगे मेज़ है"
            PERSON -> "आगे व्यक्ति है"
            OTHER -> "आगे रुकावट है"
        }
        AlertLanguage.MARATHI -> when (this) {
            CHAIR -> "समोर खुर्ची आहे"
            TABLE -> "समोर टेबल आहे"
            PERSON -> "समोर व्यक्ती आहे"
            OTHER -> "समोर अडथळा आहे"
        }
    }

    fun localizedName(language: AlertLanguage): String = when (language) {
        AlertLanguage.ENGLISH -> englishLabel
        AlertLanguage.HINDI -> hindiLabel
        AlertLanguage.MARATHI -> marathiLabel
    }
}

enum class AlertLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val locale: Locale,
    val selectionConfirmation: String,
    val pathClearText: String
) {
    ENGLISH(
        code = "en",
        nativeName = "English",
        englishName = "English",
        locale = Locale.US,
        selectionConfirmation = "English language selected",
        pathClearText = "PATH CLEAR"
    ),
    HINDI(
        code = "hi",
        nativeName = "हिन्दी",
        englishName = "Hindi",
        locale = Locale.forLanguageTag("hi-IN"),
        selectionConfirmation = "हिन्दी भाषा चुनी गई है",
        pathClearText = "रास्ता साफ़ है"
    ),
    MARATHI(
        code = "mr",
        nativeName = "मराठी",
        englishName = "Marathi",
        locale = Locale.forLanguageTag("mr-IN"),
        selectionConfirmation = "मराठी भाषा निवडली आहे",
        pathClearText = "मार्ग मोकळा आहे"
    );

    companion object {
        fun fromCode(code: String?): AlertLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class DetectionSensitivity(
    val label: String,
    val defaultThresholdPercent: Int,
    val description: String
) {
    LOW(
        label = "Low",
        defaultThresholdPercent = 22,
        description = "Alerts only when obstacles are very close (≥22% view)"
    ),
    MEDIUM(
        label = "Medium",
        defaultThresholdPercent = 12,
        description = "Balanced obstacle detection range (≥12% view)"
    ),
    HIGH(
        label = "High",
        defaultThresholdPercent = 5,
        description = "Early warning for distant obstacles (≥5% view)"
    );

    companion object {
        fun fromThresholdPercent(percent: Int): DetectionSensitivity = when {
            percent >= 18 -> LOW
            percent >= 9 -> MEDIUM
            else -> HIGH
        }
    }
}

enum class ArduinoConnectionMode(val label: String) {
    BLUETOOTH_SPP("Bluetooth (HC-05/HC-06)"),
    USB_OTG("USB OTG Serial");

    companion object {
        fun fromName(name: String?): ArduinoConnectionMode =
            entries.firstOrNull { it.name == name } ?: BLUETOOTH_SPP
    }
}

data class DetectedObstacle(
    val id: Int,
    val category: ObstacleCategory,
    val rawLabel: String,
    val confidence: Float,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val frameCoverage: Float,
    val isInDangerZone: Boolean,
    val isFilterEnabled: Boolean
)

data class VisionSettings(
    val language: AlertLanguage = AlertLanguage.ENGLISH,
    val sensitivity: DetectionSensitivity = DetectionSensitivity.MEDIUM,
    val thresholdPercent: Int = 12,
    val cooldownSeconds: Float = 2.5f,
    val speechRate: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val voiceMuted: Boolean = false,
    val enableChair: Boolean = true,
    val enableTable: Boolean = true,
    val enablePerson: Boolean = true,
    val enableOther: Boolean = true,
    val arduinoMode: ArduinoConnectionMode = ArduinoConnectionMode.BLUETOOTH_SPP,
    val preferredBluetoothAddress: String = ""
) {
    fun isCategoryEnabled(category: ObstacleCategory): Boolean = when (category) {
        ObstacleCategory.CHAIR -> enableChair
        ObstacleCategory.TABLE -> enableTable
        ObstacleCategory.PERSON -> enablePerson
        ObstacleCategory.OTHER -> enableOther
    }
}

data class HardwareDeviceItem(
    val id: String,
    val name: String,
    val detail: String,
    val isPairedOrAttached: Boolean
)

sealed class ArduinoConnectionState {
    data class Disconnected(val message: String = "Disconnected") : ArduinoConnectionState()
    data class Connecting(val deviceName: String) : ArduinoConnectionState()
    data class Connected(
        val deviceName: String,
        val mode: ArduinoConnectionMode
    ) : ArduinoConnectionState()
    data class Error(val reason: String) : ArduinoConnectionState()
}
