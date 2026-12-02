package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.adaptive.StudioWindowClass
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.data.local.PrompterThemeMode
import com.example.data.local.VolumeKeyAction
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StudioRepository
import com.example.domain.GeminiDownloadUpdate
import com.example.domain.GeminiNanoAvailability
import com.example.domain.LocalGeminiNanoEngine
import com.example.ui.components.StudioAiInfoBanner
import com.example.ui.components.StudioAiSparkleIcon
import com.example.ui.components.StudioCountdownControlBlock
import com.example.ui.components.StudioExactNumberDialog
import com.example.ui.components.StudioEyeTrackingCard
import com.example.ui.components.StudioGuideLineControls
import com.example.ui.components.StudioLabeledSlider
import com.example.ui.components.StudioRampSpeedCard
import com.example.ui.components.StudioSectionCard
import com.example.ui.components.StudioSpeedControlBlock
import com.example.ui.components.StudioSwitchRow
import com.example.ui.components.StudioTypographySliders
import com.example.ui.theme.EditorThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledWarmWhite
import com.example.ui.theme.PrompterFontChoice
import com.example.ui.theme.SoftDarkBg
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.calculateContrastRatio
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Modular SettingsScreen rebuilt with DRY StudioCommonControls.
 * Now exposes full Pre-Roll Countdown toggle & duration controls alongside speed, ramp-up,
 * guide line styling, local Gemini Nano toggle, themes, hardware keys, audio, and privacy.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferencesRepository: UserPreferencesRepository,
    studioRepository: StudioRepository,
    geminiNanoEngine: LocalGeminiNanoEngine,
    modifier: Modifier = Modifier
) {
    val prefs by preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val s = LocalStrings.current
    val adaptive = LocalAdaptiveLayout.current
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showSpeedInputDialog by remember { mutableStateOf(false) }
    var nanoStatus by remember { mutableStateOf(GeminiNanoAvailability.CHECKING) }
    var nanoDownloadInfo by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(geminiNanoEngine) {
        nanoStatus = geminiNanoEngine.checkAvailability()
    }

    val matchesQuery: (String) -> Boolean = { text ->
        search.isBlank() || text.contains(search, ignoreCase = true)
    }

    val (pBg, pFg) = when (prefs.prompterTheme) {
        PrompterThemeMode.OLED_BLACK -> OledBlack to OledWarmWhite
        PrompterThemeMode.SOFT_DARK -> SoftDarkBg to Color(0xFFE2E8F0)
        PrompterThemeMode.HIGH_LIGHT -> Color(0xFFFAFAFA) to Color(0xFF0A0A0A)
    }
    val contrastRatio = remember(pBg, pFg) { calculateContrastRatio(pFg, pBg) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(s.settingsTitle, style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.contentMaxWidth.coerceAtMost(960.dp))
            ) {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(s.searchSettingsHint) },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_input")
                    )
                }

                // 1. INTERFACE LANGUAGE (RU / EN / PL / FR)
                if (matchesQuery("${s.sectionLanguage} russian english polski francais язык")) {
                    item {
                        StudioSectionCard(title = s.sectionLanguage) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = prefs.language == lang,
                                        onClick = { scope.launch { preferencesRepository.updateLanguage(lang) } },
                                        label = { Text(lang.nativeLabel) },
                                        modifier = Modifier.testTag("lang_${lang.code}_chip")
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. SPEED, COUNTDOWN, RAMP-UP, EYE-GAZE LAB, TYPOGRAPHY & GUIDE LINE
                if (matchesQuery("${s.sectionSpeedAndText} ${s.eyeTrackingTitle} ${s.countdownToggleLabel} ${s.autoAdaptDisplayTitle} ${s.speedLabel} ${s.rampSpeedTitle} ${s.guideThicknessLabel} ${s.fontSize} ${s.mirrorH} eye gaze ml tablet phone countdown speed text взгляд глаза планшет телефон отсчет скорость шрифт линия")) {
                    item {
                        StudioSectionCard(title = s.sectionSpeedAndText) {
                            val detectedLabel = when (adaptive.widthClass) {
                                StudioWindowClass.COMPACT -> s.detectedDevicePhone
                                StudioWindowClass.MEDIUM -> s.detectedDeviceMedium
                                StudioWindowClass.EXPANDED -> s.detectedDeviceTablet
                            }
                            Surface(
                                color = StudioPrimaryBlue.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_detected_screen_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = detectedLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StudioPrimaryBlue,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${adaptive.availableWidthDp.value.roundToInt()}×${adaptive.availableHeightDp.value.roundToInt()} dp",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            StudioSwitchRow(
                                label = s.autoAdaptDisplayTitle,
                                subtitle = s.autoAdaptDisplaySubtitle,
                                checked = prefs.autoAdaptDisplay,
                                onCheckedChange = {
                                    scope.launch { preferencesRepository.updateTypography(autoAdaptDisplay = it) }
                                },
                                switchTestTag = "settings_auto_adapt_switch"
                            )

                            StudioCountdownControlBlock(
                                enabled = prefs.countdownEnabled,
                                seconds = prefs.countdownSeconds,
                                onEnabledChange = {
                                    scope.launch { preferencesRepository.updateTypography(countdownEnabled = it) }
                                },
                                onSecondsChange = { sec ->
                                    scope.launch { preferencesRepository.updateTypography(countdownSec = sec) }
                                },
                                switchTestTag = "settings_countdown_switch"
                            )

                            StudioSpeedControlBlock(
                                speedPxPerSec = prefs.autoScrollSpeedPxPerSec,
                                onSpeedChange = { v ->
                                    scope.launch { preferencesRepository.updateTrainingSettings(scrollSpeedPx = v) }
                                },
                                onOpenExactDialog = { showSpeedInputDialog = true }
                            )

                            StudioRampSpeedCard(
                                prefs = prefs,
                                onUpdateRamp = { enabled, mode, stepPx, intervalSec, maxSpeedPx ->
                                    scope.launch {
                                        preferencesRepository.updateRampSettings(
                                            enabled = enabled,
                                            mode = mode,
                                            stepPxPerSec = stepPx,
                                            intervalSec = intervalSec,
                                            maxSpeedPxPerSec = maxSpeedPx
                                        )
                                    }
                                },
                                switchTestTag = "settings_ramp_speed_switch"
                            )

                            StudioEyeTrackingCard(
                                prefs = prefs,
                                onToggleEnabled = { enabled ->
                                    scope.launch { preferencesRepository.updateEyeTrackingSettings(enabled = enabled) }
                                },
                                onSensitivityChange = { sens ->
                                    scope.launch { preferencesRepository.updateEyeTrackingSettings(sensitivity = sens) }
                                },
                                onPauseOnLookAwayChange = { pauseAway ->
                                    scope.launch { preferencesRepository.updateEyeTrackingSettings(pauseOnLookAway = pauseAway) }
                                },
                                onShowHudChange = { showHud ->
                                    scope.launch { preferencesRepository.updateEyeTrackingSettings(showHud = showHud) }
                                },
                                switchTestTag = "settings_eye_tracking_switch"
                            )

                            StudioTypographySliders(
                                prefs = prefs,
                                onFontSize = { scope.launch { preferencesRepository.updateTypography(fontSizeSp = it) } },
                                onLineSpacing = { scope.launch { preferencesRepository.updateTypography(lineSpacing = it) } },
                                onColumnWidth = { scope.launch { preferencesRepository.updateTypography(columnWidth = it) } }
                            )

                            StudioGuideLineControls(
                                prefs = prefs,
                                onGuideHeight = { scope.launch { preferencesRepository.updateTypography(guideHeight = it) } },
                                onGuideThickness = { scope.launch { preferencesRepository.updateTypography(guideThicknessDp = it) } },
                                onGuideAlpha = { scope.launch { preferencesRepository.updateTypography(guideAlpha = it) } },
                                onGuideBandStyle = { scope.launch { preferencesRepository.updateTypography(guideBandStyle = it) } },
                                onGuideColor = { scope.launch { preferencesRepository.updateTypography(guideColorKey = it) } }
                            )

                            HorizontalDivider()

                            Text(s.fontChoice, style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PrompterFontChoice.entries.forEach { font ->
                                    FilterChip(
                                        selected = prefs.fontChoice == font,
                                        onClick = { scope.launch { preferencesRepository.updateTypography(fontChoice = font) } },
                                        label = { Text(font.label) }
                                    )
                                }
                            }

                            StudioSwitchRow(
                                label = s.mirrorH,
                                checked = prefs.mirrorHorizontal,
                                onCheckedChange = { scope.launch { preferencesRepository.updateTypography(mirrorH = it) } }
                            )
                            StudioSwitchRow(
                                label = s.mirrorV,
                                checked = prefs.mirrorVertical,
                                onCheckedChange = { scope.launch { preferencesRepository.updateTypography(mirrorV = it) } }
                            )
                        }
                    }
                }

                // 3. OPTIONAL LOCAL ON-DEVICE GEMINI NANO (GALAXY S26 ULTRA / AICORE)
                if (matchesQuery("${s.sectionGeminiNano} gemini nano aicore galaxy s26 ai ocr")) {
                    item {
                        StudioSectionCard(title = s.sectionGeminiNano) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StudioAiSparkleIcon(size = 20.dp)
                                    Text(s.geminiNanoToggle, style = MaterialTheme.typography.titleSmall)
                                }
                                Switch(
                                    checked = prefs.geminiNanoEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            preferencesRepository.updateGeminiNanoEnabled(enabled)
                                            if (enabled) {
                                                nanoStatus = GeminiNanoAvailability.CHECKING
                                                nanoStatus = geminiNanoEngine.checkAvailability()
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("settings_gemini_nano_switch")
                                )
                            }

                            Text(
                                text = s.geminiNanoSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (prefs.geminiNanoEnabled) {
                                StudioAiInfoBanner(
                                    descriptions = listOf(s.aiDictationDesc, s.aiScanOcrDesc, s.aiEditorCleanDesc),
                                    testTag = "settings_ai_features_breakdown"
                                )
                            }

                            val (statusColor, statusText) = when (nanoStatus) {
                                GeminiNanoAvailability.CHECKING -> StudioPrimaryBlue to s.geminiNanoStatusChecking
                                GeminiNanoAvailability.AVAILABLE -> StudioEmerald to s.geminiNanoStatusAvailable
                                GeminiNanoAvailability.DOWNLOADABLE -> StudioAmber to s.geminiNanoStatusDownloadable
                                GeminiNanoAvailability.DOWNLOADING -> StudioPrimaryBlue to (nanoDownloadInfo ?: s.geminiNanoStatusDownloading)
                                GeminiNanoAvailability.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant to s.geminiNanoStatusUnavailable
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (nanoStatus == GeminiNanoAvailability.CHECKING || nanoStatus == GeminiNanoAvailability.DOWNLOADING) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(statusColor))
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            nanoStatus = GeminiNanoAvailability.CHECKING
                                            nanoStatus = geminiNanoEngine.checkAvailability()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.geminiNanoRefreshBtn, maxLines = 1)
                                }
                                if (nanoStatus == GeminiNanoAvailability.DOWNLOADABLE) {
                                    FilledTonalButton(
                                        onClick = {
                                            scope.launch {
                                                nanoStatus = GeminiNanoAvailability.DOWNLOADING
                                                geminiNanoEngine.downloadModel().collect { update ->
                                                    when (update) {
                                                        is GeminiDownloadUpdate.Started -> {
                                                            val mb = (update.totalBytes / (1024 * 1024)).coerceAtLeast(1)
                                                            nanoDownloadInfo = "${s.geminiNanoStatusDownloading} (${mb} MB)"
                                                        }
                                                        is GeminiDownloadUpdate.Progress -> {
                                                            val mb = update.bytesDownloaded / (1024 * 1024)
                                                            nanoDownloadInfo = "${s.geminiNanoStatusDownloading} ${mb} MB"
                                                        }
                                                        GeminiDownloadUpdate.Completed -> {
                                                            nanoDownloadInfo = null
                                                            nanoStatus = GeminiNanoAvailability.AVAILABLE
                                                        }
                                                        is GeminiDownloadUpdate.Failed -> {
                                                            nanoDownloadInfo = update.message
                                                            nanoStatus = GeminiNanoAvailability.UNAVAILABLE
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.geminiNanoDownloadBtn, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. DISPLAY & THEMES
                if (matchesQuery("${s.sectionDisplay} ${s.editorThemeLabel} ${s.prompterTheme} oled dark light wcag")) {
                    item {
                        StudioSectionCard(title = s.sectionDisplay) {
                            Text(s.editorThemeLabel, style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    EditorThemeMode.DARK to s.themeDark,
                                    EditorThemeMode.LIGHT to s.themeLight,
                                    EditorThemeMode.SYSTEM to s.themeSystem
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = prefs.editorTheme == mode,
                                        onClick = { scope.launch { preferencesRepository.updateEditorTheme(mode) } },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            HorizontalDivider()
                            Text(s.prompterTheme, style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    PrompterThemeMode.OLED_BLACK to s.themeOled,
                                    PrompterThemeMode.SOFT_DARK to s.themeSoftDark,
                                    PrompterThemeMode.HIGH_LIGHT to s.themeHighLight
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = prefs.prompterTheme == mode,
                                        onClick = { scope.launch { preferencesRepository.updatePrompterTheme(mode) } },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    if (contrastRatio >= 4.5) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (contrastRatio >= 4.5) StudioEmerald else StudioAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "WCAG Contrast: ${"%.1f".format(contrastRatio)}:1",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // 5. CONTROLS & HARDWARE KEYS
                if (matchesQuery("${s.sectionControls} ${s.volumeKeysMode} bluetooth keyboard")) {
                    item {
                        StudioSectionCard(title = s.sectionControls) {
                            Text(s.volumeKeysMode, style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    VolumeKeyAction.PLAY_PAUSE to s.volumePlayPause,
                                    VolumeKeyAction.SPEED to s.volumeSpeed,
                                    VolumeKeyAction.OFF to s.volumeOff
                                ).forEach { (act, label) ->
                                    FilterChip(
                                        selected = prefs.volumeKeyAction == act,
                                        onClick = {
                                            scope.launch { preferencesRepository.updateTrainingSettings(volumeKeyAction = act) }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. AUDIO & SPEECH RECOGNITION
                if (matchesQuery("${s.sectionAudio} ${s.pauseThresholdLabel} ${s.voiceLocaleLabel} wpm")) {
                    item {
                        StudioSectionCard(title = s.sectionAudio) {
                            StudioLabeledSlider(
                                label = "${s.pauseThresholdLabel}: ${"%.1f".format(prefs.longPauseThresholdMs / 1000f)} s",
                                value = prefs.longPauseThresholdMs.toFloat(),
                                range = 700f..3500f,
                                onChange = { ms ->
                                    scope.launch { preferencesRepository.updateTrainingSettings(pauseThresholdMs = ms.toLong()) }
                                }
                            )
                            Text(s.voiceLocaleLabel, style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = prefs.speechLocaleTag == lang.defaultSpeechLocale,
                                        onClick = {
                                            scope.launch {
                                                preferencesRepository.updateTrainingSettings(speechLocaleTag = lang.defaultSpeechLocale)
                                            }
                                        },
                                        label = { Text("${lang.nativeLabel} (${lang.defaultSpeechLocale})") }
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. PRIVACY & LOCAL STORAGE
                if (matchesQuery("${s.sectionPrivacy} ${s.dontStoreRecordings} ${s.deleteAllRecordings} offline")) {
                    item {
                        StudioSectionCard(title = s.sectionPrivacy) {
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Shield, null, tint = StudioEmerald, modifier = Modifier.size(20.dp))
                                Text(
                                    s.offlinePrivacyNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioSwitchRow(
                                label = s.dontStoreRecordings,
                                checked = prefs.dontStoreRecordings,
                                onCheckedChange = {
                                    scope.launch { preferencesRepository.updateTrainingSettings(dontStoreRecordings = it) }
                                }
                            )
                            OutlinedButton(
                                onClick = { showDeleteAllDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delete_all_recordings_button")
                            ) {
                                Icon(Icons.Default.DeleteForever, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.deleteAllRecordings)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }

    if (showSpeedInputDialog) {
        StudioExactNumberDialog(
            title = s.enterSpeedTitle,
            hint = s.enterSpeedHint,
            initialValue = prefs.autoScrollSpeedPxPerSec.roundToInt(),
            maxDigits = 3,
            onDismiss = { showSpeedInputDialog = false },
            onApply = { entered ->
                scope.launch { preferencesRepository.updateTrainingSettings(scrollSpeedPx = entered.toFloat()) }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(s.deleteAllRecordings) },
            text = { Text(s.deleteAllConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllDialog = false
                        scope.launch { studioRepository.deleteAllLocalMediaRecordings() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text(s.cancel) }
            }
        )
    }
}
