package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.AlertLanguage
import com.example.model.DetectionSensitivity
import com.example.model.ObstacleCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class MultilingualTtsManager(context: Context) {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _localeStatus = MutableStateFlow("Initializing voice engine…")
    val localeStatus: StateFlow<String> = _localeStatus.asStateFlow()

    private val _isCooldownActive = MutableStateFlow(false)
    val isCooldownActive: StateFlow<Boolean> = _isCooldownActive.asStateFlow()

    @Volatile
    private var lastAlertTimeMs: Long = 0L

    @Volatile
    private var isSpeakingNow: Boolean = false

    private var currentLanguage: AlertLanguage? = null
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                _isReady.value = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeakingNow = true
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeakingNow = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeakingNow = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        isSpeakingNow = false
                    }
                })
                applyLanguage(AlertLanguage.ENGLISH)
            } else {
                _isReady.value = false
                _localeStatus.value = "Voice engine unavailable on device"
                Log.w(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    fun applyLanguage(language: AlertLanguage) {
        val engine = tts ?: return
        if (!_isReady.value) return
        if (currentLanguage == language) return

        val result = engine.setLanguage(language.locale)
        currentLanguage = language
        _localeStatus.value = when (result) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE ->
                "${language.englishName} voice active"
            TextToSpeech.LANG_MISSING_DATA -> {
                if (language == AlertLanguage.MARATHI) {
                    engine.setLanguage(Locale.forLanguageTag("hi-IN"))
                }
                "${language.englishName} voice pack missing — using fallback"
            }
            TextToSpeech.LANG_NOT_SUPPORTED -> {
                if (language == AlertLanguage.MARATHI) {
                    engine.setLanguage(Locale.forLanguageTag("hi-IN"))
                } else {
                    engine.setLanguage(Locale.US)
                }
                "${language.englishName} unsupported on TTS engine — using fallback"
            }
            else -> "${language.englishName} selected"
        }
    }

    fun speakObstacleAlert(
        category: ObstacleCategory,
        language: AlertLanguage,
        cooldownSeconds: Float,
        speechRate: Float,
        speechVolume: Float
    ): Boolean {
        val engine = tts ?: return false
        if (!_isReady.value) return false

        val now = System.currentTimeMillis()
        val cooldownMs = (cooldownSeconds * 1000L).toLong()
        if (isSpeakingNow || engine.isSpeaking || (now - lastAlertTimeMs) < cooldownMs) {
            _isCooldownActive.value = true
            return false
        }

        _isCooldownActive.value = false
        lastAlertTimeMs = now
        applyLanguage(language)
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume.coerceIn(0.1f, 1.0f))
        }
        val utteranceId = "alert_${category.name}_$now"
        engine.speak(category.alertPhrase(language), TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        return true
    }

    fun refreshCooldownFlag(cooldownSeconds: Float) {
        val now = System.currentTimeMillis()
        val cooldownMs = (cooldownSeconds * 1000L).toLong()
        _isCooldownActive.value = (now - lastAlertTimeMs) < cooldownMs
    }

    fun speakConfirmation(
        text: String,
        language: AlertLanguage,
        speechRate: Float,
        speechVolume: Float
    ) {
        val engine = tts ?: return
        if (!_isReady.value) return
        applyLanguage(language)
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume.coerceIn(0.1f, 1.0f))
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "confirm_${System.currentTimeMillis()}")
    }

    fun speakLanguageSelected(language: AlertLanguage, speechRate: Float, speechVolume: Float) {
        currentLanguage = null // Force language re-application
        speakConfirmation(language.selectionConfirmation, language, speechRate, speechVolume)
    }

    fun speakSensitivitySelected(
        sensitivity: DetectionSensitivity,
        language: AlertLanguage,
        speechRate: Float,
        speechVolume: Float
    ) {
        val phrase = when (language) {
            AlertLanguage.ENGLISH -> "Sensitivity set to ${sensitivity.label}"
            AlertLanguage.HINDI -> when (sensitivity) {
                DetectionSensitivity.LOW -> "संवेदनशीलता कम पर सेट है"
                DetectionSensitivity.MEDIUM -> "संवेदनशीलता मध्यम पर सेट है"
                DetectionSensitivity.HIGH -> "संवेदनशीलता उच्च पर सेट है"
            }
            AlertLanguage.MARATHI -> when (sensitivity) {
                DetectionSensitivity.LOW -> "संवेदनशीलता कमी ठेवली आहे"
                DetectionSensitivity.MEDIUM -> "संवेदनशीलता मध्यम ठेवली आहे"
                DetectionSensitivity.HIGH -> "संवेदनशीलता जास्त ठेवली आहे"
            }
        }
        speakConfirmation(phrase, language, speechRate, speechVolume)
    }

    fun speakCooldownSelected(
        seconds: Float,
        language: AlertLanguage,
        speechRate: Float,
        speechVolume: Float
    ) {
        val formatted = String.format(Locale.US, "%.1f", seconds)
        val phrase = when (language) {
            AlertLanguage.ENGLISH -> "Alert cooldown $formatted seconds"
            AlertLanguage.HINDI -> "अलर्ट अंतराल $formatted सेकंड"
            AlertLanguage.MARATHI -> "सूचना अंतर $formatted सेकंद"
        }
        speakConfirmation(phrase, language, speechRate, speechVolume)
    }

    fun speakSpeechRateUpdated(
        rate: Float,
        language: AlertLanguage,
        speechVolume: Float
    ) {
        val formatted = String.format(Locale.US, "%.1f", rate)
        val phrase = when (language) {
            AlertLanguage.ENGLISH -> "Speech rate $formatted"
            AlertLanguage.HINDI -> "बोलने की गति $formatted"
            AlertLanguage.MARATHI -> "बोलण्याचा वेग $formatted"
        }
        speakConfirmation(phrase, language, rate, speechVolume)
    }

    fun speakVolumeUpdated(
        volume: Float,
        language: AlertLanguage,
        speechRate: Float
    ) {
        val pct = (volume * 100).toInt()
        val phrase = when (language) {
            AlertLanguage.ENGLISH -> "Voice volume $pct percent"
            AlertLanguage.HINDI -> "आवाज़ $pct प्रतिशत"
            AlertLanguage.MARATHI -> "आवाज $pct टक्के"
        }
        speakConfirmation(phrase, language, speechRate, volume)
    }

    fun speakCategoryToggled(
        category: ObstacleCategory,
        enabled: Boolean,
        language: AlertLanguage,
        speechRate: Float,
        speechVolume: Float
    ) {
        val name = category.localizedName(language)
        val phrase = when (language) {
            AlertLanguage.ENGLISH -> "$name alerts ${if (enabled) "enabled" else "disabled"}"
            AlertLanguage.HINDI -> "$name अलर्ट ${if (enabled) "चालू" else "बंद"}"
            AlertLanguage.MARATHI -> "$name सूचना ${if (enabled) "सुरू" else "बंद"}"
        }
        speakConfirmation(phrase, language, speechRate, speechVolume)
    }

    fun speakVoiceMuteToggled(
        muted: Boolean,
        language: AlertLanguage,
        speechRate: Float,
        speechVolume: Float
    ) {
        val phrase = when (language) {
            AlertLanguage.ENGLISH -> if (muted) "Voice alerts muted" else "Voice alerts active"
            AlertLanguage.HINDI -> if (muted) "आवाज़ अलर्ट बंद" else "आवाज़ अलर्ट चालू"
            AlertLanguage.MARATHI -> if (muted) "आवाज सूचना बंद" else "आवाज सूचना सुरू"
        }
        speakConfirmation(phrase, language, speechRate, speechVolume)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    companion object {
        private const val TAG = "MultilingualTtsManager"
    }
}
