package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.core.util.StudioFormatters
import com.example.domain.CleanupOptions
import com.example.domain.CleanupSummary
import com.example.domain.ParsedScript
import com.example.domain.ScriptBlock
import com.example.domain.ScriptParserEngine
import com.example.ui.components.StudioAiInfoBanner
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledWarmWhite
import com.example.ui.viewmodel.EditorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenPrompter: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    val context = LocalContext.current
    val isRu = s.language == AppLanguage.RU

    var showVersionsSheet by remember { mutableStateOf(false) }
    var showDictationSheet by remember { mutableStateOf(false) }
    var compactTab by remember { mutableIntStateOf(0) }

    val estRead = remember(state.parsed.speakableWordCount, prefs.isCalibrated, prefs.baselineWpm, isRu) {
        ScriptParserEngine.formatReadingTimeEstimate(
            state.parsed.speakableWordCount,
            prefs.baselineWpm.takeIf { prefs.isCalibrated },
            isRu
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveNow()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = s.editorTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.saveNow(versionNote = s.save) },
                        modifier = Modifier.testTag("editor_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = s.save)
                    }
                    Button(
                        onClick = {
                            viewModel.saveNow()
                            onOpenPrompter(state.scriptId)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("editor_open_prompter_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.openPrompter, maxLines = 1, softWrap = false)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Dedicated Status Strip (no crowding in TopAppBar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.hasUnsavedChanges) s.unsavedChanges else s.savedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.hasUnsavedChanges) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${state.parsed.speakableWordCount} ${s.wordsUnit} · $estRead",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Action Ribbon (Paste, Section, Cue, Cleanup, Versions, 4-Language Cycling Chip)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    AssistChip(
                        onClick = {
                            StudioFormatters.readClipboardText(context)?.let { clip ->
                                val current = state.content.trimEnd()
                                val combined = if (current.isEmpty()) clip else "$current\n\n$clip"
                                viewModel.onContentChange(combined)
                            }
                        },
                        label = { Text(s.pasteBtn) },
                        leadingIcon = { Icon(Icons.Default.ContentPaste, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("editor_paste_chip")
                    )
                }
                item {
                    AssistChip(
                        onClick = {
                            val num = state.parsed.sections.size + 1
                            val label = when (state.language) {
                                "ru" -> "Блок $num"
                                "pl" -> "Część $num"
                                "fr" -> "Partie $num"
                                else -> "Part $num"
                            }
                            viewModel.insertSectionMarker(label)
                        },
                        label = { Text(s.insertSection) },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("insert_section_chip")
                    )
                }
                item {
                    AssistChip(
                        onClick = {
                            val cue = when (state.language) {
                                "ru" -> "пауза 1 сек, взгляд в камеру"
                                "pl" -> "pauza 1 s, spójrz w obiektyw"
                                "fr" -> "pause 1 s, regard caméra"
                                else -> "pause 1s, look at lens"
                            }
                            viewModel.insertStageCue(cue)
                        },
                        label = { Text(s.insertCue) },
                        leadingIcon = { Icon(Icons.Default.ChatBubbleOutline, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("insert_cue_chip")
                    )
                }
                item {
                    AssistChip(
                        onClick = { showDictationSheet = true },
                        label = { Text(s.dictateBtn) },
                        leadingIcon = { Icon(Icons.Default.Mic, null, Modifier.size(16.dp)) },
                        trailingIcon = if (prefs.geminiNanoEnabled) {
                            {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = s.aiActiveBadge,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("editor_dictate_chip")
                    )
                }
                item {
                    AssistChip(
                        onClick = viewModel::openCleanupPreview,
                        label = { Text(s.cleanupText) },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("cleanup_text_chip")
                    )
                }
                if (prefs.geminiNanoEnabled) {
                    item {
                        AssistChip(
                            onClick = viewModel::polishContentWithGeminiNano,
                            enabled = !state.isPolishingNano && state.content.isNotBlank(),
                            label = {
                                Text(if (state.isPolishingNano) s.geminiNanoPolishing else s.geminiNanoPolishBtn)
                            },
                            leadingIcon = {
                                if (state.isPolishingNano) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                                }
                            },
                            modifier = Modifier.testTag("editor_gemini_nano_chip")
                        )
                    }
                }
                item {
                    AssistChip(
                        onClick = { showVersionsSheet = true },
                        label = { Text("${s.versionHistory} (${state.versions.size})") },
                        leadingIcon = { Icon(Icons.Default.History, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("version_history_chip")
                    )
                }
                item {
                    val langs = AppLanguage.entries.map { it.code }
                    FilterChip(
                        selected = true,
                        onClick = {
                            val idx = langs.indexOf(state.language.lowercase()).coerceAtLeast(0)
                            val next = langs[(idx + 1) % langs.size]
                            viewModel.onLanguageChange(next)
                        },
                        label = { Text(state.language.uppercase()) }
                    )
                }
            }

            if (prefs.geminiNanoEnabled) {
                StudioAiInfoBanner(
                    descriptions = listOf(s.aiEditorCleanDesc),
                    testTag = "editor_ai_info_banner",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            state.nanoMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = viewModel::clearNanoMessage, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = s.close, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Adaptive Editor: Two-pane on Tablet/Expanded (>= 720dp), Tabbed on Phone
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 720.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        EditorInputPane(
                            title = state.title,
                            content = state.content,
                            onTitleChange = viewModel::onTitleChange,
                            onContentChange = viewModel::onContentChange,
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight()
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        PrompterLivePreviewPane(
                            parsed = state.parsed,
                            fontFamilyChoice = prefs.fontChoice.toFontFamily(),
                            modifier = Modifier
                                .weight(0.85f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TabRow(selectedTabIndex = compactTab) {
                            Tab(
                                selected = compactTab == 0,
                                onClick = { compactTab = 0 },
                                text = { Text(s.editScript) }
                            )
                            Tab(
                                selected = compactTab == 1,
                                onClick = { compactTab = 1 },
                                text = { Text(s.livePreview) }
                            )
                        }
                        if (compactTab == 0) {
                            EditorInputPane(
                                title = state.title,
                                content = state.content,
                                onTitleChange = viewModel::onTitleChange,
                                onContentChange = viewModel::onContentChange,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            PrompterLivePreviewPane(
                                parsed = state.parsed,
                                fontFamilyChoice = prefs.fontChoice.toFontFamily(),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    state.cleanupPreview?.let { summary ->
        CleanupDiffDialog(
            beforeText = state.content,
            options = state.cleanupOptions,
            summary = summary,
            onOptionsChange = viewModel::updateCleanupOptions,
            onApply = viewModel::applyCleanup,
            onDismiss = viewModel::dismissCleanup
        )
    }

    if (showVersionsSheet) {
        ModalBottomSheet(onDismissRequest = { showVersionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(s.versionHistory, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    s.rawOriginalKept,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Original (${state.sourceType})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = state.rawOriginal.take(90).replace("\n", " "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = {
                            viewModel.restoreRawOriginal()
                            showVersionsSheet = false
                        }) {
                            Icon(Icons.Default.Restore, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.restoreVersion)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(260.dp)
                ) {
                    items(state.versions, key = { it.id }) { v ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(v.changeNote, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        fmt.format(Date(v.createdAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = {
                                    viewModel.restoreVersion(v)
                                    showVersionsSheet = false
                                }) {
                                    Text(s.restoreVersion)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDictationSheet) {
        DictationBottomSheet(
            defaultLanguageCode = state.language,
            geminiNanoEnabled = prefs.geminiNanoEnabled,
            geminiNanoEngine = viewModel.geminiNanoEngine,
            primaryActionLabel = s.dictateInsertToEditor,
            secondaryActionLabel = null,
            onDismiss = { showDictationSheet = false },
            onPrimaryAction = { dictatedText, _ ->
                showDictationSheet = false
                val current = state.content.trimEnd()
                val combined = if (current.isEmpty()) dictatedText else "$current\n\n$dictatedText"
                viewModel.onContentChange(combined)
            }
        )
    }
}

@Composable
private fun EditorInputPane(
    title: String,
    content: String,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Column(
        modifier = modifier
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            placeholder = { Text(s.scriptTitleHint) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_title_input")
        )
        OutlinedTextField(
            value = content,
            onValueChange = onContentChange,
            placeholder = { Text(s.scriptBodyHint) },
            minLines = 14,
            textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_body_input")
        )
    }
}

@Composable
private fun PrompterLivePreviewPane(
    parsed: ParsedScript,
    fontFamilyChoice: androidx.compose.ui.text.font.FontFamily,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(OledBlack)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        parsed.blocks.forEach { block ->
            when (block) {
                is ScriptBlock.SectionHeader -> {
                    Surface(
                        color = Color(0xFF1A2B45),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = block.title.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF60A5FA),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                is ScriptBlock.StageCue -> {
                    Text(
                        text = "(${block.text})",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontStyle = FontStyle.Italic,
                            fontFamily = fontFamilyChoice
                        ),
                        color = Color(0xFF60A5FA).copy(alpha = 0.78f)
                    )
                }
                is ScriptBlock.SpokenParagraph -> {
                    val annotated = buildAnnotatedString {
                        block.spans.forEach { span ->
                            if (span.isCue) {
                                withStyle(
                                    SpanStyle(
                                        color = Color(0xFF60A5FA).copy(alpha = 0.72f),
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 16.sp
                                    )
                                ) {
                                    append(span.text)
                                }
                            } else {
                                withStyle(SpanStyle(color = OledWarmWhite)) {
                                    append(span.text)
                                }
                            }
                        }
                    }
                    Text(
                        text = annotated,
                        fontFamily = fontFamilyChoice,
                        fontSize = 22.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanupDiffDialog(
    beforeText: String,
    options: CleanupOptions,
    summary: CleanupSummary,
    onOptionsChange: (CleanupOptions) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.cleanupTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RuleCheckboxRow(s.ruleMergeLines, options.mergeBrokenLines) {
                    onOptionsChange(options.copy(mergeBrokenLines = it))
                }
                RuleCheckboxRow(s.ruleNormalizeSpaces, options.normalizeSpacesAndDashes) {
                    onOptionsChange(options.copy(normalizeSpacesAndDashes = it))
                }
                RuleCheckboxRow(s.ruleFlagUrls, options.flagUrlsAsCues) {
                    onOptionsChange(options.copy(flagUrlsAsCues = it))
                }
                RuleCheckboxRow(s.ruleStripPageNumbers, options.stripPageNumbers) {
                    onOptionsChange(options.copy(stripPageNumbers = it))
                }

                HorizontalDivider()
                Text(
                    text = "${s.beforeLabel}: ${beforeText.length} ch  →  ${s.afterLabel}: ${summary.cleanedText.length} ch",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = summary.cleanedText.take(420),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onApply,
                modifier = Modifier.testTag("apply_cleanup_button")
            ) {
                Text(s.apply)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
private fun RuleCheckboxRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
