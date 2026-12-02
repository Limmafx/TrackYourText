package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.util.StudioFormatters
import com.example.data.preferences.UserPreferences
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPrimaryBlue
import kotlin.math.roundToInt

/**
 * Shared DRY Studio UI Building Blocks.
 * Used identically across Prompter Quick Settings, App Settings, Calibration, Library, Editor, and Dictation
 * so visual polish, test tags, and parameter bounds stay 100% consistent with zero duplicated boilerplate.
 */

@Composable
fun StudioSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
fun StudioLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun StudioSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    switchTestTag: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = labelColor)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
fun StudioAiSparkleIcon(
    contentDescription: String? = null,
    size: Dp = 15.dp,
    tint: Color = StudioPrimaryBlue,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = Icons.Default.AutoAwesome,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}

@Composable
fun StudioAiInfoBanner(
    descriptions: List<String>,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Surface(
        color = StudioPrimaryBlue.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, StudioPrimaryBlue.copy(alpha = 0.32f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            descriptions.forEach { desc ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    StudioAiSparkleIcon(
                        contentDescription = s.aiActiveBadge,
                        size = 14.dp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Reusable exact-number modal dialog for both Speed (18..260 px/s) and Countdown (1..15 s).
 */
@Composable
fun StudioExactNumberDialog(
    title: String,
    hint: String,
    initialValue: Int,
    maxDigits: Int = 3,
    inputTestTag: String = "exact_number_input",
    confirmTestTag: String = "exact_number_confirm",
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    val s = LocalStrings.current
    var textValue by remember(initialValue) { mutableStateOf(initialValue.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { raw -> textValue = raw.filter { it.isDigit() }.take(maxDigits) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTestTag)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    textValue.toIntOrNull()?.let(onApply)
                    onDismiss()
                },
                modifier = Modifier.testTag(confirmTestTag)
            ) {
                Text(s.apply)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

/**
 * Shared Speed Control (Label + [-][Numeric][+] + Slider) used identically in Prompter & Settings.
 */
@Composable
fun StudioSpeedControlBlock(
    speedPxPerSec: Float,
    onSpeedChange: (Float) -> Unit,
    onOpenExactDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${s.speedLabel}: ${speedPxPerSec.roundToInt()} px/s",
                style = MaterialTheme.typography.labelLarge
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onSpeedChange((speedPxPerSec - 5f).coerceIn(18f, 260f)) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = s.slower, modifier = Modifier.size(18.dp))
                }
                TextButton(onClick = onOpenExactDialog) {
                    Text(
                        text = "${speedPxPerSec.roundToInt()}",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = StudioPrimaryBlue
                    )
                }
                IconButton(
                    onClick = { onSpeedChange((speedPxPerSec + 5f).coerceIn(18f, 260f)) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = s.faster, modifier = Modifier.size(18.dp))
                }
            }
        }
        Slider(
            value = speedPxPerSec,
            onValueChange = onSpeedChange,
            valueRange = 18f..260f
        )
    }
}

/**
 * Shared Pre-Roll Countdown Control (ON/OFF switch + [-][Exact Seconds][+] + Quick Presets 3s/5s/7s/10s).
 * Eliminates the missing countdown control bug in both Prompter Quick Settings and App Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioCountdownControlBlock(
    enabled: Boolean,
    seconds: Int,
    onEnabledChange: (Boolean) -> Unit,
    onSecondsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    switchTestTag: String = "countdown_enabled_switch"
) {
    val s = LocalStrings.current
    var showExactDialog by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioSwitchRow(
                label = s.countdownToggleLabel,
                subtitle = if (enabled) "${s.countdownDurationLabel}: ${seconds}s" else s.countdownOffLabel,
                checked = enabled,
                onCheckedChange = onEnabledChange,
                switchTestTag = switchTestTag
            )

            if (enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.countdownDurationLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSecondsChange((seconds - 1).coerceIn(1, 15)) },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("countdown_minus_btn")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = s.slower, modifier = Modifier.size(18.dp))
                        }
                        TextButton(
                            onClick = { showExactDialog = true },
                            modifier = Modifier.testTag("countdown_exact_btn")
                        ) {
                            Text(
                                text = "${seconds}s",
                                fontFamily = JetBrainsMonoFontFamily,
                                color = StudioPrimaryBlue
                            )
                        }
                        IconButton(
                            onClick = { onSecondsChange((seconds + 1).coerceIn(1, 15)) },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("countdown_plus_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = s.faster, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(2, 3, 5, 7, 10).forEach { preset ->
                        FilterChip(
                            selected = seconds == preset,
                            onClick = { onSecondsChange(preset) },
                            label = { Text("${preset}s") },
                            modifier = Modifier.testTag("countdown_preset_${preset}s")
                        )
                    }
                }
            }
        }
    }

    if (showExactDialog) {
        StudioExactNumberDialog(
            title = s.enterCountdownTitle,
            hint = s.enterCountdownHint,
            initialValue = seconds,
            maxDigits = 2,
            inputTestTag = "exact_countdown_input",
            confirmTestTag = "exact_countdown_confirm",
            onDismiss = { showExactDialog = false },
            onApply = { entered -> onSecondsChange(entered.coerceIn(1, 15)) }
        )
    }
}

/**
 * Shared Progressive Ramp-Up Speed Card used identically in Prompter Quick Settings & App Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioRampSpeedCard(
    prefs: UserPreferences,
    onUpdateRamp: (enabled: Boolean?, mode: String?, stepPx: Float?, intervalSec: Int?, maxSpeedPx: Float?) -> Unit,
    switchTestTag: String = "ramp_speed_switch",
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioSwitchRow(
                label = s.rampSpeedTitle,
                subtitle = s.rampSpeedEnable,
                labelColor = StudioEmerald,
                checked = prefs.rampSpeedEnabled,
                onCheckedChange = { onUpdateRamp(it, null, null, null, null) },
                switchTestTag = switchTestTag
            )
            if (prefs.rampSpeedEnabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = prefs.rampMode == "auto",
                        onClick = { onUpdateRamp(null, "auto", null, null, null) },
                        label = { Text(s.rampModeAuto) }
                    )
                    FilterChip(
                        selected = prefs.rampMode == "manual",
                        onClick = { onUpdateRamp(null, "manual", null, null, null) },
                        label = { Text(s.rampModeManual) }
                    )
                }
                if (prefs.rampMode == "manual") {
                    StudioLabeledSlider(
                        label = "${s.rampStepLabel}: +${prefs.rampStepPxPerSec.roundToInt()} px/s",
                        value = prefs.rampStepPxPerSec,
                        range = 1f..30f,
                        onChange = { onUpdateRamp(null, null, it, null, null) }
                    )
                    StudioLabeledSlider(
                        label = "${s.rampIntervalLabel}: ${prefs.rampIntervalSec} s",
                        value = prefs.rampIntervalSec.toFloat(),
                        range = 3f..60f,
                        onChange = { onUpdateRamp(null, null, null, it.roundToInt(), null) }
                    )
                }
                StudioLabeledSlider(
                    label = "${s.rampMaxSpeedLabel}: ${prefs.rampMaxSpeedPxPerSec.roundToInt()} px/s",
                    value = prefs.rampMaxSpeedPxPerSec,
                    range = 40f..260f,
                    onChange = { onUpdateRamp(null, null, null, null, it) }
                )
            }
        }
    }
}

/**
 * Shared Reading Guide Line customization block (height, thickness, opacity, highlight band, 5 colors).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioGuideLineControls(
    prefs: UserPreferences,
    onGuideHeight: (Float) -> Unit,
    onGuideThickness: (Float) -> Unit,
    onGuideAlpha: (Float) -> Unit,
    onGuideBandStyle: (Boolean) -> Unit,
    onGuideColor: (String) -> Unit
) {
    val s = LocalStrings.current
    StudioLabeledSlider(
        label = "${s.guideHeight}: ${(prefs.guideHeightFraction * 100).roundToInt()}%",
        value = prefs.guideHeightFraction,
        range = 0.18f..0.55f,
        onChange = onGuideHeight
    )
    StudioLabeledSlider(
        label = "${s.guideThicknessLabel}: ${"%.1f".format(prefs.guideLineThicknessDp)} dp",
        value = prefs.guideLineThicknessDp,
        range = 1f..10f,
        onChange = onGuideThickness
    )
    StudioLabeledSlider(
        label = "${s.guideOpacityLabel}: ${(prefs.guideLineAlpha * 100).roundToInt()}%",
        value = prefs.guideLineAlpha,
        range = 0.25f..1.0f,
        onChange = onGuideAlpha
    )
    StudioSwitchRow(
        label = s.guideBandStyleLabel,
        checked = prefs.guideBandStyle,
        onCheckedChange = onGuideBandStyle
    )
    Text(s.guideColorLabel, style = MaterialTheme.typography.labelLarge)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            "crimson" to s.colorCrimson,
            "blue" to s.colorBlue,
            "emerald" to s.colorEmerald,
            "amber" to s.colorAmber,
            "white" to s.colorWhite
        ).forEach { (key, label) ->
            FilterChip(
                selected = prefs.guideLineColorKey == key,
                onClick = { onGuideColor(key) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(StudioFormatters.resolveGuideColor(key))
                    )
                },
                label = { Text(label) }
            )
        }
    }
}

/**
 * Shared Typography + Mirror controls used identically in Prompter Quick Settings and App Settings.
 */
@Composable
fun StudioTypographySliders(
    prefs: UserPreferences,
    onFontSize: (Float) -> Unit,
    onLineSpacing: (Float) -> Unit,
    onColumnWidth: (Float) -> Unit
) {
    val s = LocalStrings.current
    StudioLabeledSlider(
        label = "${s.fontSize}: ${prefs.fontSizeSp.roundToInt()} sp",
        value = prefs.fontSizeSp,
        range = 18f..68f,
        onChange = onFontSize
    )
    StudioLabeledSlider(
        label = "${s.lineSpacing}: ${"%.2f".format(prefs.lineSpacingMultiplier)}×",
        value = prefs.lineSpacingMultiplier,
        range = 1.15f..2.0f,
        onChange = onLineSpacing
    )
    StudioLabeledSlider(
        label = "${s.columnWidth}: ${(prefs.columnWidthFraction * 100).roundToInt()}%",
        value = prefs.columnWidthFraction,
        range = 0.50f..1.0f,
        onChange = onColumnWidth
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * Shared Experimental On-Device Eye-Gaze Scroll Control Card (ML Kit Face Detection + Iris).
 * Reused identically in App Settings and Prompter Quick Settings.
 */
@Composable
fun StudioEyeTrackingCard(
    prefs: UserPreferences,
    onToggleEnabled: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onPauseOnLookAwayChange: (Boolean) -> Unit,
    onShowHudChange: (Boolean) -> Unit,
    switchTestTag: String = "eye_tracking_switch",
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        border = BorderStroke(
            1.dp,
            if (prefs.eyeTrackingEnabled) StudioCyan.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = s.eyeTrackingTitle,
                            tint = StudioCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.eyeTrackingTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        color = StudioCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = s.eyeTrackingBadge,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Switch(
                    checked = prefs.eyeTrackingEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag(switchTestTag)
                )
            }

            Text(
                text = s.eyeTrackingSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (prefs.eyeTrackingEnabled) {
                StudioLabeledSlider(
                    label = "${s.eyeTrackingSensitivityLabel}: ${"%.1f".format(prefs.eyeTrackingSensitivity)}×",
                    value = prefs.eyeTrackingSensitivity,
                    range = 0.5f..2.0f,
                    onChange = onSensitivityChange
                )
                StudioSwitchRow(
                    label = s.eyeTrackingPauseAwayLabel,
                    subtitle = s.eyeTrackingPauseAwaySubtitle,
                    checked = prefs.eyeTrackingPauseOnLookAway,
                    onCheckedChange = onPauseOnLookAwayChange,
                    switchTestTag = "${switchTestTag}_pause_away"
                )
                StudioSwitchRow(
                    label = s.eyeTrackingShowHudLabel,
                    checked = prefs.eyeTrackingShowHud,
                    onCheckedChange = onShowHudChange,
                    switchTestTag = "${switchTestTag}_hud"
                )
            }
        }
    }
}
