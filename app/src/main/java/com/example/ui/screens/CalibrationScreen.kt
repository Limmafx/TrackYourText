package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.i18n.LocalStrings
import com.example.ui.components.StudioSectionCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioRecRed
import com.example.ui.viewmodel.CalibrationViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    val adaptive = LocalAdaptiveLayout.current
    val context = LocalContext.current

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
        if (granted) pendingAction?.invoke()
        pendingAction = null
    }

    fun requireMic(action: () -> Unit) {
        if (hasAudioPerm) action() else {
            pendingAction = action
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val calibrationPassage = s.calibrationPassage
    var newTerm by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(s.calibrationTitle, style = MaterialTheme.typography.titleLarge) },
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
                if (prefs.isCalibrated) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        s.calibratedBadge,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = buildString {
                                            append("${prefs.baselineWpm.roundToInt()} WPM")
                                            if (prefs.baselineMedianPitchHz > 0f) append(" · F0 ${prefs.baselineMedianPitchHz.roundToInt()} Hz")
                                            append(" · Noise ${prefs.baselineNoiseFloorDb.roundToInt()} dBFS")
                                        },
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    StudioSectionCard(title = s.micCheckTitle) {
                        Text(s.micCheckHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LiveMicLevelMeter(
                            level = state.liveAudio.normalizedLevel,
                            db = state.liveAudio.currentDb,
                            isClipping = state.liveAudio.isClipping
                        )
                        Button(
                            onClick = { requireMic { viewModel.toggleMicTest() } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calibration_test_mic_button")
                        ) {
                            Icon(Icons.Default.Mic, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isTestingMic) s.stopTest else s.testMic)
                        }
                    }
                }

                item {
                    StudioSectionCard(title = s.readCalibrationTitle) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = calibrationPassage,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        if (state.isReadingPassage) {
                            LiveMicLevelMeter(
                                level = state.liveAudio.normalizedLevel,
                                db = state.liveAudio.currentDb,
                                isClipping = state.liveAudio.isClipping
                            )
                        }
                        Button(
                            onClick = {
                                if (state.isReadingPassage) {
                                    viewModel.finishBaselineReading(calibrationPassage)
                                } else {
                                    requireMic { viewModel.startBaselineReading() }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isReadingPassage) StudioEmerald else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calibration_passage_button")
                        ) {
                            Text(if (state.isReadingPassage) s.finishReading else s.startReading)
                        }
                    }
                }

                item {
                    StudioSectionCard(title = s.personalGlossary) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newTerm,
                                onValueChange = { newTerm = it },
                                placeholder = { Text(s.addGlossaryHint) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("glossary_input")
                            )
                            Button(
                                onClick = {
                                    viewModel.addGlossaryTerm(newTerm)
                                    newTerm = ""
                                },
                                enabled = newTerm.isNotBlank(),
                                modifier = Modifier.testTag("add_glossary_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = s.addBtn)
                            }
                        }
                        if (prefs.personalGlossary.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                prefs.personalGlossary.forEach { term ->
                                    InputChip(
                                        selected = false,
                                        onClick = { viewModel.removeGlossaryTerm(term) },
                                        label = { Text(term) },
                                        trailingIcon = { Icon(Icons.Default.Close, contentDescription = s.delete, modifier = Modifier.size(16.dp)) }
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun LiveMicLevelMeter(level: Float, db: Float, isClipping: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${db.roundToInt()} dBFS",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = if (isClipping) StudioRecRed else MaterialTheme.colorScheme.onSurface
            )
            if (isClipping) {
                Text(
                    "CLIP!",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioRecRed,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            drawRoundRect(
                color = Color(0xFF28282C),
                size = size,
                cornerRadius = CornerRadius(6f, 6f)
            )
            val fillWidth = (size.width * level.coerceIn(0f, 1f))
            val barColor = when {
                isClipping || level > 0.88f -> StudioRecRed
                level > 0.65f -> StudioAmber
                else -> StudioEmerald
            }
            drawRoundRect(
                color = barColor,
                size = Size(fillWidth, size.height),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
}
