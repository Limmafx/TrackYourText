package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.domain.DictationController
import com.example.domain.LocalGeminiNanoEngine
import com.example.ui.components.StudioAiInfoBanner
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioRecRed
import kotlinx.coroutines.launch

/**
 * Reusable Voice-to-Script Dictation Sheet used by both LibraryScreen (Speak -> Save/Launch Prompter)
 * and EditorScreen (Speak -> Insert directly into active script).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DictationBottomSheet(
    defaultLanguageCode: String,
    geminiNanoEnabled: Boolean,
    geminiNanoEngine: LocalGeminiNanoEngine?,
    primaryActionLabel: String,
    secondaryActionLabel: String?,
    onDismiss: () -> Unit,
    onPrimaryAction: (text: String, languageCode: String) -> Unit,
    onSecondaryAction: ((text: String, languageCode: String) -> Unit)? = null
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(context) { DictationController(context.applicationContext) }
    val state by controller.state.collectAsStateWithLifecycle()

    var selectedLang by remember {
        mutableStateOf(AppLanguage.fromCode(defaultLanguageCode))
    }
    var isPolishing by remember { mutableStateOf(false) }
    var polishNotice by remember { mutableStateOf<String?>(null) }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            controller.start(selectedLang.defaultSpeechLocale)
        }
    }

    DisposableEffect(controller) {
        onDispose { controller.stop() }
    }

    ModalBottomSheet(
        onDismissRequest = {
            controller.stop()
            onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = s.dictateTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (geminiNanoEnabled) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = s.aiActiveBadge,
                            tint = StudioPrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (controller.isOnDeviceSupported()) s.dictateEngineOnDevice else s.dictateEngineSystem,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (controller.isOnDeviceSupported()) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (geminiNanoEnabled) {
                StudioAiInfoBanner(
                    descriptions = listOf(s.aiDictationDesc),
                    testTag = "dictation_ai_info_banner"
                )
            }

            // Language selector for dictation (RU / EN / PL / FR)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLang == lang,
                        onClick = {
                            if (selectedLang != lang) {
                                val wasRec = state.isRecording
                                if (wasRec) controller.stop()
                                selectedLang = lang
                                if (wasRec) controller.start(lang.defaultSpeechLocale)
                            }
                        },
                        label = { Text(lang.nativeLabel) }
                    )
                }
            }

            // Live mic button + audio level strip (Samsung Voice Recorder style centered hero button)
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (state.isRecording) StudioRecRed.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(if (state.isRecording) StudioRecRed else StudioPrimaryBlue)
                            .clickable {
                                if (state.isRecording) {
                                    controller.stop()
                                } else if (hasAudioPerm) {
                                    controller.start(selectedLang.defaultSpeechLocale)
                                } else {
                                    permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            .testTag("dictation_record_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (state.isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (state.isRecording) s.dictateStop else s.dictateStart,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = if (state.isRecording) s.dictateListening else s.dictateStart,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.isRecording) StudioRecRed else MaterialTheme.colorScheme.onSurface
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    ) {
                        drawRoundRect(
                            color = Color(0xFF28282C),
                            size = size,
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        val fillW = size.width * state.rmsLevel.coerceIn(0f, 1f)
                        if (fillW > 1f) {
                            drawRoundRect(
                                color = if (state.isRecording) StudioRecRed else StudioPrimaryBlue,
                                size = Size(fillW, size.height),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }
            }

            state.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = StudioRecRed)
            }
            polishNotice?.let { notice ->
                Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            // Live editable transcript box
            OutlinedTextField(
                value = if (state.isRecording) state.combinedText else state.finalText,
                onValueChange = { updated ->
                    if (!state.isRecording) controller.setEditedText(updated)
                },
                readOnly = state.isRecording,
                placeholder = { Text(s.dictateHint, style = MaterialTheme.typography.bodySmall) },
                minLines = 5,
                maxLines = 10,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dictation_transcript_input")
            )

            // Utility row: Clear + Optional Local Gemini Nano Polish
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        controller.clear()
                        polishNotice = null
                    },
                    enabled = state.combinedText.isNotBlank() && !isPolishing,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.dictateClear, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                if (geminiNanoEnabled && geminiNanoEngine != null) {
                    FilledTonalButton(
                        onClick = {
                            if (state.isRecording) controller.stop()
                            val raw = state.combinedText.trim()
                            if (raw.isNotEmpty()) {
                                scope.launch {
                                    isPolishing = true
                                    polishNotice = null
                                    val res = geminiNanoEngine.polishDictatedScript(raw, selectedLang.code)
                                    res.onSuccess { cleaned ->
                                        controller.setEditedText(cleaned)
                                    }.onFailure { err ->
                                        polishNotice = err.localizedMessage ?: s.geminiNanoStatusUnavailable
                                    }
                                    isPolishing = false
                                }
                            }
                        },
                        enabled = state.combinedText.isNotBlank() && !isPolishing,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dictation_polish_nano_button")
                    ) {
                        if (isPolishing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPolishing) s.geminiNanoPolishing else s.geminiNanoPolishBtn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary / Secondary finish buttons (equal-width row, zero overlap)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = {
                            controller.stop()
                            val text = state.combinedText.trim()
                            if (text.isNotEmpty()) {
                                onSecondaryAction(text, selectedLang.code)
                            }
                        },
                        enabled = state.combinedText.isNotBlank() && !isPolishing,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dictation_secondary_action_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(secondaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Button(
                    onClick = {
                        controller.stop()
                        val text = state.combinedText.trim()
                        if (text.isNotEmpty()) {
                            onPrimaryAction(text, selectedLang.code)
                        }
                    },
                    enabled = state.combinedText.isNotBlank() && !isPolishing,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dictation_primary_action_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
