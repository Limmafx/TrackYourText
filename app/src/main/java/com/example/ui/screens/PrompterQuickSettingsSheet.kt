package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.data.local.DisplayProfilePreset
import com.example.data.local.PrompterThemeMode
import com.example.data.local.TrainingLevel
import com.example.data.preferences.UserPreferences
import com.example.ui.components.StudioCountdownControlBlock
import com.example.ui.components.StudioEyeTrackingCard
import com.example.ui.components.StudioGuideLineControls
import com.example.ui.components.StudioLabeledSlider
import com.example.ui.components.StudioRampSpeedCard
import com.example.ui.components.StudioSpeedControlBlock
import com.example.ui.components.StudioSwitchRow
import com.example.ui.components.StudioTypographySliders
import com.example.ui.theme.PrompterFontChoice
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.viewmodel.CameraMode
import com.example.ui.viewmodel.PrompterUiState
import com.example.ui.viewmodel.PrompterViewModel
import kotlin.math.roundToInt

/**
 * Modular Quick Settings BottomSheet for PrompterScreen.
 * Reuses StudioCommonControls so every slider, ramp-up block, guide-line style,
 * and countdown toggle stays 100% consistent with App Settings with zero duplication.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrompterQuickSettingsSheet(
    state: PrompterUiState,
    prefs: UserPreferences,
    viewModel: PrompterViewModel,
    onOpenExactSpeedDialog: () -> Unit,
    onToggleEyeTracking: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(s.prompterSettings, style = MaterialTheme.typography.titleLarge)

            // 1. Pre-Roll Countdown Toggle & Duration (ON/OFF + +/- + Exact Number + Presets)
            StudioCountdownControlBlock(
                enabled = prefs.countdownEnabled,
                seconds = prefs.countdownSeconds,
                onEnabledChange = { viewModel.updateTypography(countdownEnabled = it) },
                onSecondsChange = { viewModel.updateTypography(countdownSec = it) },
                switchTestTag = "prompter_countdown_switch"
            )

            // 2. Live Speed Control (+/- + Exact Number + Slider)
            StudioSpeedControlBlock(
                speedPxPerSec = state.speedPxPerSec,
                onSpeedChange = viewModel::setExactSpeed,
                onOpenExactDialog = onOpenExactSpeedDialog
            )

            // 3. Progressive / Ramp-Up Speed Card
            StudioRampSpeedCard(
                prefs = prefs,
                onUpdateRamp = { enabled, mode, stepPx, intervalSec, maxSpeedPx ->
                    viewModel.updateRampSettings(
                        enabled = enabled,
                        mode = mode,
                        stepPxPerSec = stepPx,
                        intervalSec = intervalSec,
                        maxSpeedPxPerSec = maxSpeedPx
                    )
                },
                switchTestTag = "prompter_ramp_speed_switch"
            )

            // 3a. Circular Endless Text Loop (∞)
            StudioSwitchRow(
                label = s.circularLoopLabel,
                subtitle = s.circularLoopSubtitle,
                checked = prefs.circularLoopEnabled,
                onCheckedChange = viewModel::setCircularLoopEnabled,
                switchTestTag = "prompter_circular_loop_switch"
            )

            // 3b. Experimental On-Device Eye-Gaze Scroll Control (ML Kit)
            StudioEyeTrackingCard(
                prefs = prefs,
                onToggleEnabled = onToggleEyeTracking,
                onSensitivityChange = { viewModel.updateEyeTrackingSettings(sensitivity = it) },
                onPauseOnLookAwayChange = { viewModel.updateEyeTrackingSettings(pauseOnLookAway = it) },
                onShowHudChange = { viewModel.updateEyeTrackingSettings(showHud = it) },
                switchTestTag = "prompter_eye_tracking_switch"
            )

            // 4. Typography Sliders
            StudioTypographySliders(
                prefs = prefs,
                onFontSize = { viewModel.updateTypography(fontSizeSp = it) },
                onLineSpacing = { viewModel.updateTypography(lineSpacing = it) },
                onColumnWidth = { viewModel.updateTypography(columnWidth = it) }
            )

            // 5. Reading Guide Line Customization
            StudioGuideLineControls(
                prefs = prefs,
                onGuideHeight = { viewModel.updateTypography(guideHeight = it) },
                onGuideThickness = { viewModel.updateTypography(guideThicknessDp = it) },
                onGuideAlpha = { viewModel.updateTypography(guideAlpha = it) },
                onGuideBandStyle = { viewModel.updateTypography(guideBandStyle = it) },
                onGuideColor = { viewModel.updateTypography(guideColorKey = it) }
            )

            if (state.cameraMode != CameraMode.OFF) {
                StudioLabeledSlider(
                    label = "${s.cameraDim}: ${(prefs.cameraOverlayDim * 100).roundToInt()}%",
                    value = prefs.cameraOverlayDim,
                    range = 0.15f..0.88f,
                    onChange = { viewModel.updateTypography(cameraDim = it) }
                )
            }

            HorizontalDivider(color = StudioOutline)

            Text(s.fontChoice, style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrompterFontChoice.entries.forEach { font ->
                    FilterChip(
                        selected = prefs.fontChoice == font,
                        onClick = { viewModel.updateTypography(fontChoice = font) },
                        label = { Text(font.label) }
                    )
                }
            }

            Text(s.prompterTheme, style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    PrompterThemeMode.OLED_BLACK to s.themeOled,
                    PrompterThemeMode.SOFT_DARK to s.themeSoftDark,
                    PrompterThemeMode.HIGH_LIGHT to s.themeHighLight
                ).forEach { (theme, label) ->
                    FilterChip(
                        selected = prefs.prompterTheme == theme,
                        onClick = { viewModel.updatePrompterTheme(theme) },
                        label = { Text(label) }
                    )
                }
            }

            Text("Profiles", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    DisplayProfilePreset.HANDHELD to s.profileHandheld,
                    DisplayProfilePreset.TRIPOD_2M to s.profileTripod,
                    DisplayProfilePreset.TABLET to s.profileTablet,
                    DisplayProfilePreset.GLASS_RIG to s.profileGlass
                ).forEach { (preset, label) ->
                    FilterChip(
                        selected = prefs.displayProfile == preset,
                        onClick = { viewModel.applyProfile(preset) },
                        label = { Text(label) }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TrainingLevel.FREE to s.levelFree,
                    TrainingLevel.RHYTHM to s.levelRhythm,
                    TrainingLevel.TIMING to s.levelTiming,
                    TrainingLevel.BROADCAST to s.levelBroadcast
                ).forEach { (lvl, label) ->
                    FilterChip(
                        selected = prefs.trainingLevel == lvl,
                        onClick = { viewModel.updateTrainingLevel(lvl) },
                        label = { Text(label) }
                    )
                }
            }

            StudioSwitchRow(
                label = s.autoAdaptDisplayTitle,
                subtitle = s.autoAdaptDisplaySubtitle,
                checked = prefs.autoAdaptDisplay,
                onCheckedChange = { viewModel.updateTypography(autoAdaptDisplay = it) },
                switchTestTag = "prompter_auto_adapt_switch"
            )
            StudioSwitchRow(
                label = s.dimOutsideGuide,
                checked = prefs.dimOutsideGuide,
                onCheckedChange = { viewModel.updateTypography(dimOutsideGuide = it) }
            )
            StudioSwitchRow(
                label = s.mirrorH,
                checked = prefs.mirrorHorizontal,
                onCheckedChange = { viewModel.updateTypography(mirrorH = it) }
            )
            StudioSwitchRow(
                label = s.mirrorV,
                checked = prefs.mirrorVertical,
                onCheckedChange = { viewModel.updateTypography(mirrorV = it) }
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
