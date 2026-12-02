package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.data.local.MediaCaptureType
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.SessionEventEntity
import com.example.data.local.SessionEventType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioRecRed
import com.example.ui.viewmodel.ReportViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsScreen(
    sessionsFlow: Flow<List<PracticeSessionEntity>>,
    onOpenReport: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val sessions by sessionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val s = LocalStrings.current
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(s.sessionsTitle, style = MaterialTheme.typography.titleLarge) },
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
            if (sessions.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Assessment, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(s.noSessionsTitle, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            s.noSessionsHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenReport(session.id) }
                                .testTag("session_card_${session.id}")
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = session.scriptTitleSnapshot,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val mType = MediaCaptureType.fromKey(session.mediaType)
                                    if (mType != MediaCaptureType.NONE) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    if (mType == MediaCaptureType.VIDEO) Icons.Default.Videocam else Icons.Default.Mic,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (mType == MediaCaptureType.VIDEO) "MP4" else "WAV",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateFmt.format(Date(session.startedAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${session.wpmOverall.roundToInt()} WPM",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${session.longPauseCount} ${s.longPausesLabel.lowercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewModel: ReportViewModel,
    onBack: () -> Unit,
    onRehearseScript: (scriptId: Long, sectionIndex: Int?) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    val isRu = s.language == AppLanguage.RU
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var exportPayload by remember { mutableStateOf<String?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && exportPayload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportPayload!!.toByteArray()) }
            }
            scope.launch {
                snackbarHostState.showSnackbar(if (isRu) "Отчёт JSON сохранён" else "JSON report saved")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && exportPayload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportPayload!!.toByteArray()) }
            }
            scope.launch {
                snackbarHostState.showSnackbar(if (isRu) "Отчёт CSV сохранён" else "CSV report saved")
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(s.reportTitle, style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(
                        onClick = { viewModel.deleteSession(onBack) },
                        modifier = Modifier.testTag("delete_session_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        val session = state.session
        if (state.isLoading || session == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp)
            ) {
                // Header card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(session.scriptTitleSnapshot, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${formatMs(session.durationMs)} · ${session.scrollMode.uppercase()} · L${session.presetLevel} · ${session.spokenWordCount} ${s.wordsUnit}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onRehearseScript(session.scriptId, null) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("rehearse_again_button")
                                ) {
                                    Icon(Icons.Default.Replay, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.rehearseSection)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                exportPayload = viewModel.buildJsonExport()
                                                exportJsonLauncher.launch("studioprompt_session_${session.id}.json")
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("export_json_button")
                                    ) {
                                        Icon(Icons.Default.Download, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("JSON")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                exportPayload = viewModel.buildCsvExport()
                                                exportCsvLauncher.launch("studioprompt_session_${session.id}.csv")
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("export_csv_button")
                                    ) {
                                        Icon(Icons.Default.Download, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("CSV")
                                    }
                                }
                            }
                        }
                    }
                }

                // Video Player if MP4 was recorded
                if (session.mediaType == MediaCaptureType.VIDEO.key &&
                    session.mediaFilePath != null &&
                    File(session.mediaFilePath).exists()
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Black),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.fromFile(File(session.mediaFilePath)))
                                        seekTo(100)
                                        setOnClickListener {
                                            if (isPlaying) pause() else start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Interactive Waveform + Playback Bar
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (state.hasPlayableMedia) {
                                    FilledIconButton(
                                        onClick = viewModel::togglePlayback,
                                        modifier = Modifier.testTag("report_play_audio_button")
                                    ) {
                                        Icon(
                                            if (state.isPlayingMedia) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (state.isPlayingMedia) s.pause else s.play
                                        )
                                    }
                                } else {
                                    Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.hasPlayableMedia) {
                                            "${formatMs(state.playbackPositionMs)} / ${formatMs(state.playbackDurationMs)}"
                                        } else s.noRecordingNote,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            InteractiveWaveformCanvas(
                                samples = state.waveform,
                                events = state.events,
                                durationMs = state.playbackDurationMs.coerceAtLeast(1L),
                                positionMs = state.playbackPositionMs,
                                onSeekMs = viewModel::seekToMs,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                            )
                        }
                    }
                }

                // Honest Transparent Metrics Cards (with expandable "How calculated & limits")
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricDisclosureCard(
                            title = s.wpmOverallLabel,
                            value = "${session.wpmOverall.roundToInt()} WPM",
                            secondary = "${s.wpmActiveLabel}: ${session.wpmActiveSpeech.roundToInt()} WPM",
                            formulaExplanation = if (isRu) {
                                "Формула: произнесённые/пройденные слова ÷ длительность × 60. «Чистая речь» исключает участки тишины по энергетическому VAD. Без расшифровки число слов оценивается по позиции прокрутки."
                            } else {
                                "Formula: spoken/progressed words ÷ duration × 60. 'Active Speech' excludes silence detected via energy VAD. Without ASR transcript, word count is estimated from scroll progress."
                            }
                        )
                        MetricDisclosureCard(
                            title = s.longPausesLabel,
                            value = "${session.longPauseCount}",
                            secondary = "${(session.longPauseRatio * 100).roundToInt()}% (> ${"%.1f".format(session.pauseThresholdMs / 1000f)}s)",
                            formulaExplanation = if (isRu) {
                                "Участки тишины дольше личного порога (${"%.1f".format(session.pauseThresholdMs / 1000f)} с) после начала речи. Нажмите на любую паузу в списке ниже, чтобы прослушать контекст."
                            } else {
                                "Silence segments exceeding your threshold (${"%.1f".format(session.pauseThresholdMs / 1000f)}s) after speech onset. Tap any pause below to audition the audio."
                            }
                        )
                        MetricDisclosureCard(
                            title = s.loudnessDynLabel,
                            value = if (session.avgDb > -59f) "${"%.1f".format(session.avgDb)} dBFS" else "—",
                            secondary = if (session.dynamicRangeDb > 0f) "P10–P90: ${"%.1f".format(session.dynamicRangeDb)} dB" else "",
                            formulaExplanation = if (isRu) {
                                "Средний RMS уровень речевых кадров и размах между 10-м и 90-м процентилем. Изменение дистанции до микрофона влияет на dBFS — учитывайте положение телефона."
                            } else {
                                "Mean speech-frame RMS and P10–P90 spread. Distance to the microphone affects dBFS directly; keep phone placement consistent."
                            }
                        )
                        MetricDisclosureCard(
                            title = s.pitchVarLabel,
                            value = session.pitchVariabilitySt?.let { "${"%.1f".format(it)} st" } ?: "—",
                            secondary = session.medianPitchHz?.let { "Median F0: ${it.roundToInt()} Hz" } ?: s.lowSignalNote,
                            formulaExplanation = if (isRu) {
                                "Размах 15–85 процентиля относительной высоты тона (полутоны) по автокорреляции (75–380 Гц) при уверенности ≥ 0.58. Показывается только при достаточном числе вокализованных кадров (${session.signalQualityNote}). Не является оценкой эмоций."
                            } else {
                                "15th–85th percentile fundamental frequency span (semitones) via autocorrelation (75–380 Hz, corr ≥ 0.58). Shown only with sufficient voiced frames (${session.signalQualityNote}). Not an emotion diagnosis."
                            }
                        )
                    }
                }

                // Baseline & Previous Session Comparison
                if (prefs.isCalibrated || state.previousSession != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(s.comparisonBaseline, style = MaterialTheme.typography.titleMedium)
                                if (prefs.isCalibrated) {
                                    val delta = (session.wpmOverall - prefs.baselineWpm).roundToInt()
                                    val sign = if (delta >= 0) "+" else ""
                                    Text(
                                        text = if (isRu) {
                                            "Ваша база: ${prefs.baselineWpm.roundToInt()} WPM → сегодня ${session.wpmOverall.roundToInt()} WPM ($sign$delta WPM)"
                                        } else {
                                            "Your baseline: ${prefs.baselineWpm.roundToInt()} WPM → today ${session.wpmOverall.roundToInt()} WPM ($sign$delta WPM)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                state.previousSession?.let { prev ->
                                    val deltaPrev = (session.wpmOverall - prev.wpmOverall).roundToInt()
                                    val sign = if (deltaPrev >= 0) "+" else ""
                                    Text(
                                        text = if (isRu) {
                                            "Прошлая сессия этого сценария: ${prev.wpmOverall.roundToInt()} WPM ($sign$deltaPrev), пауз: ${prev.longPauseCount} → ${session.longPauseCount}"
                                        } else {
                                            "Previous take of this script: ${prev.wpmOverall.roundToInt()} WPM ($sign$deltaPrev), pauses: ${prev.longPauseCount} → ${session.longPauseCount}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Timeline Events List
                item {
                    Text(s.timelineEvents, style = MaterialTheme.typography.titleMedium)
                }

                if (state.events.isEmpty()) {
                    item {
                        Text(
                            s.noEventsFound,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.events, key = { it.id }) { ev ->
                        TimelineEventCard(
                            event = ev,
                            isRu = isRu,
                            onSeek = { viewModel.seekToMs(ev.timestampMs) },
                            onToggleError = { viewModel.toggleEventAnalysisError(ev) }
                        )
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun InteractiveWaveformCanvas(
    samples: List<Float>,
    events: List<SessionEventEntity>,
    durationMs: Long,
    positionMs: Long,
    onSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val bars = remember(samples) {
        if (samples.isNotEmpty()) samples else List(48) { 0.12f }
    }
    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier.pointerInput(durationMs) {
            detectTapGestures { offset ->
                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                onSeekMs((frac * durationMs).toLong())
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val barWidth = (w / bars.size.toFloat()) * 0.68f
        val step = w / bars.size.toFloat()

        bars.forEachIndexed { idx, amp ->
            val x = idx * step
            val barFrac = idx.toFloat() / bars.size.toFloat()
            val barH = (amp.coerceIn(0.06f, 1f) * (h * 0.85f))
            val top = (h - barH) / 2f
            drawRoundRect(
                color = if (barFrac <= progress) StudioPrimaryBlue else Color(0xFF3F3F46),
                topLeft = Offset(x, top),
                size = Size(barWidth.coerceAtLeast(2f), barH),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }

        // Event markers on timeline
        events.forEach { ev ->
            val x = ((ev.timestampMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)) * w
            val color = when (SessionEventType.fromKey(ev.type)) {
                SessionEventType.LONG_PAUSE -> StudioRecRed
                SessionEventType.POSSIBLE_REPEAT, SessionEventType.POSSIBLE_SKIP -> StudioAmber
                else -> StudioCyan
            }
            drawLine(color = color, start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 2.dp.toPx())
        }

        // DaVinci Resolve crimson playhead cursor
        val playX = progress * w
        drawLine(color = StudioRecRed, start = Offset(playX, 0f), end = Offset(playX, h), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun MetricDisclosureCard(
    title: String,
    value: String,
    secondary: String,
    formulaExplanation: String
) {
    val s = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = value,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (secondary.isNotBlank()) {
                        Text(secondary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Icon(
                    Icons.Default.Info,
                    contentDescription = s.howCalculated,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = formulaExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineEventCard(
    event: SessionEventEntity,
    isRu: Boolean,
    onSeek: () -> Unit,
    onToggleError: () -> Unit
) {
    val s = LocalStrings.current
    val typeEnum = SessionEventType.fromKey(event.type)
    val label = when (typeEnum) {
        SessionEventType.LONG_PAUSE -> if (isRu) "Длинная пауза" else "Long Pause"
        SessionEventType.POSSIBLE_REPEAT -> if (isRu) "Вероятный повтор" else "Possible Repeat"
        SessionEventType.POSSIBLE_SKIP -> if (isRu) "Вероятный пропуск" else "Possible Skip"
        SessionEventType.SECTION_MARK -> if (isRu) "Переход к секции" else "Section Marker"
        SessionEventType.MANUAL_OVERRIDE -> if (isRu) "Ручной сдвиг" else "Manual Override"
        SessionEventType.POSITION_LOST -> if (isRu) "Потеря позиции речи" else "Voice Position Lost"
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (event.markedAsAnalysisError) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            } else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSeek)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = formatMs(event.timestampMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$label · ${(event.confidence * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (event.excerpt.isNotBlank()) {
                        Text(
                            text = event.excerpt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onToggleError,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        Icons.Default.Flag,
                        contentDescription = null,
                        tint = if (event.markedAsAnalysisError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (event.markedAsAnalysisError) s.markedAsError else s.markAnalysisError,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val sec = (ms / 1000L).toInt().coerceAtLeast(0)
    return "%02d:%02d".format(sec / 60, sec % 60)
}
