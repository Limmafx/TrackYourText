package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.core.util.StudioFormatters
import com.example.data.local.ScriptEntity
import com.example.domain.ImportResult
import com.example.domain.LocalGeminiNanoEngine
import com.example.domain.ScriptParserEngine
import com.example.ui.components.StudioAiInfoBanner
import com.example.ui.viewmodel.LibraryViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenEditor: (Long) -> Unit,
    onOpenPrompter: (Long) -> Unit,
    onOpenCalibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    val adaptive = LocalAdaptiveLayout.current
    val context = LocalContext.current
    val isRu = s.language == AppLanguage.RU

    var showNewDialog by remember { mutableStateOf(false) }
    var showDictationSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ScriptEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ScriptEntity?>(null) }
    var quickPasteText by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.startImport(context, uri, isRu, s.language.code)
        }
    }

    // Zero-permission Android Photo Picker for instant OCR from scans, photos, and screenshots
    val scanPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.startImport(context, uri, isRu, s.language.code)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = s.appTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = s.libraryTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf(
                                    "text/plain",
                                    "text/markdown",
                                    "text/html",
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "*/*"
                                )
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("import_script_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = s.importFile,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(s.importFile, maxLines = 1, softWrap = false)
                        if (state.preferences.geminiNanoEnabled) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = s.aiActiveBadge,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = s.newScript) },
                text = { Text(s.newScript, maxLines = 1) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_script_fab")
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            val scriptColumns = adaptive.gridColumns.coerceAtMost(2)
            LazyVerticalGrid(
                columns = GridCells.Fixed(scriptColumns),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = 8.dp,
                    bottom = 96.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = adaptive.contentMaxWidth)
                    .fillMaxSize()
            ) {
                if (state.isImporting) {
                    item(key = "import_progress", span = { GridItemSpan(maxLineSpan) }) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                // PROMINENT QUICK-START BOX: Paste, Dictate Audio->Text, Scan/Photo OCR, & Launch Prompter
                item(key = "quick_paste_card", span = { GridItemSpan(maxLineSpan) }) {
                    QuickPasteCard(
                        text = quickPasteText,
                        aiEnabled = state.preferences.geminiNanoEnabled,
                        onTextChange = { quickPasteText = it },
                        onPasteClipboard = {
                            StudioFormatters.readClipboardText(context)?.let { quickPasteText = it }
                        },
                        onLaunchPrompter = {
                            val toUse = quickPasteText.trim()
                            if (toUse.isNotEmpty()) {
                                viewModel.createScriptFromPastedText(
                                    rawText = toUse,
                                    language = s.language.code,
                                    fallbackTitle = s.newScript
                                ) { createdId ->
                                    quickPasteText = ""
                                    onOpenPrompter(createdId)
                                }
                            }
                        },
                        onOpenDictation = { showDictationSheet = true },
                        onOpenScanPhoto = {
                            scanPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                // Search bar
                item(key = "search_bar", span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchChange,
                        placeholder = { Text(s.searchScriptsHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = s.close)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input")
                    )
                }

                // Scrollable 4-language filter strip (All, RU, EN, PL, FR) + calibrated status
                item(key = "lang_filters", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val filters = listOf(
                            "all" to s.filterAll,
                            "ru" to "RU",
                            "en" to "EN",
                            "pl" to "PL",
                            "fr" to "FR"
                        )
                        items(filters) { (code, label) ->
                            FilterChip(
                                selected = state.languageFilter == code,
                                onClick = { viewModel.onLanguageFilterChange(code) },
                                label = { Text(label, maxLines = 1, softWrap = false) }
                            )
                        }
                        if (state.preferences.isCalibrated) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${state.preferences.baselineWpm.toInt()} WPM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!state.preferences.isCalibrated) {
                    item(key = "calibration_banner", span = { GridItemSpan(maxLineSpan) }) {
                        CalibrationPromptCard(
                            title = s.calibrationBannerTitle,
                            subtitle = s.calibrationBannerSubtitle,
                            actionLabel = s.startCalibration,
                            onClick = onOpenCalibration
                        )
                    }
                }

                if (state.scripts.isEmpty()) {
                    item(key = "empty_state", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibraryCard(
                            title = s.emptyLibraryTitle,
                            hint = s.emptyLibraryHint,
                            newLabel = s.newScript,
                            onNewClick = { showNewDialog = true }
                        )
                    }
                } else {
                    gridItems(state.scripts, key = { it.id }) { script ->
                        ScriptStudioCard(
                            script = script,
                            baselineWpm = state.preferences.baselineWpm.takeIf { state.preferences.isCalibrated },
                            isRu = isRu,
                            onOpenPrompter = { onOpenPrompter(script.id) },
                            onOpenEditor = { onOpenEditor(script.id) },
                            onDuplicate = { viewModel.duplicateScript(script.id) },
                            onRename = { renameTarget = script },
                            onDelete = { deleteTarget = script }
                        )
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewScriptDialog(
            defaultLang = s.language.code,
            onDismiss = { showNewDialog = false },
            onCreate = { title, lang ->
                showNewDialog = false
                viewModel.createNewScript(title, lang, onOpenEditor)
            }
        )
    }

    renameTarget?.let { target ->
        RenameScriptDialog(
            currentTitle = target.title,
            onDismiss = { renameTarget = null },
            onConfirm = { newTitle ->
                viewModel.renameScript(target.id, newTitle)
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(s.deleteScriptTitle) },
            text = { Text("${target.title}\n\n${s.deleteScriptConfirm}") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteScript(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(s.cancel)
                }
            }
        )
    }

    state.importPreview?.let { preview ->
        ImportPreviewDialog(
            result = preview,
            defaultLang = s.language.code,
            geminiNanoEnabled = state.preferences.geminiNanoEnabled,
            geminiNanoEngine = viewModel.geminiNanoEngine,
            onDismiss = viewModel::dismissImportPreview,
            onSave = { title, text, lang ->
                viewModel.confirmImport(title, text, lang, onOpenEditor)
            }
        )
    }

    if (showDictationSheet) {
        DictationBottomSheet(
            defaultLanguageCode = s.language.code,
            geminiNanoEnabled = state.preferences.geminiNanoEnabled,
            geminiNanoEngine = viewModel.geminiNanoEngine,
            primaryActionLabel = s.quickPasteLaunch,
            secondaryActionLabel = s.quickPasteSave,
            onDismiss = { showDictationSheet = false },
            onPrimaryAction = { dictatedText, langCode ->
                showDictationSheet = false
                viewModel.createScriptFromPastedText(
                    rawText = dictatedText,
                    language = langCode,
                    fallbackTitle = s.dictateBtn,
                    sourceType = "DICTATION"
                ) { createdId ->
                    onOpenPrompter(createdId)
                }
            },
            onSecondaryAction = { dictatedText, langCode ->
                showDictationSheet = false
                viewModel.createScriptFromPastedText(
                    rawText = dictatedText,
                    language = langCode,
                    fallbackTitle = s.dictateBtn,
                    sourceType = "DICTATION"
                ) { createdId ->
                    onOpenEditor(createdId)
                }
            }
        )
    }
}

@Composable
private fun QuickPasteCard(
    text: String,
    aiEnabled: Boolean,
    onTextChange: (String) -> Unit,
    onPasteClipboard: () -> Unit,
    onLaunchPrompter: () -> Unit,
    onOpenDictation: () -> Unit,
    onOpenScanPhoto: () -> Unit
) {
    val s = LocalStrings.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = s.quickPasteTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (aiEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = s.aiActiveBadge,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = s.aiActiveBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (text.isNotEmpty()) {
                    IconButton(onClick = { onTextChange("") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = s.close, modifier = Modifier.size(18.dp))
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text(s.quickPasteHint, style = MaterialTheme.typography.bodySmall) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_paste_input")
            )

            // Row 1: Paste from Clipboard + Launch Prompter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPasteClipboard,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_paste_clipboard_button")
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.pasteFromClipboard, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onLaunchPrompter,
                    enabled = text.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_paste_launch_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.quickPasteLaunch, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Row 2: Voice Dictation (Audio -> Text -> Prompter) + Scan / Photo OCR (with AI icons when enabled)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenDictation,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_dictate_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(s.dictateBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (aiEnabled) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = s.aiActiveBadge,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onOpenScanPhoto,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_scan_photo_button")
                ) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(s.importScanPhotoBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (aiEnabled) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = s.aiActiveBadge,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Contextual AI capability guide shown ONLY when Local AI is enabled in Settings
            if (aiEnabled) {
                StudioAiInfoBanner(
                    descriptions = listOf(s.aiDictationDesc, s.aiScanOcrDesc),
                    testTag = "library_ai_capabilities_banner"
                )
            }
        }
    }
}

@Composable
private fun CalibrationPromptCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_calibration_banner_button")
            ) {
                Text(actionLabel, maxLines = 1)
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    title: String,
    hint: String,
    newLabel: String,
    onNewClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onNewClick) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(newLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScriptStudioCard(
    script: ScriptEntity,
    baselineWpm: Float?,
    isRu: Boolean,
    onOpenPrompter: () -> Unit,
    onOpenEditor: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val estTime = remember(script.wordCount, baselineWpm, isRu) {
        ScriptParserEngine.formatReadingTimeEstimate(script.wordCount, baselineWpm, isRu)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenEditor)
            .testTag("script_card_${script.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = script.language.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = script.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(s.editScript) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenEditor()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(s.duplicate) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(s.rename) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(s.delete, color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Text(
                text = script.cleanedContent.replace("\n", " ").trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Metadata sits cleanly on its own wrapping row (never collides with buttons)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${script.wordCount} ${s.wordsUnit}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (script.sectionCount > 0) {
                    Text(
                        text = "${script.sectionCount} ${s.sectionsUnit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = estTime,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Equal-width 2-button action row: guaranteed ZERO overlap on every screen width
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenEditor,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.editScript, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenPrompter,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("launch_prompter_${script.id}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.openPrompter, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewScriptDialog(
    defaultLang: String,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    val s = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(defaultLang) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newScript) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(s.scriptTitleHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_script_title_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { entry ->
                        FilterChip(
                            selected = lang == entry.code,
                            onClick = { lang = entry.code },
                            label = { Text("${entry.nativeLabel} (${entry.code.uppercase()})") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { s.newScript }, lang) },
                modifier = Modifier.testTag("confirm_new_script_button")
            ) {
                Text(s.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
private fun RenameScriptDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val s = LocalStrings.current
    var title by remember { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.rename) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(title) }) { Text(s.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportPreviewDialog(
    result: ImportResult,
    defaultLang: String,
    geminiNanoEnabled: Boolean,
    geminiNanoEngine: LocalGeminiNanoEngine,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(result) { mutableStateOf(result.suggestedTitle) }
    var text by remember(result) { mutableStateOf(result.rawText) }
    var lang by remember { mutableStateOf(defaultLang) }
    var isRefining by remember { mutableStateOf(false) }
    var aiStatusNote by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(s.importPreviewTitle)
                    if (geminiNanoEnabled) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = s.aiActiveBadge,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = "${result.sourceType} · ${result.detectedEncoding}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (geminiNanoEnabled) {
                    StudioAiInfoBanner(
                        descriptions = listOf(s.aiScanOcrDesc),
                        testTag = "import_preview_ai_info_banner"
                    )
                }
                if (result.warning != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = result.warning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                aiStatusNote?.let { note ->
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.scriptTitleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { entry ->
                        FilterChip(
                            selected = lang == entry.code,
                            onClick = { lang = entry.code },
                            label = { Text(entry.code.uppercase()) }
                        )
                    }
                }
                if (geminiNanoEnabled && text.isNotBlank()) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                isRefining = true
                                aiStatusNote = null
                                geminiNanoEngine.cleanImportedDocumentText(text, lang)
                                    .onSuccess { cleaned -> text = cleaned }
                                    .onFailure { err ->
                                        aiStatusNote = err.localizedMessage ?: s.geminiNanoStatusUnavailable
                                    }
                                isRefining = false
                            }
                        },
                        enabled = !isRefining,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_preview_ai_refine_button")
                    ) {
                        if (isRefining) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRefining) s.geminiNanoPolishing else s.aiImportRefineBtn)
                    }
                }
                OutlinedButton(
                    onClick = {
                        StudioFormatters.readClipboardText(context)?.let { text = it }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.pasteFromClipboard)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, text, lang) },
                enabled = text.isNotBlank() && !isRefining
            ) {
                Text(s.importSaveScript)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
