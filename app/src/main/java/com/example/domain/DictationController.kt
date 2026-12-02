package com.example.domain

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class DictationState(
    val isRecording: Boolean = false,
    val isOnDeviceEngine: Boolean = false,
    val finalText: String = "",
    val partialText: String = "",
    val rmsLevel: Float = 0f,
    val errorMessage: String? = null
) {
    val combinedText: String
        get() = buildString {
            append(finalText.trim())
            if (partialText.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append(partialText.trim())
            }
        }
}

/**
 * Continuous Voice-to-Script dictation controller.
 * Uses Android's On-Device SpeechRecognizer (API 33+) with built-in automatic punctuation
 * (`EXTRA_ENABLE_FORMATTING = FORMATTING_OPTIMIZE_QUALITY`) and offline preference for RU/EN/PL/FR,
 * gracefully falling back to the standard Android SpeechRecognizer when on-device packs are absent.
 */
class DictationController(private val appContext: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var activeLocaleTag: String = "ru-RU"
    private var shouldContinue = false

    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state.asStateFlow()

    fun isOnDeviceSupported(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)
    }

    fun setEditedText(newText: String) {
        _state.value = _state.value.copy(finalText = newText, partialText = "")
    }

    fun clear() {
        _state.value = _state.value.copy(finalText = "", partialText = "", errorMessage = null)
    }

    fun start(localeTag: String) {
        activeLocaleTag = localeTag
        shouldContinue = true
        mainHandler.post {
            val useOnDevice = isOnDeviceSupported()
            if (!useOnDevice && !SpeechRecognizer.isRecognitionAvailable(appContext)) {
                shouldContinue = false
                _state.value = _state.value.copy(
                    isRecording = false,
                    errorMessage = "Speech recognition service is not installed on this device."
                )
                return@post
            }
            destroyRecognizer()
            recognizer = createBestRecognizer(useOnDevice)?.also { sr ->
                sr.setRecognitionListener(listener)
            }
            if (recognizer == null) {
                shouldContinue = false
                _state.value = _state.value.copy(
                    isRecording = false,
                    errorMessage = "Could not initialize speech recognizer."
                )
                return@post
            }
            _state.value = _state.value.copy(
                isRecording = true,
                isOnDeviceEngine = useOnDevice,
                errorMessage = null
            )
            beginListeningSession()
        }
    }

    fun stop() {
        shouldContinue = false
        mainHandler.post {
            // Commit any lingering partial text so user never loses the last phrase
            val cur = _state.value
            val merged = cur.combinedText
            _state.value = cur.copy(
                isRecording = false,
                finalText = merged,
                partialText = "",
                rmsLevel = 0f
            )
            runCatching { recognizer?.stopListening() }
            destroyRecognizer()
        }
    }

    private fun createBestRecognizer(preferOnDevice: Boolean): SpeechRecognizer? {
        if (preferOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val onDevice = runCatching {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            }.getOrNull()
            if (onDevice != null) return onDevice
        }
        return runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
    }

    private fun beginListeningSession() {
        if (!shouldContinue) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putExtra(
                    RecognizerIntent.EXTRA_ENABLE_FORMATTING,
                    RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY
                )
            }
        }
        runCatching { recognizer?.startListening(intent) }.onFailure {
            _state.value = _state.value.copy(
                isRecording = false,
                errorMessage = it.localizedMessage ?: "Failed to start dictation"
            )
            shouldContinue = false
        }
    }

    private fun scheduleRestart(delayMs: Long = 220L) {
        if (!shouldContinue) return
        mainHandler.postDelayed({
            if (shouldContinue) beginListeningSession()
        }, delayMs)
    }

    private fun destroyRecognizer() {
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = _state.value.copy(isRecording = true, errorMessage = null)
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(rmsLevel = norm)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(rmsLevel = 0f)
        }

        override fun onError(error: Int) {
            val isTransient = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
            if (isTransient && shouldContinue) {
                scheduleRestart(320L)
            } else if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                error == SpeechRecognizer.ERROR_NETWORK
            ) {
                // If on-device model lacks this language pack, fall back to system recognizer once
                if (_state.value.isOnDeviceEngine && shouldContinue) {
                    destroyRecognizer()
                    recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()?.also {
                        it.setRecognitionListener(this)
                    }
                    _state.value = _state.value.copy(isOnDeviceEngine = false)
                    scheduleRestart(300L)
                } else {
                    shouldContinue = false
                    _state.value = _state.value.copy(
                        isRecording = false,
                        rmsLevel = 0f,
                        errorMessage = "Language pack ($activeLocaleTag) unavailable offline."
                    )
                }
            } else {
                shouldContinue = false
                _state.value = _state.value.copy(
                    isRecording = false,
                    rmsLevel = 0f,
                    errorMessage = "ASR error ($error)"
                )
            }
        }

        override fun onResults(results: Bundle?) {
            val best = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (best.isNotEmpty()) {
                val formatted = formatUtterance(best)
                val existing = _state.value.finalText.trim()
                val updated = if (existing.isEmpty()) formatted else "$existing $formatted"
                _state.value = _state.value.copy(
                    finalText = updated,
                    partialText = ""
                )
            } else {
                _state.value = _state.value.copy(partialText = "")
            }
            scheduleRestart(180L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _state.value = _state.value.copy(partialText = partial)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun formatUtterance(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return trimmed
        val capitalized = trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.forLanguageTag(activeLocaleTag)) else ch.toString()
        }
        val endsWithPunct = capitalized.endsWith(".") ||
            capitalized.endsWith("!") ||
            capitalized.endsWith("?") ||
            capitalized.endsWith("…")
        return if (endsWithPunct) capitalized else "$capitalized."
    }
}
