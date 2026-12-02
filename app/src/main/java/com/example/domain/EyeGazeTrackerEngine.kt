package com.example.domain

import android.graphics.PointF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GazeZone {
    SEARCHING,
    LOOKING_AWAY,
    SLOWER_UP,
    STEADY_CENTER,
    FASTER_DOWN
}

data class EyeGazeTelemetry(
    val active: Boolean = false,
    val faceDetected: Boolean = false,
    /** Normalized vertical gaze: -1f = high above guide, 0f = centered on guide, +1f = low below guide. */
    val verticalGazeNorm: Float = 0f,
    /** Scroll speed multiplier applied to base/ramp speed (0f = paused, 0.22..2.25x = adaptive). */
    val speedMultiplier: Float = 1f,
    val zone: GazeZone = GazeZone.SEARCHING,
    val isCalibrated: Boolean = false,
    val eyesOpenProbability: Float = 1f,
    val irisTracked: Boolean = false
)

/**
 * Pure, deterministic computer-vision and gaze-mapping math for experimental eye-gaze teleprompter control.
 * Combines Google ML Kit eye contours + 3D head pitch with dark-pupil luminance centroid estimation.
 */
object EyeGazeMath {

    private const val DEADZONE = 0.13f

    /**
     * Estimates vertical pupil/iris offset inside a cropped grayscale eye patch.
     * Returns normalized value in [-1f, +1f] where negative = looking up, positive = looking down,
     * or null when patch contrast/dimensions are insufficient.
     */
    fun estimateDarkPupilVerticalOffset(
        lumaGrid: ByteArray,
        gridW: Int,
        gridH: Int
    ): Float? {
        if (gridW < 6 || gridH < 4 || lumaGrid.size < gridW * gridH) return null

        // Focus on inner aperture to avoid eyelashes on top edge and lower eyelid border
        val xStart = (gridW * 0.15f).toInt().coerceIn(0, gridW - 1)
        val xEnd = (gridW * 0.85f).toInt().coerceIn(xStart + 1, gridW)
        val yStart = (gridH * 0.15f).toInt().coerceIn(0, gridH - 1)
        val yEnd = (gridH * 0.85f).toInt().coerceIn(yStart + 1, gridH)

        var minLuma = 255
        var sumLuma = 0L
        var pixelCount = 0
        for (y in yStart until yEnd) {
            val rowOffset = y * gridW
            for (x in xStart until xEnd) {
                val v = lumaGrid[rowOffset + x].toInt() and 0xFF
                if (v < minLuma) minLuma = v
                sumLuma += v
                pixelCount++
            }
        }
        if (pixelCount <= 0) return null
        val meanLuma = sumLuma.toFloat() / pixelCount.toFloat()
        if (meanLuma - minLuma < 8f) return null

        val darkThreshold = minLuma + (meanLuma - minLuma) * 0.44f
        var weightedY = 0f
        var totalWeight = 0f
        for (y in yStart until yEnd) {
            val rowOffset = y * gridW
            for (x in xStart until xEnd) {
                val v = (lumaGrid[rowOffset + x].toInt() and 0xFF).toFloat()
                if (v <= darkThreshold) {
                    val weight = (darkThreshold - v) + 1f
                    weightedY += y * weight
                    totalWeight += weight
                }
            }
        }
        if (totalWeight <= 0f) return null

        val centroidY = weightedY / totalWeight
        val centerY = (yStart + (yEnd - 1)) * 0.5f
        val halfH = ((yEnd - yStart) * 0.5f).coerceAtLeast(1f)
        // Amplify subtle iris displacement inside narrow eye aperture
        return (((centroidY - centerY) / halfH) * 1.45f).coerceIn(-1f, 1f)
    }

    /**
     * Fuses vertical iris centroid offset with 3D head pitch angle from ML Kit.
     * ML Kit headEulerAngleX: positive = head tilted UP, negative = head tilted DOWN.
     * Output: negative = looking UP (above reading guide), positive = looking DOWN (below guide).
     */
    fun fuseVerticalGaze(irisOffsetY: Float?, headPitchDeg: Float): Float {
        val headDownNorm = (-headPitchDeg / 18f).coerceIn(-1f, 1f)
        return if (irisOffsetY != null) {
            (irisOffsetY.coerceIn(-1f, 1f) * 0.56f + headDownNorm * 0.44f).coerceIn(-1f, 1f)
        } else {
            headDownNorm
        }
    }

    /**
     * Maps calibrated vertical gaze offset [-1..+1] into a smooth teleprompter scroll speed multiplier.
     * - Neutral deadzone around the reading guide line => 1.0x steady speed (prevents micro-jitter).
     * - Looking below guide line (+gaze) => accelerates smoothly up to 2.25x to catch up with reader.
     * - Looking above guide line (-gaze) => slows smoothly down to 0.22x to wait for reader.
     * - Face lost / sustained looking away => 0.0x pause if [pauseOnLookAway] is enabled.
     */
    fun computeSpeedMultiplier(
        calibratedGazeY: Float,
        sensitivity: Float,
        faceDetected: Boolean,
        isLookingAway: Boolean,
        pauseOnLookAway: Boolean
    ): Pair<Float, GazeZone> {
        if (!faceDetected) {
            return if (pauseOnLookAway) 0f to GazeZone.LOOKING_AWAY else 1f to GazeZone.SEARCHING
        }
        if (isLookingAway) {
            return if (pauseOnLookAway) 0f to GazeZone.LOOKING_AWAY else 1f to GazeZone.STEADY_CENTER
        }

        val clampedGaze = calibratedGazeY.coerceIn(-1f, 1f)
        if (abs(clampedGaze) <= DEADZONE) {
            return 1f to GazeZone.STEADY_CENTER
        }

        val excess = ((abs(clampedGaze) - DEADZONE) / (1f - DEADZONE)).coerceIn(0f, 1f)
        val scaled = (excess * sensitivity.coerceIn(0.5f, 2.0f)).coerceIn(0f, 1.45f)

        return if (clampedGaze > DEADZONE) {
            val mult = (1f + scaled * 0.90f).coerceIn(1f, 2.25f)
            mult to GazeZone.FASTER_DOWN
        } else {
            val mult = (1f - scaled * 0.72f).coerceIn(0.22f, 1f)
            mult to GazeZone.SLOWER_UP
        }
    }
}

/**
 * Real-time CameraX ImageAnalysis.Analyzer backed by pre-trained on-device Google ML Kit Face Detection.
 * Zero custom model training required; 100% offline.
 */
class EyeGazeCameraAnalyzer(
    private val sensitivityProvider: () -> Float,
    private val pauseOnLookAwayProvider: () -> Boolean,
    private val onTelemetry: (EyeGazeTelemetry) -> Unit
) : ImageAnalysis.Analyzer {

    private val detector: FaceDetector? = runCatching {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.18f)
                .enableTracking()
                .build()
        )
    }.getOrNull()

    @Volatile
    private var baselineGazeY: Float = 0f

    @Volatile
    private var hasUserCalibration: Boolean = false

    @Volatile
    private var lastRawGazeY: Float = 0f

    @Volatile
    private var pendingCalibrationRequest: Boolean = false

    private var smoothedGazeY: Float = 0f
    private var smoothedMultiplier: Float = 1f
    private var consecutiveAwayFrames: Int = 0
    private var consecutiveMissingFrames: Int = 0
    private var isClosed: Boolean = false

    fun requestZeroCalibration() {
        pendingCalibrationRequest = true
    }

    fun resetCalibration() {
        baselineGazeY = 0f
        hasUserCalibration = false
        pendingCalibrationRequest = false
    }

    fun close() {
        isClosed = true
        runCatching { detector?.close() }
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed) {
            imageProxy.close()
            return
        }
        val activeDetector = detector
        val mediaImage = imageProxy.image
        if (activeDetector == null || mediaImage == null) {
            imageProxy.close()
            return
        }
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)

        activeDetector.process(inputImage)
            .addOnSuccessListener { faces ->
                if (!isClosed) {
                    processDetectedFaces(faces, imageProxy, rotationDegrees)
                }
            }
            .addOnFailureListener {
                // Keep previous telemetry smoothly on transient frame errors
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun processDetectedFaces(
        faces: List<Face>,
        imageProxy: ImageProxy,
        rotationDegrees: Int
    ) {
        val primaryFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        val pauseAway = pauseOnLookAwayProvider()
        val sensitivity = sensitivityProvider()

        if (primaryFace == null) {
            consecutiveMissingFrames++
            val consideredLost = consecutiveMissingFrames >= 7
            val (targetMult, zone) = EyeGazeMath.computeSpeedMultiplier(
                calibratedGazeY = smoothedGazeY,
                sensitivity = sensitivity,
                faceDetected = !consideredLost,
                isLookingAway = false,
                pauseOnLookAway = pauseAway
            )
            smoothedMultiplier = smoothedMultiplier * 0.72f + targetMult * 0.28f
            onTelemetry(
                EyeGazeTelemetry(
                    active = true,
                    faceDetected = false,
                    verticalGazeNorm = smoothedGazeY,
                    speedMultiplier = if (consideredLost && pauseAway) 0f else smoothedMultiplier,
                    zone = if (consideredLost) zone else GazeZone.SEARCHING,
                    isCalibrated = hasUserCalibration,
                    eyesOpenProbability = 0f,
                    irisTracked = false
                )
            )
            return
        }

        consecutiveMissingFrames = 0

        val leftOpen = primaryFace.leftEyeOpenProbability ?: 1f
        val rightOpen = primaryFace.rightEyeOpenProbability ?: 1f
        val avgEyesOpen = (leftOpen + rightOpen) * 0.5f
        val headYaw = abs(primaryFace.headEulerAngleY)

        // Require ~8 consecutive frames (~0.6s) before treating closed eyes or head turn as "looking away"
        // so normal human blinks (120-200ms) never interrupt reading.
        val frameLooksAway = avgEyesOpen < 0.24f || headYaw > 32f
        if (frameLooksAway) {
            consecutiveAwayFrames++
        } else {
            consecutiveAwayFrames = 0
        }
        val isLookingAway = consecutiveAwayFrames >= 8

        val irisOffset = extractCombinedIrisOffsetY(primaryFace, imageProxy, rotationDegrees)
        val rawGaze = EyeGazeMath.fuseVerticalGaze(
            irisOffsetY = irisOffset,
            headPitchDeg = primaryFace.headEulerAngleX
        )
        lastRawGazeY = rawGaze

        if (pendingCalibrationRequest) {
            baselineGazeY = rawGaze
            hasUserCalibration = true
            pendingCalibrationRequest = false
        }

        val calibratedGaze = (rawGaze - baselineGazeY).coerceIn(-1f, 1f)
        // Exponential moving average filters micro-saccades while staying responsive (~150ms lag)
        smoothedGazeY = smoothedGazeY * 0.74f + calibratedGaze * 0.26f

        val (targetMult, zone) = EyeGazeMath.computeSpeedMultiplier(
            calibratedGazeY = smoothedGazeY,
            sensitivity = sensitivity,
            faceDetected = true,
            isLookingAway = isLookingAway,
            pauseOnLookAway = pauseAway
        )
        smoothedMultiplier = if (zone == GazeZone.LOOKING_AWAY) {
            smoothedMultiplier * 0.55f
        } else {
            smoothedMultiplier * 0.76f + targetMult * 0.24f
        }

        onTelemetry(
            EyeGazeTelemetry(
                active = true,
                faceDetected = true,
                verticalGazeNorm = smoothedGazeY,
                speedMultiplier = if (zone == GazeZone.LOOKING_AWAY && smoothedMultiplier < 0.08f) 0f else smoothedMultiplier,
                zone = zone,
                isCalibrated = hasUserCalibration,
                eyesOpenProbability = avgEyesOpen,
                irisTracked = irisOffset != null
            )
        )
    }

    private fun extractCombinedIrisOffsetY(
        face: Face,
        imageProxy: ImageProxy,
        rotationDegrees: Int
    ): Float? {
        val leftEyePoints = face.getContour(FaceContour.LEFT_EYE)?.points.orEmpty()
        val rightEyePoints = face.getContour(FaceContour.RIGHT_EYE)?.points.orEmpty()
        if (leftEyePoints.isEmpty() && rightEyePoints.isEmpty()) return null

        val yPlane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = yPlane.buffer
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride
        val rawW = imageProxy.width
        val rawH = imageProxy.height

        val leftOffset = sampleEyeContourOffsetY(leftEyePoints, buffer, rawW, rawH, rowStride, pixelStride, rotationDegrees)
        val rightOffset = sampleEyeContourOffsetY(rightEyePoints, buffer, rawW, rawH, rowStride, pixelStride, rotationDegrees)

        return when {
            leftOffset != null && rightOffset != null -> (leftOffset + rightOffset) * 0.5f
            leftOffset != null -> leftOffset
            else -> rightOffset
        }
    }

    private fun sampleEyeContourOffsetY(
        contourPoints: List<PointF>,
        yBuffer: ByteBuffer,
        rawW: Int,
        rawH: Int,
        rowStride: Int,
        pixelStride: Int,
        rotationDegrees: Int
    ): Float? {
        if (contourPoints.size < 4) return null

        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE
        for (p in contourPoints) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }

        val boxW = (maxX - minX).roundToInt()
        val boxH = (maxY - minY).roundToInt()
        if (boxW < 8 || boxH < 5) return null

        val gridW = boxW.coerceIn(8, 24)
        val gridH = boxH.coerceIn(5, 16)
        val patch = ByteArray(gridW * gridH)
        val capacity = yBuffer.capacity()

        val rotatedW = if (rotationDegrees == 90 || rotationDegrees == 270) rawH else rawW
        val rotatedH = if (rotationDegrees == 90 || rotationDegrees == 270) rawW else rawH

        for (gy in 0 until gridH) {
            val ry = (minY + (gy + 0.5f) * (maxY - minY) / gridH).roundToInt().coerceIn(0, rotatedH - 1)
            for (gx in 0 until gridW) {
                val rx = (minX + (gx + 0.5f) * (maxX - minX) / gridW).roundToInt().coerceIn(0, rotatedW - 1)
                // Inverse-rotate ML Kit coordinate back into raw CameraX Y-plane coordinates
                val (bx, by) = when (rotationDegrees) {
                    90 -> ry to (rawH - 1 - rx)
                    180 -> (rawW - 1 - rx) to (rawH - 1 - ry)
                    270 -> (rawW - 1 - ry) to rx
                    else -> rx to ry
                }
                val safeX = bx.coerceIn(0, rawW - 1)
                val safeY = by.coerceIn(0, rawH - 1)
                val idx = safeY * rowStride + safeX * pixelStride
                patch[gy * gridW + gx] = if (idx in 0 until capacity) yBuffer.get(idx) else 128.toByte()
            }
        }

        return EyeGazeMath.estimateDarkPupilVerticalOffset(patch, gridW, gridH)
    }
}
