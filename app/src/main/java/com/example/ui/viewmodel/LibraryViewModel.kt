package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ScriptEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StudioRepository
import com.example.domain.DocumentImportEngine
import com.example.domain.ImportResult
import com.example.domain.LocalGeminiNanoEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val scripts: List<ScriptEntity> = emptyList(),
    val searchQuery: String = "",
    val languageFilter: String = "all", // all, ru, en
    val importPreview: ImportResult? = null,
    val isImporting: Boolean = false,
    val preferences: UserPreferences = UserPreferences()
)

class LibraryViewModel(
    private val repository: StudioRepository,
    private val preferencesRepository: UserPreferencesRepository,
    val geminiNanoEngine: LocalGeminiNanoEngine
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val languageFilter = MutableStateFlow("all")
    private val importPreview = MutableStateFlow<ImportResult?>(null)
    private val isImporting = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            runCatching { repository.ensureStarterScriptsSeeded() }
        }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.scriptsFlow.catch { emit(emptyList()) },
        searchQuery,
        languageFilter,
        importPreview,
        isImporting,
        preferencesRepository.preferencesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allScripts = values[0] as List<ScriptEntity>
        val query = values[1] as String
        val langFilter = values[2] as String
        val preview = values[3] as ImportResult?
        val importing = values[4] as Boolean
        val prefs = values[5] as UserPreferences

        val filtered = allScripts.filter { s ->
            val matchesLang = langFilter == "all" || s.language.equals(langFilter, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                s.title.contains(query, ignoreCase = true) ||
                s.cleanedContent.contains(query, ignoreCase = true)
            matchesLang && matchesQuery
        }
        LibraryUiState(
            scripts = filtered,
            searchQuery = query,
            languageFilter = langFilter,
            importPreview = preview,
            isImporting = importing,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun onSearchChange(q: String) {
        searchQuery.value = q
    }

    fun onLanguageFilterChange(lang: String) {
        languageFilter.value = lang
    }

    fun createNewScript(title: String, language: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val starter = if (language == "ru") {
                "[Секция: Вступление]\n\n"
            } else {
                "[Section: Intro]\n\n"
            }
            val id = repository.createScript(
                title = title,
                rawContent = starter,
                cleanedContent = starter,
                language = language,
                sourceType = "MANUAL"
            )
            onCreated(id)
        }
    }

    fun createScriptFromPastedText(
        rawText: String,
        language: String,
        fallbackTitle: String,
        sourceType: String = "PASTE",
        onCreated: (Long) -> Unit
    ) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return
        val firstLine = cleaned.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("[") && !it.startsWith("(") }
            ?.take(42)
            ?.trimEnd('.', ',', ';', ':')
            ?.ifBlank { fallbackTitle }
            ?: fallbackTitle
        viewModelScope.launch {
            val id = repository.createScript(
                title = firstLine,
                rawContent = cleaned,
                cleanedContent = cleaned,
                language = language,
                sourceType = sourceType
            )
            onCreated(id)
        }
    }

    fun duplicateScript(scriptId: Long) {
        viewModelScope.launch {
            repository.duplicateScript(scriptId)
        }
    }

    fun renameScript(scriptId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameScript(scriptId, newTitle)
        }
    }

    fun deleteScript(scriptId: Long) {
        viewModelScope.launch {
            repository.deleteScript(scriptId)
        }
    }

    fun startImport(context: Context, uri: Uri, isRu: Boolean, languageCode: String = if (isRu) "ru" else "en") {
        viewModelScope.launch {
            isImporting.value = true
            val useNano = uiState.value.preferences.geminiNanoEnabled
            val result = DocumentImportEngine.importFromUri(
                context = context,
                uri = uri,
                isRu = isRu,
                languageCode = languageCode,
                useGeminiNanoOcr = useNano,
                geminiEngine = if (useNano) geminiNanoEngine else null
            )
            importPreview.value = result
            isImporting.value = false
        }
    }

    fun updateImportPreviewText(newTitle: String, newText: String) {
        importPreview.value = importPreview.value?.copy(
            suggestedTitle = newTitle,
            rawText = newText
        )
    }

    fun dismissImportPreview() {
        importPreview.value = null
    }

    fun confirmImport(title: String, text: String, language: String, onImported: (Long) -> Unit) {
        val current = importPreview.value ?: return
        viewModelScope.launch {
            val id = repository.createScript(
                title = title.ifBlank { current.suggestedTitle },
                rawContent = text,
                cleanedContent = text,
                language = language,
                sourceType = current.sourceType
            )
            importPreview.value = null
            onImported(id)
        }
    }

    class Factory(
        private val repository: StudioRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val geminiNanoEngine: LocalGeminiNanoEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository, preferencesRepository, geminiNanoEngine) as T
        }
    }
}
