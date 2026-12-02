package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.AudioRecorderAndAnalyzer
import com.example.domain.LiveAudioMetrics
import com.example.domain.ScriptParserEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalibrationUiState(
    val isTestingMic: Boolean = false,
    val isReadingPassage: Boolean = false,
    val liveAudio: LiveAudioMetrics = LiveAudioMetrics(),
    val measuredWpm: Float? = null,
    val measuredPitchHz: Float? = null,
    val measuredNoiseFloorDb: Float? = null,
    val statusMessage: String? = null
)

class CalibrationViewModel(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalibrationUiState())
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private val audioEngine = AudioRecorderAndAnalyzer()
    private var passageStartMs: Long = 0L
    private var noiseSamples = mutableListOf<Float>()

    init {
        viewModelScope.launch {
            audioEngine.liveMetrics.collect { m ->
                if (_uiState.value.isTestingMic && !m.isSpeechActive && m.currentDb > -72f) {
                    noiseSamples.add(m.currentDb)
                }
                _uiState.value = _uiState.value.copy(liveAudio = m)
            }
        }
    }

    fun toggleMicTest() {
        if (_uiState.value.isTestingMic) {
            viewModelScope.launch {
                audioEngine.stopAndSummarize()
                val noise = if (noiseSamples.isNotEmpty()) {
                    noiseSamples.sorted()[noiseSamples.size / 2]
                } else -52f
                _uiState.value = _uiState.value.copy(
                    isTestingMic = false,
                    measuredNoiseFloorDb = noise
                )
            }
        } else {
            noiseSamples.clear()
            val ok = audioEngine.start(
                scope = viewModelScope,
                targetWavFile = null,
                keepFile = false
            )
            _uiState.value = _uiState.value.copy(
                isTestingMic = ok,
                isReadingPassage = false,
                statusMessage = if (!ok) "Microphone unavailable" else null
            )
        }
    }

    fun startBaselineReading() {
        audioEngine.stopImmediately()
        passageStartMs = System.currentTimeMillis()
        val ok = audioEngine.start(
            scope = viewModelScope,
            targetWavFile = null,
            keepFile = false,
            noiseFloorDb = _uiState.value.measuredNoiseFloorDb ?: -52f
        )
        _uiState.value = _uiState.value.copy(
            isTestingMic = false,
            isReadingPassage = ok,
            statusMessage = null
        )
    }

    fun finishBaselineReading(passageText: String) {
        val elapsedMs = (System.currentTimeMillis() - passageStartMs).coerceAtLeast(3_000L)
        viewModelScope.launch {
            val summary = audioEngine.stopAndSummarize()
            val words = ScriptParserEngine.parse(passageText).speakableWordCount.coerceAtLeast(10)
            val wpm = (words / (elapsedMs / 60_000f)).coerceIn(65f, 240f)
            val pitch = summary.medianPitchHz ?: 0f
            val noise = _uiState.value.measuredNoiseFloorDb ?: -52f
            preferencesRepository.saveCalibrationBaseline(
                wpm = wpm,
                medianPitchHz = pitch,
                noiseFloorDb = noise
            )
            _uiState.value = _uiState.value.copy(
                isReadingPassage = false,
                measuredWpm = wpm,
                measuredPitchHz = summary.medianPitchHz,
                statusMessage = "Saved"
            )
        }
    }

    fun addGlossaryTerm(term: String) {
        val cleaned = term.trim()
        if (cleaned.isEmpty()) return
        val updated = (preferences.value.personalGlossary + cleaned).distinct()
        viewModelScope.launch {
            preferencesRepository.updatePersonalGlossary(updated)
        }
    }

    fun removeGlossaryTerm(term: String) {
        val updated = preferences.value.personalGlossary.filterNot { it == term }
        viewModelScope.launch {
            preferencesRepository.updatePersonalGlossary(updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopImmediately()
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalibrationViewModel(preferencesRepository) as T
        }
    }
}
