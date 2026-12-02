package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.i18n.LocalStrings
import com.example.core.util.StudioFormatters
import com.example.data.local.PrompterThemeMode
import com.example.data.local.ScrollMode
import com.example.data.local.TrainingLevel
import com.example.data.local.VolumeKeyAction
import com.example.domain.EyeGazeTelemetry
import com.example.domain.GazeZone
import com.example.domain.ScriptBlock
import com.example.domain.ScriptSearchEngine
import com.example.domain.ScriptSearchMatch
import com.example.ui.components.StudioExactNumberDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledWarmWhite
import com.example.ui.theme.SoftDarkBg
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioRecRed
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.viewmodel.CameraMode
import com.example.ui.viewmodel.PrompterViewModel
import com.example.ui.viewmodel.TransportState
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class PrompterKeyEvent {
    VOLUME_UP,
    VOLUME_DOWN,
    SPACE,
    ESCAPE,
    ARROW_UP,
    ARROW_DOWN,
    SPEED_UP,
    SPEED_DOWN
}

@Composable
fun PrompterScreen(
    viewModel: PrompterViewModel,
    keyEvents: SharedFlow<PrompterKeyEvent>,
    onBack: () -> Unit,
    onOpenReport: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    val adaptive = LocalAdaptiveLayout.current
    val effectiveFontSizeSp = adaptive.resolvePrompterFontSizeSp(prefs.fontSizeSp, prefs.autoAdaptDisplay)
    val effectiveColumnFraction = adaptive.resolvePrompterColumnFraction(prefs.columnWidthFraction, prefs.autoAdaptDisplay)
    val effectiveGuideFraction = adaptive.resolvePrompterGuideFraction(prefs.guideHeightFraction, prefs.autoAdaptDisplay)
    val context = LocalContext.current
    val activity = context as? Activity
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val blockOffsets = remember { mutableStateMapOf<Int, Float>() }
    val blockTextLayouts = remember { mutableStateMapOf<Int, TextLayoutResult>() }
    var secondPassStartY by remember { mutableStateOf(0f) }
    var topPaddingPx by remember { mutableStateOf(0f) }
    var viewportHeightPx by remember { mutableStateOf(1200f) }
    var showSpeedInputDialog by remember { mutableStateOf(false) }
    val currentEffectiveSpeed by rememberUpdatedState(state.effectiveSpeedPxPerSec)
    val isCircularLoopActive = prefs.circularLoopEnabled &&
        state.loopSectionIndex == null &&
        state.parsed.blocks.isNotEmpty()
    val currentCircularLoopActive by rememberUpdatedState(isCircularLoopActive)
    val currentSecondPassStartY by rememberUpdatedState(secondPassStartY)
    val currentTopPaddingPx by rememberUpdatedState(topPaddingPx)

    fun performReturnToStart() {
        viewModel.resetToStart()
        coroutineScope.launch { scrollState.animateScrollTo(0) }
    }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingAudioAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCameraAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) pendingAudioAction?.invoke()
        pendingAudioAction = null
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPerm = results[Manifest.permission.CAMERA] == true || hasCameraPerm
        hasAudioPerm = results[Manifest.permission.RECORD_AUDIO] == true || hasAudioPerm
        if (hasCameraPerm) pendingCameraAction?.invoke()
        pendingCameraAction = null
    }

    fun requireAudioPermission(onGranted: () -> Unit) {
        if (hasAudioPerm) onGranted() else {
            pendingAudioAction = onGranted
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun requireCameraPermission(needAudioToo: Boolean, onGranted: () -> Unit) {
        if (hasCameraPerm && (!needAudioToo || hasAudioPerm)) {
            onGranted()
        } else {
            pendingCameraAction = onGranted
            val perms = if (needAudioToo) {
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            } else {
                arrayOf(Manifest.permission.CAMERA)
            }
            cameraPermLauncher.launch(perms)
        }
    }

    LaunchedEffect(prefs.eyeTrackingEnabled, hasCameraPerm) {
        if (prefs.eyeTrackingEnabled && !hasCameraPerm) {
            cameraPermLauncher.launch(arrayOf(Manifest.permission.CAMERA))
        }
    }

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    BackHandler { onBack() }

    LaunchedEffect(keyEvents, prefs.volumeKeyAction) {
        keyEvents.collect { ev ->
            when (ev) {
                PrompterKeyEvent.SPACE -> viewModel.onPlayPausePressed()
                PrompterKeyEvent.ESCAPE -> onBack()
                PrompterKeyEvent.SPEED_UP -> viewModel.adjustSpeed(10f)
                PrompterKeyEvent.SPEED_DOWN -> viewModel.adjustSpeed(-10f)
                PrompterKeyEvent.ARROW_UP -> coroutineScope.launch { scrollState.scrollBy(-120f) }
                PrompterKeyEvent.ARROW_DOWN -> coroutineScope.launch { scrollState.scrollBy(120f) }
                PrompterKeyEvent.VOLUME_UP -> when (prefs.volumeKeyAction) {
                    VolumeKeyAction.PLAY_PAUSE -> viewModel.onPlayPausePressed()
                    VolumeKeyAction.SPEED -> viewModel.adjustSpeed(12f)
                    VolumeKeyAction.OFF -> Unit
                }
                PrompterKeyEvent.VOLUME_DOWN -> when (prefs.volumeKeyAction) {
                    VolumeKeyAction.PLAY_PAUSE -> viewModel.onPlayPausePressed()
                    VolumeKeyAction.SPEED -> viewModel.adjustSpeed(-12f)
                    VolumeKeyAction.OFF -> Unit
                }
            }
        }
    }

    // 60+ FPS scroll choreography loop for Auto mode (respects live effectiveSpeedPxPerSec & seamless Circular Loop)
    LaunchedEffect(state.transportState, state.scrollMode, state.loopSectionIndex) {
        if (state.transportState == TransportState.PLAYING && state.scrollMode == ScrollMode.AUTO) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L && !scrollState.isScrollInProgress) {
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.08f)
                        scrollState.dispatchRawDelta(currentEffectiveSpeed * dtSec)

                        val loopSec = state.loopSectionIndex
                        if (loopSec != null) {
                            val sections = state.parsed.sections
                            val startY = sections.getOrNull(loopSec)?.blockIndex?.let { blockOffsets[it] } ?: 0f
                            val endY = sections.getOrNull(loopSec + 1)?.blockIndex?.let { blockOffsets[it] }
                                ?: scrollState.maxValue.toFloat()
                            if (scrollState.value >= endY - 24f && endY > startY + 40f) {
                                coroutineScope.launch { scrollState.scrollTo((startY - currentTopPaddingPx).toInt().coerceAtLeast(0)) }
                            }
                        } else if (currentCircularLoopActive) {
                            val firstBlockY = blockOffsets[0] ?: currentTopPaddingPx
                            val loopSpanPx = currentSecondPassStartY - firstBlockY
                            if (loopSpanPx > 120f) {
                                if (scrollState.value >= loopSpanPx) {
                                    val wrapped = ScriptSearchEngine.computeCircularWrapOffset(
                                        scrollY = scrollState.value.toFloat(),
                                        loopSpanPx = loopSpanPx
                                    )
                                    coroutineScope.launch { scrollState.scrollTo(wrapped.toInt()) }
                                    viewModel.incrementLoopCycle()
                                }
                                val fraction = ((scrollState.value % loopSpanPx.toInt().coerceAtLeast(1)).toFloat() / loopSpanPx).coerceIn(0f, 1f)
                                viewModel.updateActiveTokenProgress((fraction * state.parsed.tokens.size).toInt())
                            }
                        } else if (scrollState.maxValue > 0) {
                            val fraction = (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                            viewModel.updateActiveTokenProgress((fraction * state.parsed.tokens.size).toInt())
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    // Word-style Find: smoothly align the active match's exact line onto the Reading Guide Line
    LaunchedEffect(state.activeSearchMatchIndex, state.searchMatches) {
        val match = state.activeSearchMatch ?: return@LaunchedEffect
        val blockY = blockOffsets[match.blockIndex] ?: return@LaunchedEffect
        val layout = blockTextLayouts[match.blockIndex]
        val lineTopPx = if (layout != null && layout.layoutInput.text.isNotEmpty()) {
            val safeOffset = match.startCharInBlock.coerceIn(0, layout.layoutInput.text.length - 1)
            val lineIdx = layout.getLineForOffset(safeOffset)
            layout.getLineTop(lineIdx)
        } else 0f
        val targetScrollY = (blockY - topPaddingPx + lineTopPx).toInt().coerceAtLeast(0)
        scrollState.animateScrollTo(targetScrollY)
    }

    LaunchedEffect(state.activeTokenIndex, state.scrollMode, state.positionLost) {
        if (state.scrollMode == ScrollMode.VOICE && !state.positionLost && !scrollState.isScrollInProgress) {
            val blockIdx = state.parsed.tokens.getOrNull(state.activeTokenIndex)?.blockIndex
            val targetY = blockIdx?.let { blockOffsets[it] }
            if (targetY != null) {
                val guideOffset = viewportHeightPx * effectiveGuideFraction * 0.25f
                scrollState.animateScrollTo((targetY - guideOffset).toInt().coerceAtLeast(0))
            }
        }
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress && state.transportState == TransportState.PLAYING) {
            val fraction = if (scrollState.maxValue > 0) {
                (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
            } else 0f
            viewModel.onManualScrollOverride((fraction * state.parsed.tokens.size).toInt())
        }
    }

    val (bgColor, textColor, cueColor) = when (prefs.prompterTheme) {
        PrompterThemeMode.OLED_BLACK -> Triple(OledBlack, OledWarmWhite, StudioCyan)
        PrompterThemeMode.SOFT_DARK -> Triple(SoftDarkBg, StudioTextPrimary, StudioCyan)
        PrompterThemeMode.HIGH_LIGHT -> Triple(Color(0xFFFAFAFA), Color(0xFF111113), Color(0xFF1D6FE2))
    }

    val showCamera = state.cameraMode != CameraMode.OFF && hasCameraPerm
    val runEyeTracking = prefs.eyeTrackingEnabled && hasCameraPerm && state.scrollMode == ScrollMode.AUTO
    val isSessionActive = state.transportState == TransportState.PLAYING ||
        state.transportState == TransportState.PAUSED ||
        state.elapsedMs > 0L
    val isRecordingArmed = state.audioRecordingEnabled || state.cameraMode == CameraMode.VIDEO_RECORD

    fun toggleEyeTrackingWithPermission(enable: Boolean) {
        if (!enable) {
            viewModel.updateEyeTrackingSettings(enabled = false)
        } else {
            requireCameraPermission(needAudioToo = false) {
                if (state.scrollMode != ScrollMode.AUTO) {
                    viewModel.setScrollMode(ScrollMode.AUTO)
                }
                viewModel.updateEyeTrackingSettings(enabled = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (showCamera || runEyeTracking) {
            PrompterCameraOverlay(
                showPreview = showCamera,
                enableVideoCapture = state.cameraMode == CameraMode.VIDEO_RECORD,
                shouldRecordNow = state.cameraMode == CameraMode.VIDEO_RECORD &&
                    state.transportState == TransportState.PLAYING,
                hasAudioPermission = hasAudioPerm,
                dimAlpha = prefs.cameraOverlayDim,
                enableEyeTracking = runEyeTracking,
                eyeSensitivity = prefs.eyeTrackingSensitivity,
                eyePauseOnLookAway = prefs.eyeTrackingPauseOnLookAway,
                eyeCalibrationSignal = state.eyeCalibrationSignal,
                onEyeTelemetry = viewModel::onEyeGazeTelemetry,
                createOutputFile = viewModel::createVideoOutputFile,
                onRecordingStateChanged = viewModel::onVideoRecordingStateChanged
            )
        }

        // Main Teleprompter Text Viewport + Customizable Guide Line Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { viewModel.toggleControlsVisible() },
                        onDoubleTap = { viewModel.onPlayPausePressed() }
                    )
                }
        ) {
            val density = LocalDensity.current
            viewportHeightPx = with(density) { maxHeight.toPx() }
            val topPaddingDp = maxHeight * effectiveGuideFraction
            topPaddingPx = with(density) { topPaddingDp.toPx() }
            val bottomPaddingDp = maxHeight * (1f - effectiveGuideFraction) + 180.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = if (prefs.mirrorHorizontal) -1f else 1f,
                        scaleY = if (prefs.mirrorVertical) -1f else 1f
                    ),
                contentAlignment = Alignment.TopCenter
            ) {
                val matchesByBlock = remember(state.searchMatches) {
                    state.searchMatches.groupBy { it.blockIndex }
                }
                val isBroadcastClean = prefs.trainingLevel == TrainingLevel.BROADCAST
                val activeMatchIndex = state.activeSearchMatchIndex

                Column(
                    modifier = Modifier
                        .fillMaxWidth(effectiveColumnFraction)
                        .verticalScroll(scrollState)
                        .padding(top = topPaddingDp, bottom = bottomPaddingDp, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // Pass 1: Primary script blocks (tracked for offsets, text layout, and Word-style search highlights)
                    state.parsed.blocks.forEach { block ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    blockOffsets[block.index] = coords.positionInParent().y
                                }
                        ) {
                            PrompterScriptBlockView(
                                block = block,
                                isBroadcastClean = isBroadcastClean,
                                scrollMode = state.scrollMode,
                                activeTokenIndex = state.activeTokenIndex,
                                fontFamily = prefs.fontChoice.toFontFamily(),
                                effectiveFontSizeSp = effectiveFontSizeSp,
                                lineSpacingMultiplier = prefs.lineSpacingMultiplier,
                                textColor = textColor,
                                cueColor = cueColor,
                                blockMatches = matchesByBlock[block.index].orEmpty(),
                                activeMatchIndex = activeMatchIndex,
                                onTextLayout = { layout -> blockTextLayouts[block.index] = layout }
                            )
                        }
                    }

                    // Pass 2: Seamless circular endless repeat when ∞ mode is active
                    if (isCircularLoopActive) {
                        Surface(
                            color = StudioCyan.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .testTag("circular_loop_divider")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.circularLoopDivider,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StudioCyan
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    secondPassStartY = coords.positionInParent().y
                                },
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            state.parsed.blocks.forEach { block ->
                                PrompterScriptBlockView(
                                    block = block,
                                    isBroadcastClean = isBroadcastClean,
                                    scrollMode = state.scrollMode,
                                    activeTokenIndex = state.activeTokenIndex,
                                    fontFamily = prefs.fontChoice.toFontFamily(),
                                    effectiveFontSizeSp = effectiveFontSizeSp,
                                    lineSpacingMultiplier = prefs.lineSpacingMultiplier,
                                    textColor = textColor,
                                    cueColor = cueColor,
                                    blockMatches = matchesByBlock[block.index].orEmpty(),
                                    activeMatchIndex = activeMatchIndex,
                                    onTextLayout = null
                                )
                            }
                        }
                    }
                }
            }

            // Reading Guide Line & Highlight Band Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val guideY = size.height * effectiveGuideFraction
                val bandHalf = 42.dp.toPx()
                if (prefs.dimOutsideGuide && !showCamera) {
                    val maskColor = bgColor.copy(alpha = 0.66f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to maskColor,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = (guideY - bandHalf).coerceAtLeast(1f)
                        ),
                        size = size.copy(height = (guideY - bandHalf).coerceAtLeast(0f))
                    )
                    val bottomStart = (guideY + bandHalf * 2.2f).coerceAtMost(size.height)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to maskColor,
                            startY = bottomStart,
                            endY = size.height
                        ),
                        topLeft = Offset(0f, bottomStart),
                        size = size.copy(height = (size.height - bottomStart).coerceAtLeast(0f))
                    )
                }

                val baseGuideColor = StudioFormatters.resolveGuideColor(prefs.guideLineColorKey)
                val effectiveAlpha = if (prefs.trainingLevel == TrainingLevel.BROADCAST) {
                    (prefs.guideLineAlpha * 0.5f).coerceIn(0.15f, 1f)
                } else prefs.guideLineAlpha
                val guideColor = baseGuideColor.copy(alpha = effectiveAlpha)
                val strokePx = prefs.guideLineThicknessDp.dp.toPx()

                if (prefs.guideBandStyle) {
                    val bandHeight = (prefs.fontSizeSp * prefs.lineSpacingMultiplier * 1.15f).dp.toPx()
                        .coerceIn(36.dp.toPx(), 110.dp.toPx())
                    val bandTop = (guideY - bandHeight * 0.18f).coerceAtLeast(0f)
                    drawRect(
                        color = baseGuideColor.copy(alpha = (effectiveAlpha * 0.18f).coerceIn(0.06f, 0.28f)),
                        topLeft = Offset(0f, bandTop),
                        size = size.copy(height = bandHeight)
                    )
                    drawLine(guideColor, Offset(0f, bandTop), Offset(size.width, bandTop), strokePx)
                    drawLine(
                        guideColor.copy(alpha = effectiveAlpha * 0.6f),
                        Offset(0f, bandTop + bandHeight),
                        Offset(size.width, bandTop + bandHeight),
                        (strokePx * 0.65f).coerceAtLeast(1.dp.toPx())
                    )
                } else {
                    drawLine(guideColor, Offset(0f, guideY), Offset(size.width, guideY), strokePx)
                }

                val triSize = (8f + prefs.guideLineThicknessDp * 0.9f).dp.toPx()
                val leftTri = Path().apply {
                    moveTo(2.dp.toPx(), guideY - triSize)
                    lineTo(2.dp.toPx() + triSize, guideY)
                    lineTo(2.dp.toPx(), guideY + triSize)
                    close()
                }
                val rightTri = Path().apply {
                    moveTo(size.width - 2.dp.toPx(), guideY - triSize)
                    lineTo(size.width - 2.dp.toPx() - triSize, guideY)
                    lineTo(size.width - 2.dp.toPx(), guideY + triSize)
                    close()
                }
                drawPath(leftTri, color = guideColor)
                drawPath(rightTri, color = guideColor)
            }
        }

        // Interactive Countdown Overlay (Skip immediately OR Cancel)
        if (state.transportState == TransportState.COUNTDOWN) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.countdownRemaining.toString(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioPrimaryBlue
                    )
                    Text(
                        text = s.readyCountdownPrompt,
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioTextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = viewModel::onPlayPausePressed,
                            modifier = Modifier.testTag("countdown_cancel_button")
                        ) {
                            Text(s.cancel)
                        }
                        Button(
                            onClick = viewModel::skipCountdownAndStartNow,
                            modifier = Modifier.testTag("countdown_skip_now_button")
                        ) {
                            Text(s.skipCountdownNow)
                        }
                    }
                }
            }
        }

        // TOP UTILITY BAR
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            AnimatedVisibility(visible = state.controlsVisible, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = StudioBg.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("prompter_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StudioTextPrimary)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.script?.title.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = StudioFormatters.formatMmSs(state.elapsedMs),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = if (state.transportState == TransportState.PLAYING) StudioPrimaryBlue else StudioTextSecondary
                                )
                                if (state.liveAudio.isRecording || state.isVideoRecordingActive) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(StudioRecRed))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (state.isVideoRecordingActive) "REC MP4" else "REC WAV",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            color = StudioRecRed,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (isCircularLoopActive) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AllInclusive,
                                            contentDescription = s.circularLoopLabel,
                                            tint = StudioCyan,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        if (state.loopCycleCount > 0) {
                                            Spacer(Modifier.width(2.dp))
                                            Text(
                                                text = "×${state.loopCycleCount + 1}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = StudioCyan
                                            )
                                        }
                                    }
                                }
                                if (state.bookmarkCount > 0) {
                                    Text(
                                        text = "⚑ ${state.bookmarkCount}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = StudioCyan
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (state.isSearchOpen) viewModel.closeSearch() else viewModel.openSearch()
                            },
                            modifier = Modifier.testTag("top_find_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = s.findInScriptBtn,
                                tint = if (state.isSearchOpen) StudioPrimaryBlue else StudioTextSecondary
                            )
                        }

                        IconButton(
                            onClick = {
                                val next = when (state.cameraMode) {
                                    CameraMode.OFF -> CameraMode.PREVIEW
                                    CameraMode.PREVIEW -> CameraMode.VIDEO_RECORD
                                    CameraMode.VIDEO_RECORD -> CameraMode.OFF
                                }
                                if (next == CameraMode.OFF) {
                                    viewModel.setCameraMode(CameraMode.OFF)
                                } else {
                                    requireCameraPermission(needAudioToo = next == CameraMode.VIDEO_RECORD) {
                                        viewModel.setCameraMode(next)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("toggle_camera_chip")
                        ) {
                            Icon(
                                imageVector = if (state.cameraMode == CameraMode.OFF) Icons.Default.VideocamOff else Icons.Default.Videocam,
                                contentDescription = s.cameraVideo,
                                tint = when (state.cameraMode) {
                                    CameraMode.OFF -> StudioTextSecondary
                                    CameraMode.PREVIEW -> StudioPrimaryBlue
                                    CameraMode.VIDEO_RECORD -> StudioRecRed
                                }
                            )
                        }

                        IconButton(
                            onClick = { viewModel.updateTypography(mirrorH = !prefs.mirrorHorizontal) },
                            modifier = Modifier.testTag("toggle_mirror_h_chip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flip,
                                contentDescription = s.mirrorH,
                                tint = if (prefs.mirrorHorizontal) StudioPrimaryBlue else StudioTextSecondary
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setShowQuickSettings(true) },
                            modifier = Modifier.testTag("prompter_quick_settings_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = s.prompterSettings, tint = StudioTextPrimary)
                        }
                    }
                }
            }

            // Word-style Floating Find & Jump Bar
            AnimatedVisibility(
                visible = state.isSearchOpen,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                PrompterFindBar(
                    query = state.searchQuery,
                    activeMatchIndex = state.activeSearchMatchIndex,
                    totalMatches = state.searchMatches.size,
                    onQueryChange = viewModel::onSearchQueryChange,
                    onPrevMatch = { viewModel.stepSearchMatch(-1) },
                    onNextMatch = { viewModel.stepSearchMatch(1) },
                    onClose = viewModel::closeSearch
                )
            }

            if (state.controlsVisible && state.parsed.sections.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioBg.copy(alpha = 0.80f))
                ) {
                    item {
                        FilterChip(
                            selected = state.loopSectionIndex == null,
                            onClick = { viewModel.setLoopSection(null) },
                            label = { Text(s.allScript, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                    items(state.parsed.sections, key = { it.index }) { sec ->
                        FilterChip(
                            selected = state.loopSectionIndex == sec.index,
                            onClick = {
                                viewModel.setLoopSection(sec.index)
                                val y = blockOffsets[sec.blockIndex]?.toInt() ?: 0
                                coroutineScope.launch { scrollState.animateScrollTo(y) }
                            },
                            leadingIcon = if (state.loopSectionIndex == sec.index) {
                                { Icon(Icons.Default.Repeat, null, Modifier.size(14.dp)) }
                            } else null,
                            label = { Text(sec.title, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }
            }

            if (state.positionLost) {
                Surface(
                    color = Color(0xF02B1F12),
                    border = BorderStroke(1.dp, StudioRecRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, tint = StudioRecRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.positionLostBanner, style = MaterialTheme.typography.bodySmall, color = StudioTextPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = viewModel::returnToCurrentLineFromLost) {
                                Text(s.returnToLine, color = StudioPrimaryBlue)
                            }
                            TextButton(onClick = { viewModel.setScrollMode(ScrollMode.AUTO) }) {
                                Text(s.switchToAuto, color = StudioCyan)
                            }
                        }
                    }
                }
            }

            state.hardwareBannerMessage?.let { msg ->
                Surface(
                    color = Color(0xF03B181B),
                    border = BorderStroke(1.dp, StudioRecRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.weight(1f))
                        IconButton(onClick = viewModel::clearHardwareBanner, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = s.close, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        if (!state.controlsVisible && (state.liveAudio.isRecording || state.isVideoRecordingActive)) {
            Surface(
                color = StudioBg.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, StudioOutline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(StudioRecRed))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = StudioFormatters.formatMmSs(state.elapsedMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = StudioTextPrimary
                    )
                }
            }
        }

        // Experimental Live Eye-Gaze Telemetry HUD (right edge, outside reading column)
        if (runEyeTracking && prefs.eyeTrackingShowHud) {
            EyeGazeLiveHud(
                telemetry = state.eyeGaze,
                onCalibrateCenter = viewModel::triggerEyeGazeCalibration,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
            )
        }

        // BOTTOM TRANSPORT DOCK
        AnimatedVisibility(
            visible = state.controlsVisible,
            enter = slideInVertically(animationSpec = spring()) { it } + fadeIn(),
            exit = slideOutVertically(animationSpec = spring()) { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            PrompterTransportDock(
                state = state,
                prefs = prefs,
                isSessionActive = isSessionActive,
                isRecordingArmed = isRecordingArmed,
                onSelectScrollMode = { mode ->
                    if (mode == ScrollMode.VOICE) {
                        requireAudioPermission { viewModel.setScrollMode(ScrollMode.VOICE) }
                    } else {
                        viewModel.setScrollMode(mode)
                    }
                },
                onAdjustSpeed = viewModel::adjustSpeed,
                onSetExactSpeed = viewModel::setExactSpeed,
                onOpenSpeedDialog = { showSpeedInputDialog = true },
                onFontSizeChange = { viewModel.updateTypography(fontSizeSp = it) },
                onOpenQuickSettings = { viewModel.setShowQuickSettings(true) },
                onToggleCountdown = { viewModel.updateTypography(countdownEnabled = !prefs.countdownEnabled) },
                onToggleRampSpeed = { viewModel.updateRampSettings(enabled = !prefs.rampSpeedEnabled) },
                onToggleCircularLoop = { viewModel.setCircularLoopEnabled(!prefs.circularLoopEnabled) },
                onReturnToStart = ::performReturnToStart,
                onToggleFind = {
                    if (state.isSearchOpen) viewModel.closeSearch() else viewModel.openSearch()
                },
                onToggleEyeTracking = { toggleEyeTrackingWithPermission(!prefs.eyeTrackingEnabled) },
                onToggleAudioRecording = {
                    if (state.audioRecordingEnabled) {
                        viewModel.setAudioRecordingEnabled(false)
                    } else {
                        requireAudioPermission { viewModel.setAudioRecordingEnabled(true) }
                    }
                },
                onJumpSection = { delta ->
                    viewModel.jumpToSection(delta)?.let { bIdx ->
                        val y = ((blockOffsets[bIdx] ?: 0f) - topPaddingPx).toInt().coerceAtLeast(0)
                        coroutineScope.launch { scrollState.animateScrollTo(y) }
                    }
                },
                onLeftTransportClick = {
                    if (isSessionActive) {
                        viewModel.dropManualBookmark(s.markBtn)
                    } else {
                        performReturnToStart()
                    }
                },
                onPlayPauseClick = viewModel::onPlayPausePressed,
                onStopClick = { viewModel.finishSessionAndSave(onOpenReport) }
            )
        }
    }

    if (state.showQuickSettings) {
        PrompterQuickSettingsSheet(
            state = state,
            prefs = prefs,
            viewModel = viewModel,
            onOpenExactSpeedDialog = { showSpeedInputDialog = true },
            onToggleEyeTracking = ::toggleEyeTrackingWithPermission,
            onDismiss = { viewModel.setShowQuickSettings(false) }
        )
    }

    if (showSpeedInputDialog) {
        StudioExactNumberDialog(
            title = s.enterSpeedTitle,
            hint = s.enterSpeedHint,
            initialValue = state.speedPxPerSec.roundToInt(),
            maxDigits = 3,
            inputTestTag = "exact_speed_text_input",
            confirmTestTag = "exact_speed_confirm_button",
            onDismiss = { showSpeedInputDialog = false },
            onApply = { entered -> viewModel.setExactSpeed(entered.toFloat()) }
        )
    }
}

/**
 * Compact studio HUD showing real-time vertical eye-gaze position, live speed multiplier,
 * and 1-tap Zero/Center gaze calibration while looking directly at the reading guide line.
 */
@Composable
private fun EyeGazeLiveHud(
    telemetry: EyeGazeTelemetry,
    onCalibrateCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val zoneColor = when (telemetry.zone) {
        GazeZone.FASTER_DOWN -> StudioEmerald
        GazeZone.STEADY_CENTER -> StudioCyan
        GazeZone.SLOWER_UP -> StudioAmber
        GazeZone.LOOKING_AWAY -> StudioRecRed
        GazeZone.SEARCHING -> StudioTextSecondary
    }
    val zoneLabel = when (telemetry.zone) {
        GazeZone.FASTER_DOWN -> s.eyeZoneFaster
        GazeZone.STEADY_CENTER -> s.eyeZoneSteady
        GazeZone.SLOWER_UP -> s.eyeZoneSlower
        GazeZone.LOOKING_AWAY -> s.eyeZoneAway
        GazeZone.SEARCHING -> s.eyeZoneSearching
    }
    val multText = if (telemetry.zone == GazeZone.LOOKING_AWAY) {
        "0.0×"
    } else {
        "${"%.1f".format(telemetry.speedMultiplier)}×"
    }

    Surface(
        color = StudioBg.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, zoneColor.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.testTag("eye_gaze_live_hud")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = multText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = zoneColor
            )

            // Vertical gaze meter bar (-1 = up/slower, 0 = center deadzone, +1 = down/faster)
            Canvas(
                modifier = Modifier
                    .width(22.dp)
                    .height(84.dp)
            ) {
                val cx = size.width * 0.5f
                val trackTop = 8.dp.toPx()
                val trackBottom = size.height - 8.dp.toPx()
                val trackH = (trackBottom - trackTop).coerceAtLeast(1f)

                drawLine(
                    color = StudioOutline,
                    start = Offset(cx, trackTop),
                    end = Offset(cx, trackBottom),
                    strokeWidth = 3.dp.toPx()
                )
                // Center neutral deadzone tick
                val midY = trackTop + trackH * 0.5f
                drawLine(
                    color = StudioCyan.copy(alpha = 0.55f),
                    start = Offset(cx - 7.dp.toPx(), midY),
                    end = Offset(cx + 7.dp.toPx(), midY),
                    strokeWidth = 2.dp.toPx()
                )
                // Live moving gaze dot
                val norm01 = ((telemetry.verticalGazeNorm.coerceIn(-1f, 1f) + 1f) * 0.5f)
                val dotY = trackTop + norm01 * trackH
                drawCircle(
                    color = zoneColor.copy(alpha = 0.25f),
                    radius = 9.dp.toPx(),
                    center = Offset(cx, dotY)
                )
                drawCircle(
                    color = zoneColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(cx, dotY)
                )
            }

            Text(
                text = zoneLabel,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = StudioTextPrimary,
                maxLines = 1
            )

            Surface(
                color = if (telemetry.isCalibrated) StudioEmerald.copy(alpha = 0.16f) else StudioPrimaryBlue.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    if (telemetry.isCalibrated) StudioEmerald.copy(alpha = 0.55f) else StudioPrimaryBlue.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(8.dp),
                onClick = onCalibrateCenter,
                modifier = Modifier.testTag("eye_gaze_calibrate_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = s.eyeTrackingCalibrate,
                        tint = if (telemetry.isCalibrated) StudioEmerald else StudioPrimaryBlue,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (telemetry.isCalibrated) s.eyeTrackingCalibrated else s.eyeTrackingCalibrate,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = StudioTextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
