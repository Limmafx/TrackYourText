package com.example.ui.screens

import android.annotation.SuppressLint
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.EyeGazeCameraAnalyzer
import com.example.domain.EyeGazeTelemetry
import java.io.File
import java.util.concurrent.Executors

/**
 * Unified Front-Camera CameraX Controller for StudioPrompt.
 * Shares the single front camera cleanly across:
 * 1) Optional live camera Preview + dimmed backdrop,
 * 2) Optional HD MP4 VideoCapture,
 * 3) Optional on-device ML Kit Eye-Gaze ImageAnalysis (works both headless on OLED black
 *    and simultaneously alongside Preview/Video with automatic hardware fallback).
 */
@SuppressLint("MissingPermission")
@Composable
fun PrompterCameraOverlay(
    showPreview: Boolean,
    enableVideoCapture: Boolean,
    shouldRecordNow: Boolean,
    hasAudioPermission: Boolean,
    dimAlpha: Float,
    enableEyeTracking: Boolean = false,
    eyeSensitivity: Float = 1.0f,
    eyePauseOnLookAway: Boolean = true,
    eyeCalibrationSignal: Int = 0,
    onEyeTelemetry: (EyeGazeTelemetry) -> Unit = {},
    createOutputFile: () -> File,
    onRecordingStateChanged: (recording: Boolean, error: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val latestSensitivity by rememberUpdatedState(eyeSensitivity)
    val latestPauseAway by rememberUpdatedState(eyePauseOnLookAway)
    val latestOnTelemetry by rememberUpdatedState(onEyeTelemetry)

    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var gazeAnalyzerRef by remember { mutableStateOf<EyeGazeCameraAnalyzer?>(null) }

    LaunchedEffect(eyeCalibrationSignal) {
        if (eyeCalibrationSignal > 0) {
            gazeAnalyzerRef?.requestZeroCalibration()
        }
    }

    DisposableEffect(lifecycleOwner, showPreview, enableVideoCapture, enableEyeTracking) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = if (enableEyeTracking) Executors.newSingleThreadExecutor() else null
        var localAnalyzer: EyeGazeCameraAnalyzer? = null

        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val selector = when {
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    else -> null
                }
                if (selector == null) {
                    onRecordingStateChanged(false, "Camera hardware not available on this device")
                    return@runCatching
                }

                val preview = if (showPreview) {
                    Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                } else null

                val videoCapture = if (showPreview && enableVideoCapture) {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD))
                        .build()
                    VideoCapture.withOutput(recorder)
                } else null

                val imageAnalysis = if (enableEyeTracking && analysisExecutor != null) {
                    val analyzer = EyeGazeCameraAnalyzer(
                        sensitivityProvider = { latestSensitivity },
                        pauseOnLookAwayProvider = { latestPauseAway },
                        onTelemetry = { telemetry ->
                            mainExecutor.execute { latestOnTelemetry(telemetry) }
                        }
                    )
                    localAnalyzer = analyzer
                    gazeAnalyzerRef = analyzer

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(480, 360),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { it.setAnalyzer(analysisExecutor, analyzer) }
                } else {
                    gazeAnalyzerRef = null
                    null
                }

                cameraProvider.unbindAll()

                val useCases = listOfNotNull(preview, videoCapture, imageAnalysis).toTypedArray()
                if (useCases.isNotEmpty()) {
                    try {
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, *useCases)
                        videoCaptureRef = videoCapture
                    } catch (comboError: IllegalArgumentException) {
                        // Some devices cap simultaneous Preview + VideoCapture + ImageAnalysis at 2 streams:
                        // preserve VideoCapture & Preview cleanly without crashing.
                        if (preview != null && videoCapture != null && imageAnalysis != null) {
                            imageAnalysis.clearAnalyzer()
                            localAnalyzer?.close()
                            localAnalyzer = null
                            gazeAnalyzerRef = null
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                            videoCaptureRef = videoCapture
                            latestOnTelemetry(EyeGazeTelemetry(active = false))
                        } else {
                            throw comboError
                        }
                    }
                }
            }.onFailure { err ->
                onRecordingStateChanged(false, err.message ?: "Camera initialization failed")
            }
        }, mainExecutor)

        onDispose {
            runCatching { activeRecording?.stop() }
            activeRecording = null
            localAnalyzer?.close()
            gazeAnalyzerRef = null
            analysisExecutor?.shutdown()
            runCatching {
                val provider = cameraProviderFuture.get()
                provider.unbindAll()
            }
        }
    }

    LaunchedEffect(shouldRecordNow, enableVideoCapture, videoCaptureRef) {
        val vc = videoCaptureRef
        if (shouldRecordNow && enableVideoCapture && vc != null) {
            if (activeRecording == null) {
                runCatching {
                    val file = createOutputFile()
                    val outputOptions = FileOutputOptions.Builder(file).build()
                    var pending = vc.output.prepareRecording(context, outputOptions)
                    if (hasAudioPermission) {
                        pending = pending.withAudioEnabled()
                    }
                    activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                        when (event) {
                            is VideoRecordEvent.Start -> onRecordingStateChanged(true, null)
                            is VideoRecordEvent.Finalize -> {
                                val errMsg = if (event.hasError()) "Video recording error (${event.error})" else null
                                onRecordingStateChanged(false, errMsg)
                            }
                        }
                    }
                }.onFailure { err ->
                    onRecordingStateChanged(false, err.message ?: "Could not start video recording")
                }
            }
        } else {
            if (activeRecording != null) {
                runCatching { activeRecording?.stop() }
                activeRecording = null
            }
        }
    }

    if (showPreview) {
        Box(modifier = modifier.fillMaxSize()) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
            // Controllable dim scrim to keep teleprompter text crisp over live camera feed
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0.15f, 0.90f)))
            )
        }
    }
}
