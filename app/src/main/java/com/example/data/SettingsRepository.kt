package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AlertLanguage
import com.example.model.ArduinoConnectionMode
import com.example.model.DetectionSensitivity
import com.example.model.ObstacleCategory
import com.example.model.VisionSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.visionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vision_ai_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("alert_language")
        val THRESHOLD_PERCENT = intPreferencesKey("threshold_percent")
        val COOLDOWN_SECONDS = floatPreferencesKey("cooldown_seconds")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val VOICE_MUTED = booleanPreferencesKey("voice_muted")
        val ENABLE_CHAIR = booleanPreferencesKey("enable_chair")
        val ENABLE_TABLE = booleanPreferencesKey("enable_table")
        val ENABLE_PERSON = booleanPreferencesKey("enable_person")
        val ENABLE_OTHER = booleanPreferencesKey("enable_other")
        val ARDUINO_MODE = stringPreferencesKey("arduino_mode")
        val PREFERRED_BT_ADDRESS = stringPreferencesKey("preferred_bt_address")
    }

    val settingsFlow: Flow<VisionSettings> = context.visionDataStore.data.map { prefs ->
        val threshold = (prefs[Keys.THRESHOLD_PERCENT] ?: 12).coerceIn(4, 35)
        VisionSettings(
            language = AlertLanguage.fromCode(prefs[Keys.LANGUAGE]),
            sensitivity = DetectionSensitivity.fromThresholdPercent(threshold),
            thresholdPercent = threshold,
            cooldownSeconds = (prefs[Keys.COOLDOWN_SECONDS] ?: 2.5f).coerceIn(1.0f, 5.0f),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.0f),
            speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.1f, 1.0f),
            voiceMuted = prefs[Keys.VOICE_MUTED] ?: false,
            enableChair = prefs[Keys.ENABLE_CHAIR] ?: true,
            enableTable = prefs[Keys.ENABLE_TABLE] ?: true,
            enablePerson = prefs[Keys.ENABLE_PERSON] ?: true,
            enableOther = prefs[Keys.ENABLE_OTHER] ?: true,
            arduinoMode = ArduinoConnectionMode.fromName(prefs[Keys.ARDUINO_MODE]),
            preferredBluetoothAddress = prefs[Keys.PREFERRED_BT_ADDRESS] ?: ""
        )
    }

    suspend fun setLanguage(language: AlertLanguage) {
        context.visionDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThresholdPercent(percent: Int) {
        context.visionDataStore.edit { it[Keys.THRESHOLD_PERCENT] = percent.coerceIn(4, 35) }
    }

    suspend fun setCooldownSeconds(seconds: Float) {
        context.visionDataStore.edit { it[Keys.COOLDOWN_SECONDS] = seconds.coerceIn(1.0f, 5.0f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.visionDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setSpeechVolume(volume: Float) {
        context.visionDataStore.edit { it[Keys.SPEECH_VOLUME] = volume.coerceIn(0.1f, 1.0f) }
    }

    suspend fun setVoiceMuted(muted: Boolean) {
        context.visionDataStore.edit { it[Keys.VOICE_MUTED] = muted }
    }

    suspend fun setCategoryEnabled(category: ObstacleCategory, enabled: Boolean) {
        context.visionDataStore.edit { prefs ->
            when (category) {
                ObstacleCategory.CHAIR -> prefs[Keys.ENABLE_CHAIR] = enabled
                ObstacleCategory.TABLE -> prefs[Keys.ENABLE_TABLE] = enabled
                ObstacleCategory.PERSON -> prefs[Keys.ENABLE_PERSON] = enabled
                ObstacleCategory.OTHER -> prefs[Keys.ENABLE_OTHER] = enabled
            }
        }
    }

    suspend fun setArduinoMode(mode: ArduinoConnectionMode) {
        context.visionDataStore.edit { it[Keys.ARDUINO_MODE] = mode.name }
    }

    suspend fun setPreferredBluetoothAddress(address: String) {
        context.visionDataStore.edit { it[Keys.PREFERRED_BT_ADDRESS] = address }
    }
}
