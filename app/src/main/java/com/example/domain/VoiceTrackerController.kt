package com.example.domain

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceTrackerState(
    val isAvailable: Boolean = true,
    val isListening: Boolean = false,
    val rmsDb: Float = 0f,
    val lastPartialText: String = "",
    val errorNote: String? = null
)

/**
 * Main-thread Android SpeechRecognizer controller preferring on-device offline recognition.
 * Continuously restarts listening segments during a session and exposes clean fallback errors
 * when speech recognition is unavailable or interrupted.
 */
class VoiceTrackerController(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var keepRunning: Boolean = false
    private var activeLocale: String = "ru-RU"
    private var onHypothesisCallback: ((String, Boolean) -> Unit)? = null
    private var consecutiveErrors = 0

    private val _state = MutableStateFlow(
        VoiceTrackerState(isAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceTrackerState> = _state.asStateFlow()

    fun start(localeTag: String, onHypothesis: (text: String, isFinal: Boolean) -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.value = VoiceTrackerState(
                    isAvailable = false,
                    isListening = false,
                    errorNote = "Speech recognition service is not installed on this device"
                )
                return@post
            }
            activeLocale = localeTag
            onHypothesisCallback = onHypothesis
            keepRunning = true
            consecutiveErrors = 0
            startSessionInternal()
        }
    }

    fun stop() {
        mainHandler.post {
            keepRunning = false
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
            _state.value = _state.value.copy(isListening = false)
        }
    }

    private fun startSessionInternal() {
        if (!keepRunning) return
        runCatching { recognizer?.destroy() }
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                consecutiveErrors = 0
                _state.value = _state.value.copy(isListening = true, errorNote = null)
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                _state.value = _state.value.copy(rmsDb = rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false)
            }

            override fun onError(error: Int) {
                _state.value = _state.value.copy(isListening = false)
                val fatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                    error == SpeechRecognizer.ERROR_CLIENT
                if (fatal || consecutiveErrors >= 4) {
                    keepRunning = false
                    _state.value = _state.value.copy(
                        errorNote = mapError(error)
                    )
                } else if (keepRunning) {
                    consecutiveErrors++
                    mainHandler.postDelayed({ startSessionInternal() }, 350L)
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    _state.value = _state.value.copy(lastPartialText = text)
                    onHypothesisCallback?.invoke(text, true)
                }
                if (keepRunning) {
                    mainHandler.postDelayed({ startSessionInternal() }, 120L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    _state.value = _state.value.copy(lastPartialText = text)
                    onHypothesisCallback?.invoke(text, false)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            sr.startListening(intent)
        }.onFailure {
            keepRunning = false
            _state.value = _state.value.copy(
                isListening = false,
                errorNote = it.message ?: "Failed to start SpeechRecognizer"
            )
        }
    }

    private fun mapError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
        SpeechRecognizer.ERROR_AUDIO -> "Audio input busy or unavailable"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Offline speech pack unavailable on device"
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
        else -> "Speech recognizer unavailable (code $code)"
    }
}
