package com.example.controller

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.SupportedLanguage
import com.example.data.VoiceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class SpeechController(
    private val context: Context,
    private val onPartialText: (String) -> Unit,
    private val onFinalText: (String) -> Unit,
    private val onSpeechError: (String, Boolean) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var currentSettings = VoiceSettings()
    private var continuousModeRequested = false

    private val _rmsNormalized = MutableStateFlow(0f)
    val rmsNormalized: StateFlow<Float> = _rmsNormalized.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceInfo>>(emptyList())
    val availableVoices: StateFlow<List<VoiceInfo>> = _availableVoices.asStateFlow()

    private val _speechAvailable = MutableStateFlow(true)
    val speechAvailable: StateFlow<Boolean> = _speechAvailable.asStateFlow()

    init {
        mainHandler.post {
            _speechAvailable.value = SpeechRecognizer.isRecognitionAvailable(context)
            textToSpeech = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsSettings(currentSettings)
            loadVoicesForLanguage(currentSettings.language)
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post { onSpeakingStateChanged(true) }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post { onSpeakingStateChanged(false) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post { onSpeakingStateChanged(false) }
                }
            })
        }
    }

    fun updateSettings(settings: VoiceSettings) {
        val langChanged = currentSettings.language != settings.language
        currentSettings = settings
        if (ttsReady) {
            applyTtsSettings(settings)
            if (langChanged) loadVoicesForLanguage(settings.language)
        }
    }

    private fun applyTtsSettings(settings: VoiceSettings) {
        val tts = textToSpeech ?: return
        tts.setSpeechRate(settings.speechRate.coerceIn(0.6f, 1.8f))
        tts.setPitch(settings.voicePitch.coerceIn(0.7f, 1.5f))
        val targetLocale = settings.language.ttsLocale
        val res = tts.setLanguage(targetLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US)
        }
        if (settings.selectedVoiceName.isNotBlank()) {
            val voice = tts.voices?.firstOrNull { it.name == settings.selectedVoiceName }
            if (voice != null) tts.voice = voice
        }
    }

    private fun loadVoicesForLanguage(language: SupportedLanguage) {
        val tts = textToSpeech ?: return
        val voices: List<Voice> = try {
            tts.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val matching = voices.filter {
            it.locale.language.equals(language.code, ignoreCase = true) ||
                it.locale.language.equals("en", ignoreCase = true)
        }.sortedWith(compareBy({ !it.locale.language.equals(language.code, true) }, { it.isNetworkConnectionRequired }, { it.name }))
            .take(12)
            .map {
                VoiceInfo(
                    name = it.name,
                    label = buildString {
                        append(it.locale.displayLanguage)
                        if (it.locale.country.isNotBlank()) append(" (${it.locale.country})")
                        append(if (it.isNetworkConnectionRequired) " • Online" else " • Offline")
                    },
                    isOffline = !it.isNetworkConnectionRequired
                )
            }
        _availableVoices.value = matching
    }

    fun startListening(settings: VoiceSettings, continuous: Boolean) {
        currentSettings = settings
        continuousModeRequested = continuous
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _speechAvailable.value = false
                onSpeechError("Speech recognition service isn't available on this device.", false)
                return@post
            }
            _speechAvailable.value = true
            try {
                // Stop speaking before opening mic so assistant doesn't hear itself
                textToSpeech?.stop()
                onSpeakingStateChanged(false)

                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                        setRecognitionListener(recognitionListener)
                    }
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, settings.language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                    if (settings.offlineModeOnly) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                    // Tune silence window using microphone sensitivity setting
                    val silenceMs = (1900L + ((1f - settings.micSensitivity) * 1400L)).toLong()
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, silenceMs)
                }
                _isListening.value = true
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {
                _isListening.value = false
                onSpeechError("Unable to start the microphone recognizer. Please try again.", false)
            }
        }
    }

    fun stopListening() {
        continuousModeRequested = false
        mainHandler.post {
            _isListening.value = false
            _rmsNormalized.value = 0f
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
                // ignored
            }
        }
    }

    fun speak(text: String, flush: Boolean = true) {
        if (text.isBlank()) return
        mainHandler.post {
            if (!ttsReady) return@post
            val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            textToSpeech?.speak(text, mode, null, "zadi_utt_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            textToSpeech?.stop()
            onSpeakingStateChanged(false)
        }
    }

    fun release() {
        mainHandler.post {
            continuousModeRequested = false
            _isListening.value = false
            _rmsNormalized.value = 0f
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
                textToSpeech?.stop()
                textToSpeech?.shutdown()
                textToSpeech = null
            } catch (_: Exception) {
                // ignored
            }
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val sensitivityBoost = 0.65f + (currentSettings.micSensitivity * 0.7f)
            val norm = (((rmsdB + 2f) / 12f) * sensitivityBoost).coerceIn(0f, 1f)
            _rmsNormalized.value = norm
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _rmsNormalized.value = 0f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _rmsNormalized.value = 0f
            val (message, canRestart) = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that. Please try speaking clearly." to true
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected." to true
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access." to false
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required." to false
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Network required for online speech recognition. Try enabling Offline mode or check your connection." to false
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer is busy. Retrying shortly." to true
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    "Selected speech language isn't installed on this device." to false
                else -> "Speech recognition paused." to false
            }
            onSpeechError(message, canRestart && continuousModeRequested)
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _rmsNormalized.value = 0f
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                onFinalText(best)
            } else {
                onSpeechError("I didn't catch any command.", continuousModeRequested)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) onPartialText(partial)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    data class VoiceInfo(
        val name: String,
        val label: String,
        val isOffline: Boolean
    )
}
