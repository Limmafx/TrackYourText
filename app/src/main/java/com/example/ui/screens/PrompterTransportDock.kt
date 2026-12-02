package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.i18n.LocalStrings
import com.example.data.local.ScrollMode
import com.example.data.preferences.UserPreferences
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioRecRed
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.viewmodel.PrompterUiState
import com.example.ui.viewmodel.TransportState
import kotlin.math.roundToInt

/**
 * Samsung Galaxy Voice Recorder-inspired Bottom Transport Dock for PrompterScreen.
 * Includes Mode Switcher, Live Speed/Font Slider, Scrollable Utility Pills (with 1-tap Countdown toggle),
 * and Symmetric 3-Button Transport (Bookmark/Top | Hero Play/Pause | Stop).
 */
@Composable
fun PrompterTransportDock(
    state: PrompterUiState,
    prefs: UserPreferences,
    isSessionActive: Boolean,
    isRecordingArmed: Boolean,
    onSelectScrollMode: (ScrollMode) -> Unit,
    onAdjustSpeed: (Float) -> Unit,
    onSetExactSpeed: (Float) -> Unit,
    onOpenSpeedDialog: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onOpenQuickSettings: () -> Unit,
    onToggleCountdown: () -> Unit,
    onToggleRampSpeed: () -> Unit,
    onToggleCircularLoop: () -> Unit,
    onReturnToStart: () -> Unit,
    onToggleFind: () -> Unit,
    onToggleEyeTracking: () -> Unit,
    onToggleAudioRecording: () -> Unit,
    onJumpSection: (Int) -> Unit,
    onLeftTransportClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val adaptive = LocalAdaptiveLayout.current
    Surface(
        color = StudioSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, StudioOutline),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (adaptive.isTwoPaneSupported) 720.dp else 560.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // ROW 1: Equal 3-column Mode Switcher (Manual | Auto | Voice)
                Surface(
                    color = StudioBg,
                    border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SegmentedModeTab(
                            label = s.modeManual,
                            selected = state.scrollMode == ScrollMode.MANUAL,
                            onClick = { onSelectScrollMode(ScrollMode.MANUAL) },
                            tag = "mode_manual_btn",
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedModeTab(
                            label = s.modeAuto,
                            selected = state.scrollMode == ScrollMode.AUTO,
                            onClick = { onSelectScrollMode(ScrollMode.AUTO) },
                            tag = "mode_auto_btn",
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedModeTab(
                            label = s.modeVoice,
                            selected = state.scrollMode == ScrollMode.VOICE,
                            onClick = { onSelectScrollMode(ScrollMode.VOICE) },
                            tag = "mode_voice_btn",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // ROW 2: Live Speed Slider + [-][Numeric][+] (Auto) OR Font Size Slider
                if (state.scrollMode == ScrollMode.AUTO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { onAdjustSpeed(-5f) },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("transport_slower")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = s.slower, tint = StudioTextPrimary, modifier = Modifier.size(18.dp))
                        }
                        Slider(
                            value = state.speedPxPerSec,
                            onValueChange = onSetExactSpeed,
                            valueRange = 18f..260f,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onAdjustSpeed(5f) },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("transport_faster")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = s.faster, tint = StudioTextPrimary, modifier = Modifier.size(18.dp))
                        }
                        val eyeActive = prefs.eyeTrackingEnabled && state.eyeGaze.active
                        Surface(
                            color = StudioBg,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    eyeActive -> StudioCyan.copy(alpha = 0.75f)
                                    prefs.rampSpeedEnabled -> StudioEmerald.copy(alpha = 0.7f)
                                    else -> StudioPrimaryBlue.copy(alpha = 0.65f)
                                }
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clickable(onClick = onOpenSpeedDialog)
                                .testTag("speed_numeric_pill")
                        ) {
                            val displayLabel = when {
                                eyeActive -> "${state.effectiveSpeedPxPerSec.roundToInt()} px/s"
                                prefs.rampSpeedEnabled &&
                                    state.effectiveSpeedPxPerSec > state.speedPxPerSec + 0.5f ->
                                    "${state.speedPxPerSec.roundToInt()}→${state.effectiveSpeedPxPerSec.roundToInt()}"
                                else -> "${state.speedPxPerSec.roundToInt()} px/s"
                            }
                            Text(
                                text = displayLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    eyeActive -> StudioCyan
                                    prefs.rampSpeedEnabled -> StudioEmerald
                                    else -> StudioPrimaryBlue
                                },
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.TextFields, null, tint = StudioTextSecondary, modifier = Modifier.size(16.dp))
                        Slider(
                            value = prefs.fontSizeSp,
                            onValueChange = onFontSizeChange,
                            valueRange = 18f..68f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${prefs.fontSizeSp.roundToInt()}sp",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = StudioPrimaryBlue
                        )
                    }
                }

                // ROW 3: Horizontally scrollable utility pills — zero overlap on any phone width
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 1-tap Circular Endless Loop (∞)
                    item {
                        val loopLabel = if (prefs.circularLoopEnabled && state.loopCycleCount > 0) {
                            "${s.circularLoopLabel} ×${state.loopCycleCount + 1}"
                        } else {
                            s.circularLoopLabel
                        }
                        DockUtilityPill(
                            icon = Icons.Default.AllInclusive,
                            label = loopLabel,
                            active = prefs.circularLoopEnabled && state.loopSectionIndex == null,
                            activeColor = StudioCyan,
                            onClick = onToggleCircularLoop,
                            tag = "dock_circular_loop_pill"
                        )
                    }
                    // Always-available Return to Start button (even during active playback)
                    item {
                        DockUtilityPill(
                            icon = Icons.Default.Replay,
                            label = s.returnToStartBtn,
                            active = false,
                            activeColor = StudioPrimaryBlue,
                            onClick = onReturnToStart,
                            tag = "dock_return_start_pill"
                        )
                    }
                    // Word-style Find & Jump in Script
                    item {
                        DockUtilityPill(
                            icon = Icons.Default.Search,
                            label = s.findInScriptBtn,
                            active = state.isSearchOpen,
                            activeColor = StudioPrimaryBlue,
                            onClick = onToggleFind,
                            tag = "dock_find_script_pill"
                        )
                    }
                    item {
                        DockUtilityPill(
                            icon = Icons.Default.TextFields,
                            label = s.textSettingsBtn,
                            active = false,
                            activeColor = StudioPrimaryBlue,
                            onClick = onOpenQuickSettings,
                            tag = "dock_text_settings_pill"
                        )
                    }
                    // Instant 1-tap Countdown ON/OFF pill (shows configured seconds, e.g., 3s / OFF)
                    item {
                        DockUtilityPill(
                            icon = if (prefs.countdownEnabled) Icons.Default.Timer else Icons.Default.TimerOff,
                            label = if (prefs.countdownEnabled) "${prefs.countdownSeconds}s" else s.countdownOffLabel,
                            active = prefs.countdownEnabled,
                            activeColor = StudioPrimaryBlue,
                            onClick = onToggleCountdown,
                            tag = "dock_countdown_pill"
                        )
                    }
                    if (state.scrollMode == ScrollMode.AUTO) {
                        item {
                            val rampBadge = when {
                                !prefs.rampSpeedEnabled -> s.rampSpeedTitle
                                prefs.rampMode == "auto" -> "↗ ${s.rampModeAuto}"
                                else -> "↗ +${prefs.rampStepPxPerSec.roundToInt()}/${prefs.rampIntervalSec}s"
                            }
                            DockUtilityPill(
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                label = rampBadge,
                                active = prefs.rampSpeedEnabled,
                                activeColor = StudioEmerald,
                                onClick = onToggleRampSpeed,
                                tag = "dock_ramp_speed_pill"
                            )
                        }
                        item {
                            val gazeLabel = if (prefs.eyeTrackingEnabled && state.eyeGaze.active) {
                                "${s.eyeTrackingPill} ${"%.1f".format(state.eyeGaze.speedMultiplier)}×"
                            } else {
                                s.eyeTrackingPill
                            }
                            DockUtilityPill(
                                icon = if (prefs.eyeTrackingEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                label = gazeLabel,
                                active = prefs.eyeTrackingEnabled,
                                activeColor = StudioCyan,
                                onClick = onToggleEyeTracking,
                                tag = "dock_eye_tracking_pill"
                            )
                        }
                    }
                    item {
                        DockUtilityPill(
                            icon = if (state.audioRecordingEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                            label = if (state.audioRecordingEnabled) "${s.micRec} ON" else s.micRec,
                            active = state.audioRecordingEnabled,
                            activeColor = StudioRecRed,
                            onClick = onToggleAudioRecording,
                            tag = "toggle_audio_rec_chip"
                        )
                    }
                    if (state.scrollMode == ScrollMode.VOICE) {
                        item {
                            Surface(
                                color = StudioBg,
                                border = BorderStroke(1.dp, StudioOutline),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (state.voiceState.isListening) StudioEmerald else StudioTextSecondary)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (state.voiceState.isListening) s.listeningSpeech else s.voiceReady,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    if (state.parsed.sections.isNotEmpty()) {
                        item {
                            DockUtilityPill(
                                icon = Icons.Default.SkipPrevious,
                                label = s.prevMarker,
                                active = false,
                                activeColor = StudioPrimaryBlue,
                                onClick = { onJumpSection(-1) },
                                tag = "transport_prev_marker"
                            )
                        }
                        item {
                            DockUtilityPill(
                                icon = Icons.Default.SkipNext,
                                label = s.nextMarker,
                                active = false,
                                activeColor = StudioPrimaryBlue,
                                onClick = { onJumpSection(1) },
                                tag = "transport_next_marker"
                            )
                        }
                    }
                }

                // ROW 4: Samsung Galaxy Voice Recorder 3-Button Symmetric Transport
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SamsungSecondaryTransportButton(
                        icon = if (isSessionActive) Icons.Default.BookmarkAdd else Icons.Default.Replay,
                        label = if (isSessionActive) s.markBtn else s.topBtn,
                        tint = if (isSessionActive) StudioPrimaryBlue else StudioTextPrimary,
                        enabled = true,
                        onClick = onLeftTransportClick,
                        tag = "transport_left_action"
                    )

                    val heroColor = when {
                        state.transportState == TransportState.PLAYING -> StudioSurfaceElevated
                        isRecordingArmed -> StudioRecRed
                        else -> StudioPrimaryBlue
                    }
                    val heroBorder = when {
                        state.transportState == TransportState.PLAYING && isRecordingArmed -> StudioRecRed
                        state.transportState == TransportState.PLAYING -> StudioPrimaryBlue
                        else -> Color.Transparent
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(heroColor)
                                .then(
                                    if (heroBorder != Color.Transparent) {
                                        Modifier.border(2.5.dp, heroBorder, CircleShape)
                                    } else Modifier
                                )
                                .clickable(onClick = onPlayPauseClick)
                                .testTag("transport_play_pause")
                        ) {
                            Icon(
                                imageVector = if (state.transportState == TransportState.PLAYING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.transportState == TransportState.PLAYING) s.pause else s.play,
                                tint = if (state.transportState == TransportState.PLAYING) StudioTextPrimary else Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = if (state.transportState == TransportState.PLAYING) s.pause else s.play,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioTextSecondary,
                            maxLines = 1
                        )
                    }

                    SamsungSecondaryTransportButton(
                        icon = Icons.Default.Stop,
                        label = s.stop,
                        tint = if (isSessionActive) StudioRecRed else StudioTextSecondary,
                        enabled = isSessionActive && !state.isSavingSession,
                        onClick = onStopClick,
                        tag = "prompter_finish_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun DockUtilityPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = if (active) activeColor.copy(alpha = 0.16f) else StudioSurfaceVariant,
        border = BorderStroke(1.dp, if (active) activeColor.copy(alpha = 0.65f) else StudioOutline),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else StudioTextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SegmentedModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) StudioSurfaceElevated else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, StudioPrimaryBlue.copy(alpha = 0.65f)) else null,
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) StudioPrimaryBlue else StudioTextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SamsungSecondaryTransportButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.alpha(if (enabled) 1f else 0.36f)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(StudioSurfaceVariant)
                .border(1.dp, StudioOutline, CircleShape)
                .clickable(enabled = enabled, onClick = onClick)
                .testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextSecondary,
            maxLines = 1
        )
    }
}
