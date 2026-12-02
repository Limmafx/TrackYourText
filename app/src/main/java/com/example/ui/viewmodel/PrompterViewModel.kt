package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.util.StudioFormatters
import com.example.data.local.DisplayProfilePreset
import com.example.data.local.MediaCaptureType
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.PrompterThemeMode
import com.example.data.local.ScriptEntity
import com.example.data.local.ScrollMode
import com.example.data.local.SessionEventEntity
import com.example.data.local.SessionEventType
import com.example.data.local.TrainingLevel
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StudioRepository
import com.example.domain.AlignmentUpdate
import com.example.domain.AudioRecorderAndAnalyzer
import com.example.domain.EyeGazeTelemetry
import com.example.domain.LiveAudioMetrics
import com.example.domain.ParsedScript
import com.example.domain.ScriptParserEngine
import com.example.domain.ScriptSearchEngine
import com.example.domain.ScriptSearchMatch
import com.example.domain.SpeechAlignerEngine
import com.example.domain.VoiceTrackerController
import com.example.domain.VoiceTrackerState
import com.example.ui.theme.PrompterFontChoice
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class TransportState {
    READY,
    COUNTDOWN,
    PLAYING,
    PAUSED,
    FINISHED
}

enum class CameraMode {
    OFF,
    PREVIEW,
    VIDEO_RECORD
}

data class PrompterUiState(
    val script: ScriptEntity? = null,
    val parsed: ParsedScript = ScriptParserEngine.parse(""),
    val transportState: TransportState = TransportState.READY,
    val countdownRemaining: Int = 0,
    val scrollMode: ScrollMode = ScrollMode.AUTO,
    val speedPxPerSec: Float = 68f,
    val effectiveSpeedPxPerSec: Float = 68f,
    val elapsedMs: Long = 0L,
    val activeTokenIndex: Int = 0,
    val activeSectionIndex: Int = 0,
    val loopSectionIndex: Int? = null, // null = full script
    val positionLost: Boolean = false,
    val manualOverrideNotice: Boolean = false,
    val audioRecordingEnabled: Boolean = false,
    val cameraMode: CameraMode = CameraMode.OFF,
    val isVideoRecordingActive: Boolean = false,
    val pendingVideoFilePath: String? = null,
    val liveAudio: LiveAudioMetrics = LiveAudioMetrics(),
    val voiceState: VoiceTrackerState = VoiceTrackerState(),
    val hardwareBannerMessage: String? = null,
    val controlsVisible: Boolean = true,
    val showQuickSettings: Boolean = false,
    val isSavingSession: Boolean = false,
    val bookmarkCount: Int = 0,
    val eyeGaze: EyeGazeTelemetry = EyeGazeTelemetry(),
    val eyeCalibrationSignal: Int = 0,
    // Word-style Find & Jump in Script + Circular Endless Loop telemetry
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchMatches: List<ScriptSearchMatch> = emptyList(),
    val activeSearchMatchIndex: Int = -1,
    val loopCycleCount: Int = 0
) {
    val activeSearchMatch: ScriptSearchMatch?
        get() = searchMatches.getOrNull(activeSearchMatchIndex)
}

class PrompterViewModel(
    private val appContext: Context,
    private val scriptId: Long,
    initialSectionIndex: Int?,
    private val repository: StudioRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PrompterUiState(
            loopSectionIndex = initialSectionIndex?.takeIf { it >= 0 }
        )
    )
    val uiState: StateFlow<PrompterUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private val audioEngine = AudioRecorderAndAnalyzer()
    private val voiceTracker = VoiceTrackerController(appContext)
    private var aligner: SpeechAlignerEngine? = null

    private var countdownJob: Job? = null
    private var timerJob: Job? = null
    private val sessionEvents = mutableListOf<SessionEventEntity>()
    private val transcriptBuilder = StringBuilder()
    private var sessionStartEpochMs: Long = 0L
    private var activeVideoFile: File? = null
    private var prefsInitialized = false

    init {
        viewModelScope.launch {
            repository.observeScript(scriptId).collect { entity ->
                if (entity != null) {
                    val parsed = ScriptParserEngine.parse(entity.cleanedContent)
                    val curPrefs = preferences.value
                    aligner = SpeechAlignerEngine(parsed.tokens, curPrefs.personalGlossary)
                    val startTok = _uiState.value.loopSectionIndex?.let { secIdx ->
                        parsed.sections.getOrNull(secIdx)?.startTokenIndex
                    } ?: 0
                    aligner?.resetTo(startTok)
                    _uiState.value = _uiState.value.copy(
                        script = entity,
                        parsed = parsed,
                        activeTokenIndex = startTok
                    )
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                if (!prefsInitialized) {
                    prefsInitialized = true
                    _uiState.value = _uiState.value.copy(
                        scrollMode = prefs.defaultScrollMode,
                        speedPxPerSec = prefs.autoScrollSpeedPxPerSec,
                        effectiveSpeedPxPerSec = prefs.autoScrollSpeedPxPerSec
                    )
                } else {
                    val cur = _uiState.value
                    val eff = computeFinalEffectiveSpeed(
                        baseSpeed = cur.speedPxPerSec,
                        elapsedMs = cur.elapsedMs,
                        scrollMode = cur.scrollMode,
                        prefs = prefs,
                        eyeGaze = cur.eyeGaze
                    )
                    if (eff != cur.effectiveSpeedPxPerSec || (!prefs.eyeTrackingEnabled && cur.eyeGaze.active)) {
                        _uiState.value = cur.copy(
                            effectiveSpeedPxPerSec = eff,
                            eyeGaze = if (prefs.eyeTrackingEnabled) cur.eyeGaze else EyeGazeTelemetry()
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            audioEngine.liveMetrics.collect { m ->
                _uiState.value = _uiState.value.copy(
                    liveAudio = m,
                    hardwareBannerMessage = m.errorMessage ?: _uiState.value.hardwareBannerMessage
                )
            }
        }
        viewModelScope.launch {
            voiceTracker.state.collect { vs ->
                _uiState.value = _uiState.value.copy(
                    voiceState = vs,
                    hardwareBannerMessage = vs.errorNote ?: _uiState.value.hardwareBannerMessage
                )
            }
        }
    }

    fun setScrollMode(mode: ScrollMode) {
        val prev = _uiState.value.scrollMode
        if (prev == mode) return
        if (prev == ScrollMode.VOICE) {
            voiceTracker.stop()
        }
        // Microphone arbitration: Voice mode needs SpeechRecognizer mic focus; AudioRecord yields gracefully
        val disableAudioRec = mode == ScrollMode.VOICE && _uiState.value.audioRecordingEnabled
        if (disableAudioRec) {
            audioEngine.stopImmediately()
        }
        _uiState.value = _uiState.value.copy(
            scrollMode = mode,
            positionLost = false,
            audioRecordingEnabled = if (disableAudioRec) false else _uiState.value.audioRecordingEnabled,
            hardwareBannerMessage = null
        )
        viewModelScope.launch {
            preferencesRepository.updateTrainingSettings(scrollMode = mode)
        }
        if (mode == ScrollMode.VOICE && _uiState.value.transportState == TransportState.PLAYING) {
            startVoiceTrackingInternal()
        }
    }

    fun setAudioRecordingEnabled(enabled: Boolean) {
        if (enabled && _uiState.value.scrollMode == ScrollMode.VOICE) {
            // Switch to Auto if user explicitly wants raw WAV AudioRecord to avoid mic contention
            voiceTracker.stop()
            _uiState.value = _uiState.value.copy(
                scrollMode = ScrollMode.AUTO,
                audioRecordingEnabled = true,
                hardwareBannerMessage = null
            )
            return
        }
        if (!enabled) {
            audioEngine.stopImmediately()
        }
        _uiState.value = _uiState.value.copy(audioRecordingEnabled = enabled, hardwareBannerMessage = null)
    }

    fun setCameraMode(mode: CameraMode) {
        // When video recording is enabled, CameraX records audio+video directly into MP4
        val shouldTurnOffWav = mode == CameraMode.VIDEO_RECORD && _uiState.value.audioRecordingEnabled
        if (shouldTurnOffWav) {
            audioEngine.stopImmediately()
        }
        _uiState.value = _uiState.value.copy(
            cameraMode = mode,
            audioRecordingEnabled = if (shouldTurnOffWav) false else _uiState.value.audioRecordingEnabled,
            hardwareBannerMessage = null
        )
    }

    fun createVideoOutputFile(): File {
        val dir = repository.getSessionsMediaDir()
        val file = File(dir, "video_${scriptId}_${System.currentTimeMillis()}.mp4")
        activeVideoFile = file
        _uiState.value = _uiState.value.copy(pendingVideoFilePath = file.absolutePath)
        return file
    }

    fun onVideoRecordingStateChanged(recording: Boolean, error: String? = null) {
        _uiState.value = _uiState.value.copy(
            isVideoRecordingActive = recording,
            hardwareBannerMessage = error ?: _uiState.value.hardwareBannerMessage
        )
    }

    fun toggleControlsVisible() {
        _uiState.value = _uiState.value.copy(controlsVisible = !_uiState.value.controlsVisible)
    }

    fun setShowQuickSettings(show: Boolean) {
        _uiState.value = _uiState.value.copy(showQuickSettings = show)
    }

    fun clearHardwareBanner() {
        _uiState.value = _uiState.value.copy(hardwareBannerMessage = null)
    }

    fun adjustSpeed(deltaPxPerSec: Float) {
        setExactSpeed(_uiState.value.speedPxPerSec + deltaPxPerSec)
    }

    fun setExactSpeed(pxPerSec: Float) {
        val updated = pxPerSec.coerceIn(18f, 260f)
        val cur = _uiState.value
        val eff = computeFinalEffectiveSpeed(
            baseSpeed = updated,
            elapsedMs = cur.elapsedMs,
            scrollMode = cur.scrollMode,
            prefs = preferences.value,
            eyeGaze = cur.eyeGaze
        )
        _uiState.value = cur.copy(
            speedPxPerSec = updated,
            effectiveSpeedPxPerSec = eff
        )
        viewModelScope.launch {
            preferencesRepository.updateTrainingSettings(scrollSpeedPx = updated)
        }
    }

    fun onEyeGazeTelemetry(telemetry: EyeGazeTelemetry) {
        val cur = _uiState.value
        val eff = computeFinalEffectiveSpeed(
            baseSpeed = cur.speedPxPerSec,
            elapsedMs = cur.elapsedMs,
            scrollMode = cur.scrollMode,
            prefs = preferences.value,
            eyeGaze = telemetry
        )
        _uiState.value = cur.copy(
            eyeGaze = telemetry,
            effectiveSpeedPxPerSec = eff
        )
    }

    fun triggerEyeGazeCalibration() {
        _uiState.value = _uiState.value.copy(
            eyeCalibrationSignal = _uiState.value.eyeCalibrationSignal + 1
        )
    }

    fun updateEyeTrackingSettings(
        enabled: Boolean? = null,
        sensitivity: Float? = null,
        pauseOnLookAway: Boolean? = null,
        showHud: Boolean? = null
    ) {
        if (enabled == false) {
            val cur = _uiState.value
            _uiState.value = cur.copy(
                eyeGaze = EyeGazeTelemetry(),
                effectiveSpeedPxPerSec = computeEffectiveRampSpeed(
                    baseSpeed = cur.speedPxPerSec,
                    elapsedMs = cur.elapsedMs,
                    rampEnabled = preferences.value.rampSpeedEnabled,
                    rampMode = preferences.value.rampMode,
                    rampStepPx = preferences.value.rampStepPxPerSec,
                    rampIntervalSec = preferences.value.rampIntervalSec,
                    rampMaxSpeedPx = preferences.value.rampMaxSpeedPxPerSec
                )
            )
        }
        viewModelScope.launch {
            preferencesRepository.updateEyeTrackingSettings(
                enabled = enabled,
                sensitivity = sensitivity,
                pauseOnLookAway = pauseOnLookAway,
                showHud = showHud
            )
        }
    }

    fun setCircularLoopEnabled(enabled: Boolean) {
        if (enabled && _uiState.value.loopSectionIndex != null) {
            _uiState.value = _uiState.value.copy(loopSectionIndex = null)
        }
        if (!enabled) {
            _uiState.value = _uiState.value.copy(loopCycleCount = 0)
        }
        viewModelScope.launch {
            preferencesRepository.updateCircularLoopEnabled(enabled)
        }
    }

    fun incrementLoopCycle() {
        _uiState.value = _uiState.value.copy(loopCycleCount = _uiState.value.loopCycleCount + 1)
    }

    fun resetToStart() {
        aligner?.resetTo(0)
        _uiState.value = _uiState.value.copy(
            activeTokenIndex = 0,
            activeSectionIndex = 0,
            positionLost = false,
            manualOverrideNotice = false
        )
    }

    fun openSearch() {
        if (_uiState.value.transportState == TransportState.PLAYING) {
            pausePlayback()
        }
        val cur = _uiState.value
        val matches = if (cur.searchQuery.isNotBlank()) {
            ScriptSearchEngine.findMatches(
                parsed = cur.parsed,
                query = cur.searchQuery,
                hideCuesAndHeaders = preferences.value.trainingLevel == TrainingLevel.BROADCAST
            )
        } else emptyList()
        _uiState.value = cur.copy(
            isSearchOpen = true,
            controlsVisible = true,
            searchMatches = matches,
            activeSearchMatchIndex = if (matches.isNotEmpty()) 0 else -1
        )
    }

    fun closeSearch() {
        _uiState.value = _uiState.value.copy(
            isSearchOpen = false,
            searchQuery = "",
            searchMatches = emptyList(),
            activeSearchMatchIndex = -1
        )
    }

    fun onSearchQueryChange(query: String) {
        val cur = _uiState.value
        val matches = ScriptSearchEngine.findMatches(
            parsed = cur.parsed,
            query = query,
            hideCuesAndHeaders = preferences.value.trainingLevel == TrainingLevel.BROADCAST
        )
        val nextActive = if (matches.isNotEmpty()) 0 else -1
        _uiState.value = cur.copy(
            searchQuery = query,
            searchMatches = matches,
            activeSearchMatchIndex = nextActive
        )
        matches.getOrNull(nextActive)?.firstTokenIndex?.let { jumpToToken(it) }
    }

    fun stepSearchMatch(delta: Int) {
        val cur = _uiState.value
        if (cur.searchMatches.isEmpty()) return
        val nextIdx = ScriptSearchEngine.stepMatchIndex(
            currentIndex = cur.activeSearchMatchIndex,
            totalMatches = cur.searchMatches.size,
            delta = delta
        )
        _uiState.value = cur.copy(activeSearchMatchIndex = nextIdx)
        cur.searchMatches.getOrNull(nextIdx)?.firstTokenIndex?.let { jumpToToken(it) }
    }

    fun jumpToToken(tokenIndex: Int?) {
        if (tokenIndex == null) return
        val parsed = _uiState.value.parsed
        if (parsed.tokens.isEmpty()) return
        val safeTok = tokenIndex.coerceIn(0, parsed.tokens.lastIndex)
        val secIdx = parsed.tokens.getOrNull(safeTok)?.sectionIndex?.takeIf { it >= 0 } ?: 0
        aligner?.resetTo(safeTok)
        _uiState.value = _uiState.value.copy(
            activeTokenIndex = safeTok,
            activeSectionIndex = secIdx,
            positionLost = false
        )
    }

    fun setLoopSection(sectionIndex: Int?) {
        val parsed = _uiState.value.parsed
        val startTok = sectionIndex?.let { parsed.sections.getOrNull(it)?.startTokenIndex } ?: 0
        aligner?.resetTo(startTok)
        if (sectionIndex != null && preferences.value.circularLoopEnabled) {
            viewModelScope.launch { preferencesRepository.updateCircularLoopEnabled(false) }
        }
        _uiState.value = _uiState.value.copy(
            loopSectionIndex = sectionIndex,
            activeSectionIndex = sectionIndex ?: 0,
            activeTokenIndex = startTok,
            positionLost = false
        )
    }

    fun jumpToSection(delta: Int): Int? {
        val sections = _uiState.value.parsed.sections
        if (sections.isEmpty()) return null
        val nextIdx = (_uiState.value.activeSectionIndex + delta).coerceIn(0, sections.lastIndex)
        val section = sections[nextIdx]
        aligner?.resetTo(section.startTokenIndex)
        _uiState.value = _uiState.value.copy(
            activeSectionIndex = nextIdx,
            activeTokenIndex = section.startTokenIndex,
            positionLost = false
        )
        if (_uiState.value.transportState == TransportState.PLAYING) {
            sessionEvents.add(
                SessionEventEntity(
                    sessionId = 0L,
                    type = SessionEventType.SECTION_MARK.key,
                    timestampMs = _uiState.value.elapsedMs,
                    tokenIndex = section.startTokenIndex,
                    excerpt = section.title,
                    confidence = 1f
                )
            )
        }
        return section.blockIndex
    }

    fun dropManualBookmark(labelPrefix: String) {
        val s = _uiState.value
        val nextNum = s.bookmarkCount + 1
        val currentWord = s.parsed.tokens.getOrNull(s.activeTokenIndex)?.displayWord.orEmpty()
        val excerpt = if (currentWord.isNotBlank()) "$labelPrefix #$nextNum · $currentWord" else "$labelPrefix #$nextNum"
        sessionEvents.add(
            SessionEventEntity(
                sessionId = 0L,
                type = SessionEventType.SECTION_MARK.key,
                timestampMs = s.elapsedMs,
                tokenIndex = s.activeTokenIndex,
                excerpt = excerpt,
                confidence = 1f
            )
        )
        _uiState.value = s.copy(bookmarkCount = nextNum)
    }

    fun onPlayPausePressed() {
        when (_uiState.value.transportState) {
            TransportState.READY, TransportState.FINISHED -> startWithCountdown()
            TransportState.COUNTDOWN -> {
                countdownJob?.cancel()
                _uiState.value = _uiState.value.copy(
                    transportState = TransportState.READY,
                    countdownRemaining = 0
                )
            }
            TransportState.PLAYING -> pausePlayback()
            TransportState.PAUSED -> resumePlayback()
        }
    }

    fun skipCountdownAndStartNow() {
        if (_uiState.value.transportState != TransportState.COUNTDOWN) return
        countdownJob?.cancel()
        beginActiveSession()
    }

    private fun startWithCountdown() {
        val cd = preferences.value.effectiveCountdownSeconds
        sessionEvents.clear()
        transcriptBuilder.clear()
        sessionStartEpochMs = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(
            elapsedMs = 0L,
            effectiveSpeedPxPerSec = _uiState.value.speedPxPerSec,
            positionLost = false,
            hardwareBannerMessage = null,
            bookmarkCount = 0
        )
        if (cd <= 0) {
            beginActiveSession()
            return
        }
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                transportState = TransportState.COUNTDOWN,
                countdownRemaining = cd
            )
            for (sec in cd downTo 1) {
                _uiState.value = _uiState.value.copy(countdownRemaining = sec)
                delay(1_000L)
            }
            beginActiveSession()
        }
    }

    private fun beginActiveSession() {
        _uiState.value = _uiState.value.copy(
            transportState = TransportState.PLAYING,
            countdownRemaining = 0,
            controlsVisible = preferences.value.trainingLevel != TrainingLevel.BROADCAST
        )
        startElapsedTimer()

        val prefs = preferences.value
        val s = _uiState.value
        if (s.scrollMode == ScrollMode.VOICE) {
            startVoiceTrackingInternal()
        } else if (s.audioRecordingEnabled && s.cameraMode != CameraMode.VIDEO_RECORD) {
            val wavFile = File(repository.getSessionsMediaDir(), "audio_${scriptId}_${System.currentTimeMillis()}.wav")
            audioEngine.start(
                scope = viewModelScope,
                targetWavFile = wavFile,
                keepFile = !prefs.dontStoreRecordings,
                longPauseThresholdMs = prefs.longPauseThresholdMs,
                noiseFloorDb = prefs.baselineNoiseFloorDb
            )
        }
    }

    private fun pausePlayback() {
        timerJob?.cancel()
        voiceTracker.stop()
        _uiState.value = _uiState.value.copy(
            transportState = TransportState.PAUSED,
            controlsVisible = true
        )
    }

    private fun resumePlayback() {
        _uiState.value = _uiState.value.copy(
            transportState = TransportState.PLAYING,
            positionLost = false
        )
        startElapsedTimer()
        if (_uiState.value.scrollMode == ScrollMode.VOICE) {
            startVoiceTrackingInternal()
        }
    }

    fun onManualScrollOverride(estimatedTokenIndex: Int) {
        val state = _uiState.value
        aligner?.resetTo(estimatedTokenIndex)
        if (state.transportState == TransportState.PLAYING && state.scrollMode != ScrollMode.MANUAL) {
            sessionEvents.add(
                SessionEventEntity(
                    sessionId = 0L,
                    type = SessionEventType.MANUAL_OVERRIDE.key,
                    timestampMs = state.elapsedMs,
                    tokenIndex = estimatedTokenIndex,
                    excerpt = state.parsed.tokens.getOrNull(estimatedTokenIndex)?.displayWord.orEmpty(),
                    confidence = 1f
                )
            )
        }
        _uiState.value = state.copy(
            activeTokenIndex = estimatedTokenIndex,
            positionLost = false,
            manualOverrideNotice = true
        )
    }

    fun returnToCurrentLineFromLost() {
        _uiState.value = _uiState.value.copy(positionLost = false)
        if (_uiState.value.scrollMode == ScrollMode.VOICE && _uiState.value.transportState == TransportState.PLAYING) {
            startVoiceTrackingInternal()
        }
    }

    fun updateActiveTokenProgress(tokenIndex: Int) {
        val parsed = _uiState.value.parsed
        val safeTok = tokenIndex.coerceIn(0, (parsed.tokens.size - 1).coerceAtLeast(0))
        val secIdx = parsed.tokens.getOrNull(safeTok)?.sectionIndex?.takeIf { it >= 0 } ?: 0
        _uiState.value = _uiState.value.copy(
            activeTokenIndex = safeTok,
            activeSectionIndex = secIdx
        )
    }

    private fun startElapsedTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val cur = _uiState.value
                val nextElapsed = cur.elapsedMs + 100L
                val nextEffective = computeFinalEffectiveSpeed(
                    baseSpeed = cur.speedPxPerSec,
                    elapsedMs = nextElapsed,
                    scrollMode = cur.scrollMode,
                    prefs = preferences.value,
                    eyeGaze = cur.eyeGaze
                )
                _uiState.value = cur.copy(
                    elapsedMs = nextElapsed,
                    effectiveSpeedPxPerSec = nextEffective
                )
            }
        }
    }

    private fun startVoiceTrackingInternal() {
        val locale = StudioFormatters.resolveSpeechLocale(
            languageCode = _uiState.value.script?.language,
            fallbackLocale = preferences.value.speechLocaleTag
        )
        voiceTracker.start(locale) { hypothesis, isFinal ->
            if (isFinal && hypothesis.isNotBlank()) {
                if (transcriptBuilder.isNotEmpty()) transcriptBuilder.append(" ")
                transcriptBuilder.append(hypothesis)
            }
            val currentAligner = aligner ?: return@start
            when (val update = currentAligner.alignHypothesis(hypothesis)) {
                is AlignmentUpdate.Matched -> {
                    val parsed = _uiState.value.parsed
                    val secIdx = parsed.tokens.getOrNull(update.tokenIndex)?.sectionIndex?.takeIf { it >= 0 } ?: 0
                    _uiState.value = _uiState.value.copy(
                        activeTokenIndex = update.tokenIndex,
                        activeSectionIndex = secIdx,
                        positionLost = false
                    )
                }
                is AlignmentUpdate.Uncertain -> {
                    if (update.consecutiveMisses >= 3 && !_uiState.value.positionLost) {
                        sessionEvents.add(
                            SessionEventEntity(
                                sessionId = 0L,
                                type = SessionEventType.POSITION_LOST.key,
                                timestampMs = _uiState.value.elapsedMs,
                                tokenIndex = update.lastKnownTokenIndex,
                                excerpt = hypothesis.take(40),
                                confidence = 0.5f
                            )
                        )
                        _uiState.value = _uiState.value.copy(positionLost = true)
                    }
                }
            }
        }
    }

    fun finishSessionAndSave(onSaved: (Long) -> Unit) {
        if (_uiState.value.isSavingSession) return
        countdownJob?.cancel()
        timerJob?.cancel()
        voiceTracker.stop()

        _uiState.value = _uiState.value.copy(
            transportState = TransportState.FINISHED,
            isSavingSession = true
        )

        viewModelScope.launch {
            val audioSummary = audioEngine.stopAndSummarize()
            val s = _uiState.value
            val prefs = preferences.value
            val script = s.script

            val durationMs = maxOf(s.elapsedMs, audioSummary.durationMs, 1_000L)
            val transcript = transcriptBuilder.toString().trim()
            val transcriptWords = if (transcript.isNotBlank()) {
                transcript.split(Regex("""\s+""")).count { it.isNotBlank() }
            } else 0

            val estimatedWords = when {
                transcriptWords > 0 -> transcriptWords
                s.activeTokenIndex > 0 -> s.activeTokenIndex + 1
                else -> s.parsed.speakableWordCount
            }

            val minutesOverall = durationMs / 60_000f
            val wpmOverall = if (minutesOverall > 0f) estimatedWords / minutesOverall else 0f
            val activeMs = if (audioSummary.activeSpeechMs > 1_000L) audioSummary.activeSpeechMs else durationMs
            val wpmActive = if (activeMs > 0L) estimatedWords / (activeMs / 60_000f) else wpmOverall

            val allEvents = mutableListOf<SessionEventEntity>()
            allEvents.addAll(sessionEvents)
            allEvents.addAll(audioSummary.pauseEvents)
            if (transcript.isNotBlank()) {
                allEvents.addAll(
                    SpeechAlignerEngine.detectTranscriptAnomalies(
                        scriptTokens = s.parsed.tokens,
                        transcriptText = transcript,
                        sessionDurationMs = durationMs
                    )
                )
            }
            allEvents.sortBy { it.timestampMs }

            val videoFile = activeVideoFile?.takeIf {
                s.cameraMode == CameraMode.VIDEO_RECORD && !prefs.dontStoreRecordings && it.exists() && it.length() > 0L
            }
            val (mediaType, mediaPath) = when {
                videoFile != null -> MediaCaptureType.VIDEO.key to videoFile.absolutePath
                audioSummary.wavFilePath != null -> MediaCaptureType.AUDIO.key to audioSummary.wavFilePath
                else -> MediaCaptureType.NONE.key to null
            }

            val waveformCsv = audioSummary.waveformSamples.joinToString(",") { "%.3f".format(it) }
            val session = PracticeSessionEntity(
                scriptId = scriptId,
                scriptTitleSnapshot = script?.title ?: "Untitled Script",
                startedAt = if (sessionStartEpochMs > 0L) sessionStartEpochMs else System.currentTimeMillis(),
                durationMs = durationMs,
                activeSpeechMs = activeMs,
                scrollMode = s.scrollMode.key,
                presetLevel = prefs.trainingLevel.level,
                mediaType = mediaType,
                mediaFilePath = mediaPath,
                spokenWordCount = estimatedWords,
                targetWordCount = s.parsed.speakableWordCount,
                wpmOverall = wpmOverall,
                wpmActiveSpeech = wpmActive,
                longPauseCount = audioSummary.longPauseCount,
                longPauseRatio = audioSummary.longPauseRatio,
                pauseThresholdMs = prefs.longPauseThresholdMs,
                avgDb = audioSummary.avgDb,
                dynamicRangeDb = audioSummary.dynamicRangeDb,
                pitchVariabilitySt = audioSummary.pitchVariabilitySt,
                medianPitchHz = audioSummary.medianPitchHz,
                signalQualityNote = audioSummary.signalQualityNote,
                waveformCsv = waveformCsv,
                transcriptText = transcript
            )
            val savedId = repository.saveSessionWithEvents(session, allEvents)
            _uiState.value = _uiState.value.copy(isSavingSession = false)
            onSaved(savedId)
        }
    }

    // Quick display setting mutations directly from Prompter BottomSheet
    fun applyProfile(profile: DisplayProfilePreset) {
        viewModelScope.launch { preferencesRepository.applyDisplayProfile(profile) }
    }

    fun updateTrainingLevel(level: TrainingLevel) {
        viewModelScope.launch { preferencesRepository.updateTrainingSettings(trainingLevel = level) }
    }

    fun updatePrompterTheme(theme: PrompterThemeMode) {
        viewModelScope.launch { preferencesRepository.updatePrompterTheme(theme) }
    }

    fun updateTypography(
        fontChoice: PrompterFontChoice? = null,
        fontSizeSp: Float? = null,
        lineSpacing: Float? = null,
        columnWidth: Float? = null,
        guideHeight: Float? = null,
        guideThicknessDp: Float? = null,
        guideAlpha: Float? = null,
        guideColorKey: String? = null,
        guideBandStyle: Boolean? = null,
        dimOutsideGuide: Boolean? = null,
        mirrorH: Boolean? = null,
        mirrorV: Boolean? = null,
        countdownEnabled: Boolean? = null,
        countdownSec: Int? = null,
        autoAdaptDisplay: Boolean? = null,
        cameraDim: Float? = null
    ) {
        viewModelScope.launch {
            preferencesRepository.updateTypography(
                fontChoice = fontChoice,
                fontSizeSp = fontSizeSp,
                lineSpacing = lineSpacing,
                columnWidth = columnWidth,
                guideHeight = guideHeight,
                guideThicknessDp = guideThicknessDp,
                guideAlpha = guideAlpha,
                guideColorKey = guideColorKey,
                guideBandStyle = guideBandStyle,
                dimOutsideGuide = dimOutsideGuide,
                mirrorH = mirrorH,
                mirrorV = mirrorV,
                countdownEnabled = countdownEnabled,
                countdownSec = countdownSec,
                autoAdaptDisplay = autoAdaptDisplay,
                cameraDim = cameraDim
            )
        }
    }

    fun updateRampSettings(
        enabled: Boolean? = null,
        mode: String? = null,
        stepPxPerSec: Float? = null,
        intervalSec: Int? = null,
        maxSpeedPxPerSec: Float? = null
    ) {
        viewModelScope.launch {
            preferencesRepository.updateRampSettings(
                enabled = enabled,
                mode = mode,
                stepPxPerSec = stepPxPerSec,
                intervalSec = intervalSec,
                maxSpeedPxPerSec = maxSpeedPxPerSec
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        timerJob?.cancel()
        voiceTracker.stop()
        audioEngine.stopImmediately()
    }

    companion object {
        /**
         * Pure progressive/ramp-up speed calculation:
         * - Manual mode: increases baseSpeed by +rampStepPx every rampIntervalSec seconds up to ceiling.
         * - Auto mode: smoothly accelerates from baseSpeed to ceiling over 60 seconds of active reading.
         */
        fun computeEffectiveRampSpeed(
            baseSpeed: Float,
            elapsedMs: Long,
            rampEnabled: Boolean,
            rampMode: String,
            rampStepPx: Float,
            rampIntervalSec: Int,
            rampMaxSpeedPx: Float
        ): Float {
            if (!rampEnabled || elapsedMs <= 0L) return baseSpeed.coerceIn(18f, 260f)
            val ceiling = maxOf(baseSpeed, rampMaxSpeedPx).coerceIn(18f, 260f)
            if (ceiling <= baseSpeed + 0.1f) return baseSpeed.coerceIn(18f, 260f)
            val elapsedSec = elapsedMs / 1000f
            return if (rampMode == "manual") {
                val safeInterval = rampIntervalSec.coerceAtLeast(1)
                val steps = (elapsedSec / safeInterval).toInt()
                (baseSpeed + steps * rampStepPx).coerceIn(baseSpeed, ceiling)
            } else {
                // Smooth auto-ramp reaching maxSpeed gradually over 60s of continuous speech
                val progress = (elapsedSec / 60f).coerceIn(0f, 1f)
                (baseSpeed + (ceiling - baseSpeed) * progress).coerceIn(baseSpeed, ceiling)
            }
        }

        /**
         * Combines base/ramp speed with live experimental eye-gaze multiplier when Auto mode + Eye Tracking are active.
         */
        fun computeFinalEffectiveSpeed(
            baseSpeed: Float,
            elapsedMs: Long,
            scrollMode: ScrollMode,
            prefs: UserPreferences,
            eyeGaze: EyeGazeTelemetry
        ): Float {
            val rampSpeed = computeEffectiveRampSpeed(
                baseSpeed = baseSpeed,
                elapsedMs = elapsedMs,
                rampEnabled = prefs.rampSpeedEnabled,
                rampMode = prefs.rampMode,
                rampStepPx = prefs.rampStepPxPerSec,
                rampIntervalSec = prefs.rampIntervalSec,
                rampMaxSpeedPx = prefs.rampMaxSpeedPxPerSec
            )
            if (!prefs.eyeTrackingEnabled || scrollMode != ScrollMode.AUTO || !eyeGaze.active) {
                return rampSpeed
            }
            return (rampSpeed * eyeGaze.speedMultiplier).coerceIn(0f, 340f)
        }
    }

    class Factory(
        private val appContext: Context,
        private val scriptId: Long,
        private val initialSectionIndex: Int?,
        private val repository: StudioRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PrompterViewModel(
                appContext = appContext,
                scriptId = scriptId,
                initialSectionIndex = initialSectionIndex,
                repository = repository,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
