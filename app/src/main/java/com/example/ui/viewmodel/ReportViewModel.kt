package com.example.ui.viewmodel

import android.media.MediaPlayer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.SessionEventEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class ReportUiState(
    val session: PracticeSessionEntity? = null,
    val previousSession: PracticeSessionEntity? = null,
    val events: List<SessionEventEntity> = emptyList(),
    val waveform: List<Float> = emptyList(),
    val hasPlayableMedia: Boolean = false,
    val isPlayingMedia: Boolean = false,
    val playbackPositionMs: Long = 0L,
    val playbackDurationMs: Long = 0L,
    val isLoading: Boolean = true
)

class ReportViewModel(
    private val sessionId: Long,
    private val repository: StudioRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportUiState())
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    init {
        viewModelScope.launch {
            repository.observeSession(sessionId).collect { session ->
                if (session != null) {
                    val prev = repository.getPreviousSessionForScript(session.scriptId, session.id)
                    val samples = session.waveformCsv
                        .split(",")
                        .mapNotNull { it.trim().toFloatOrNull() }
                    val fileExists = session.mediaFilePath?.let { File(it).exists() } == true
                    _uiState.value = _uiState.value.copy(
                        session = session,
                        previousSession = prev,
                        waveform = samples,
                        hasPlayableMedia = fileExists,
                        playbackDurationMs = session.durationMs,
                        isLoading = false
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeEvents(sessionId).collect { events ->
                _uiState.value = _uiState.value.copy(events = events)
            }
        }
    }

    fun togglePlayback() {
        val path = _uiState.value.session?.mediaFilePath ?: return
        if (!File(path).exists()) return

        val existing = mediaPlayer
        if (existing != null) {
            if (existing.isPlaying) {
                existing.pause()
                progressJob?.cancel()
                _uiState.value = _uiState.value.copy(isPlayingMedia = false)
            } else {
                existing.start()
                startProgressLoop()
                _uiState.value = _uiState.value.copy(isPlayingMedia = true)
            }
            return
        }

        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                prepare()
                setOnCompletionListener {
                    progressJob?.cancel()
                    _uiState.value = _uiState.value.copy(
                        isPlayingMedia = false,
                        playbackPositionMs = 0L
                    )
                }
                start()
            }
            mediaPlayer = mp
            _uiState.value = _uiState.value.copy(
                isPlayingMedia = true,
                playbackDurationMs = mp.duration.toLong().coerceAtLeast(_uiState.value.session?.durationMs ?: 1L)
            )
            startProgressLoop()
        }
    }

    fun seekToMs(ms: Long) {
        val path = _uiState.value.session?.mediaFilePath
        if (path != null && File(path).exists()) {
            if (mediaPlayer == null) {
                togglePlayback()
            }
            runCatching {
                mediaPlayer?.seekTo(ms.toInt().coerceAtLeast(0))
                _uiState.value = _uiState.value.copy(playbackPositionMs = ms)
            }
        } else {
            _uiState.value = _uiState.value.copy(playbackPositionMs = ms)
        }
    }

    fun toggleEventAnalysisError(event: SessionEventEntity) {
        viewModelScope.launch {
            repository.toggleEventAnalysisError(event.id, !event.markedAsAnalysisError)
        }
    }

    suspend fun buildJsonExport(): String = repository.buildReportJson(sessionId)

    suspend fun buildCsvExport(): String = repository.buildReportCsv(sessionId)

    fun deleteSession(onDeleted: () -> Unit) {
        releasePlayer()
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            onDeleted()
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                val mp = mediaPlayer ?: break
                if (!mp.isPlaying) break
                _uiState.value = _uiState.value.copy(playbackPositionMs = mp.currentPosition.toLong())
                delay(80L)
            }
        }
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    override fun onCleared() {
        super.onCleared()
        releasePlayer()
    }

    class Factory(
        private val sessionId: Long,
        private val repository: StudioRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReportViewModel(sessionId, repository, preferencesRepository) as T
        }
    }
}
