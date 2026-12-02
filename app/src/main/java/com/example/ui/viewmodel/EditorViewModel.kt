package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ScriptEntity
import com.example.data.local.ScriptVersionEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StudioRepository
import com.example.domain.CleanupOptions
import com.example.domain.CleanupSummary
import com.example.domain.DocumentImportEngine
import com.example.domain.LocalGeminiNanoEngine
import com.example.domain.ParsedScript
import com.example.domain.ScriptParserEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EditorUiState(
    val scriptId: Long = 0L,
    val title: String = "",
    val content: String = "",
    val rawOriginal: String = "",
    val language: String = "ru",
    val sourceType: String = "MANUAL",
    val parsed: ParsedScript = ScriptParserEngine.parse(""),
    val hasUnsavedChanges: Boolean = false,
    val lastSavedAt: Long = 0L,
    val isLoading: Boolean = true,
    val versions: List<ScriptVersionEntity> = emptyList(),
    val cleanupOptions: CleanupOptions = CleanupOptions(),
    val cleanupPreview: CleanupSummary? = null,
    val isPolishingNano: Boolean = false,
    val nanoMessage: String? = null
)

class EditorViewModel(
    private val scriptId: Long,
    private val repository: StudioRepository,
    preferencesRepository: UserPreferencesRepository,
    val geminiNanoEngine: LocalGeminiNanoEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState(scriptId = scriptId))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private var initializedFromDb = false
    private var autosaveJob: Job? = null

    init {
        viewModelScope.launch {
            repository.observeScript(scriptId).collect { entity ->
                if (entity != null && !initializedFromDb) {
                    initializedFromDb = true
                    _uiState.value = _uiState.value.copy(
                        scriptId = entity.id,
                        title = entity.title,
                        content = entity.cleanedContent,
                        rawOriginal = entity.rawContent,
                        language = entity.language,
                        sourceType = entity.sourceType,
                        parsed = ScriptParserEngine.parse(entity.cleanedContent),
                        hasUnsavedChanges = false,
                        lastSavedAt = entity.updatedAt,
                        isLoading = false
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeVersions(scriptId).collect { versions ->
                _uiState.value = _uiState.value.copy(versions = versions)
            }
        }
    }

    fun onTitleChange(newTitle: String) {
        _uiState.value = _uiState.value.copy(title = newTitle, hasUnsavedChanges = true)
        scheduleAutosave()
    }

    fun onContentChange(newContent: String) {
        _uiState.value = _uiState.value.copy(
            content = newContent,
            parsed = ScriptParserEngine.parse(newContent),
            hasUnsavedChanges = true
        )
        scheduleAutosave()
    }

    fun onLanguageChange(lang: String) {
        _uiState.value = _uiState.value.copy(language = lang, hasUnsavedChanges = true)
        scheduleAutosave()
    }

    fun insertSectionMarker(defaultName: String) {
        val cur = _uiState.value.content
        val prefix = if (cur.isNotEmpty() && !cur.endsWith("\n")) "\n\n" else ""
        val marker = if (_uiState.value.language == "ru") {
            "$prefix[Секция: $defaultName]\n"
        } else {
            "$prefix[Section: $defaultName]\n"
        }
        onContentChange(cur + marker)
    }

    fun insertStageCue(defaultCue: String) {
        val cur = _uiState.value.content
        val prefix = if (cur.isNotEmpty() && !cur.endsWith("\n")) "\n" else ""
        onContentChange("$cur$prefix($defaultCue)\n")
    }

    fun saveNow(versionNote: String? = null) {
        autosaveJob?.cancel()
        val s = _uiState.value
        if (s.isLoading) return
        viewModelScope.launch {
            repository.updateScript(
                scriptId = s.scriptId,
                title = s.title,
                cleanedContent = s.content,
                language = s.language,
                saveVersionNote = versionNote
            )
            _uiState.value = _uiState.value.copy(
                hasUnsavedChanges = false,
                lastSavedAt = System.currentTimeMillis()
            )
        }
    }

    fun openCleanupPreview() {
        val opts = _uiState.value.cleanupOptions
        val summary = DocumentImportEngine.applyCleanupRules(_uiState.value.content, opts)
        _uiState.value = _uiState.value.copy(cleanupPreview = summary)
    }

    fun updateCleanupOptions(newOptions: CleanupOptions) {
        val summary = DocumentImportEngine.applyCleanupRules(_uiState.value.content, newOptions)
        _uiState.value = _uiState.value.copy(
            cleanupOptions = newOptions,
            cleanupPreview = summary
        )
    }

    fun applyCleanup() {
        val cleaned = _uiState.value.cleanupPreview?.cleanedText ?: return
        _uiState.value = _uiState.value.copy(
            content = cleaned,
            parsed = ScriptParserEngine.parse(cleaned),
            cleanupPreview = null,
            hasUnsavedChanges = true
        )
        saveNow(versionNote = "Text cleanup applied")
    }

    fun dismissCleanup() {
        _uiState.value = _uiState.value.copy(cleanupPreview = null)
    }

    fun restoreVersion(version: ScriptVersionEntity) {
        _uiState.value = _uiState.value.copy(
            content = version.contentSnapshot,
            parsed = ScriptParserEngine.parse(version.contentSnapshot),
            hasUnsavedChanges = true
        )
        saveNow(versionNote = "Restored version")
    }

    fun restoreRawOriginal() {
        val raw = _uiState.value.rawOriginal
        if (raw.isBlank()) return
        _uiState.value = _uiState.value.copy(
            content = raw,
            parsed = ScriptParserEngine.parse(raw),
            hasUnsavedChanges = true
        )
        saveNow(versionNote = "Restored raw original")
    }

    fun polishContentWithGeminiNano() {
        val cur = _uiState.value
        if (cur.isPolishingNano || cur.content.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPolishingNano = true, nanoMessage = null)
            val res = geminiNanoEngine.polishDictatedScript(cur.content, cur.language)
            res.onSuccess { cleaned ->
                _uiState.value = _uiState.value.copy(
                    content = cleaned,
                    parsed = ScriptParserEngine.parse(cleaned),
                    hasUnsavedChanges = true,
                    isPolishingNano = false,
                    nanoMessage = null
                )
                saveNow(versionNote = "Gemini Nano cleanup")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isPolishingNano = false,
                    nanoMessage = err.localizedMessage ?: "Gemini Nano unavailable"
                )
            }
        }
    }

    fun clearNanoMessage() {
        _uiState.value = _uiState.value.copy(nanoMessage = null)
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(900L)
            val s = _uiState.value
            repository.updateScript(
                scriptId = s.scriptId,
                title = s.title,
                cleanedContent = s.content,
                language = s.language,
                saveVersionNote = null
            )
            _uiState.value = _uiState.value.copy(
                hasUnsavedChanges = false,
                lastSavedAt = System.currentTimeMillis()
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        autosaveJob?.cancel()
    }

    class Factory(
        private val scriptId: Long,
        private val repository: StudioRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val geminiNanoEngine: LocalGeminiNanoEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorViewModel(scriptId, repository, preferencesRepository, geminiNanoEngine) as T
        }
    }
}
