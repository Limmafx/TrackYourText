package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.ActivePhaseSnapshot
import com.example.domain.SpeechCategory
import com.example.domain.SpeechExercise
import com.example.domain.SpeechTrainerCatalog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SpeechTrainerUiState(
    val selectedCategory: SpeechCategory? = null,
    val activeExerciseId: String? = null,
    val isGuidedWarmup: Boolean = false,
    val warmupStepIndex: Int = 0,
    val isRunning: Boolean = false,
    val elapsedMs: Long = 0L,
    val isExerciseFinished: Boolean = false,
    val warmupCompletedBanner: Boolean = false,
    val completedExerciseIdsToday: Set<String> = emptySet()
)

class SpeechTrainerViewModel(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpeechTrainerUiState())
    val uiState: StateFlow<SpeechTrainerUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private var tickJob: Job? = null

    fun selectCategory(category: SpeechCategory?) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
    }

    fun openExercise(exercise: SpeechExercise) {
        stopTicker()
        _uiState.value = _uiState.value.copy(
            activeExerciseId = exercise.id,
            isGuidedWarmup = false,
            warmupStepIndex = 0,
            isRunning = false,
            elapsedMs = 0L,
            isExerciseFinished = false,
            warmupCompletedBanner = false
        )
    }

    fun startGuidedWarmup(language: AppLanguage) {
        stopTicker()
        val first = SpeechTrainerCatalog.quickWarmupExercises(language).firstOrNull() ?: return
        _uiState.value = _uiState.value.copy(
            activeExerciseId = first.id,
            isGuidedWarmup = true,
            warmupStepIndex = 0,
            isRunning = false,
            elapsedMs = 0L,
            isExerciseFinished = false,
            warmupCompletedBanner = false
        )
        startTicker(first)
    }

    fun closeActiveExercise() {
        stopTicker()
        _uiState.value = _uiState.value.copy(
            activeExerciseId = null,
            isGuidedWarmup = false,
            isRunning = false,
            elapsedMs = 0L,
            isExerciseFinished = false
        )
    }

    fun togglePlayPause(exercise: SpeechExercise) {
        val s = _uiState.value
        if (s.isRunning) {
            stopTicker()
            _uiState.value = s.copy(isRunning = false)
        } else {
            if (s.isExerciseFinished) {
                _uiState.value = s.copy(elapsedMs = 0L, isExerciseFinished = false)
            }
            startTicker(exercise)
        }
    }

    fun resetExercise() {
        stopTicker()
        _uiState.value = _uiState.value.copy(
            isRunning = false,
            elapsedMs = 0L,
            isExerciseFinished = false
        )
    }

    fun advanceGuidedWarmup(language: AppLanguage) {
        stopTicker()
        val sequence = SpeechTrainerCatalog.quickWarmupExercises(language)
        val cur = _uiState.value
        val nextIdx = cur.warmupStepIndex + 1
        val completedSet = cur.activeExerciseId?.let { cur.completedExerciseIdsToday + it } ?: cur.completedExerciseIdsToday
        if (nextIdx >= sequence.size) {
            viewModelScope.launch { preferencesRepository.incrementCompletedWarmups() }
            _uiState.value = cur.copy(
                activeExerciseId = null,
                isGuidedWarmup = false,
                warmupStepIndex = 0,
                isRunning = false,
                elapsedMs = 0L,
                isExerciseFinished = false,
                warmupCompletedBanner = true,
                completedExerciseIdsToday = completedSet
            )
        } else {
            val nextEx = sequence[nextIdx]
            _uiState.value = cur.copy(
                activeExerciseId = nextEx.id,
                warmupStepIndex = nextIdx,
                isRunning = false,
                elapsedMs = 0L,
                isExerciseFinished = false,
                completedExerciseIdsToday = completedSet
            )
            startTicker(nextEx)
        }
    }

    fun dismissWarmupCompleteBanner() {
        _uiState.value = _uiState.value.copy(warmupCompletedBanner = false)
    }

    fun currentPhaseFor(exercise: SpeechExercise): ActivePhaseSnapshot {
        return SpeechTrainerCatalog.resolvePhase(exercise.phases, _uiState.value.elapsedMs)
    }

    private fun startTicker(exercise: SpeechExercise) {
        stopTicker()
        val targetMs = exercise.durationSec * 1000L
        _uiState.value = _uiState.value.copy(isRunning = true, isExerciseFinished = false)
        tickJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val cur = _uiState.value
                val nextElapsed = (cur.elapsedMs + 100L).coerceAtMost(targetMs)
                if (nextElapsed >= targetMs) {
                    val updatedCompleted = cur.completedExerciseIdsToday + exercise.id
                    _uiState.value = cur.copy(
                        elapsedMs = targetMs,
                        isRunning = false,
                        isExerciseFinished = true,
                        completedExerciseIdsToday = updatedCompleted
                    )
                    if (!cur.isGuidedWarmup) {
                        // Track individual completion cleanly
                    }
                    break
                } else {
                    _uiState.value = cur.copy(elapsedMs = nextElapsed)
                }
            }
        }
    }

    private fun stopTicker() {
        tickJob?.cancel()
        tickJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTicker()
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SpeechTrainerViewModel(preferencesRepository) as T
        }
    }
}
