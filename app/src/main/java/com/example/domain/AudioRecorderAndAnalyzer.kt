package com.example.domain

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.data.local.SessionEventEntity
import com.example.data.local.SessionEventType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sqrt

data class LiveAudioMetrics(
    val isRecording: Boolean = false,
    val currentDb: Float = -60f,
    val normalizedLevel: Float = 0f,
    val isSpeechActive: Boolean = false,
    val isClipping: Boolean = false,
    val errorMessage: String? = null
)

data class AudioAnalysisSummary(
    val wavFilePath: String?,
    val durationMs: Long,
    val activeSpeechMs: Long,
    val longPauseCount: Int,
    val longPauseRatio: Float,
    val avgDb: Float,
    val dynamicRangeDb: Float,
    val medianPitchHz: Float?,
    val pitchVariabilitySt: Float?,
    val signalQualityNote: String,
    val waveformSamples: List<Float>,
    val pauseEvents: List<SessionEventEntity>
)

/**
 * Local 16 kHz mono 16-bit PCM AudioRecord engine.
 * Streams audio directly to WAV on disk (preventing memory bloat) while computing real-time
 * RMS dBFS, adaptive Energy VAD, long pauses, and autocorrelation F0 pitch on voiced segments.
 */
class AudioRecorderAndAnalyzer {

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val FRAME_SAMPLES = 1024 // ~64 ms per analysis frame
    }

    private val _liveMetrics = MutableStateFlow(LiveAudioMetrics())
    val liveMetrics: StateFlow<LiveAudioMetrics> = _liveMetrics.asStateFlow()

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null

    // Accumulated session stats
    private var outputFile: File? = null
    private var keepOutputFile: Boolean = true
    private var pauseThresholdMs: Long = 1500L
    private var totalFrames = 0L
    private var activeSpeechFrames = 0L
    private var speechDbList = mutableListOf<Float>()
    private var pitchHzList = mutableListOf<Float>()
    private var waveformBuckets = mutableListOf<Float>()
    private var detectedPauses = mutableListOf<SessionEventEntity>()
    private var totalPcmBytes = 0L

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        targetWavFile: File?,
        keepFile: Boolean,
        longPauseThresholdMs: Long = 1500L,
        noiseFloorDb: Float = -50f
    ): Boolean {
        stopInternal()

        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBuf <= 0) {
            _liveMetrics.value = LiveAudioMetrics(errorMessage = "AudioRecord unavailable")
            return false
        }

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                maxOf(minBuf * 2, FRAME_SAMPLES * 4)
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            _liveMetrics.value = LiveAudioMetrics(errorMessage = "Microphone could not be initialized")
            return false
        }

        audioRecord = recorder
        outputFile = if (keepFile) targetWavFile else null
        keepOutputFile = keepFile
        pauseThresholdMs = longPauseThresholdMs
        totalFrames = 0L
        activeSpeechFrames = 0L
        speechDbList = mutableListOf()
        pitchHzList = mutableListOf()
        waveformBuckets = mutableListOf()
        detectedPauses = mutableListOf()
        totalPcmBytes = 0L

        val vadThresholdDb = (noiseFloorDb + 10f).coerceIn(-46f, -26f)
        val frameDurationMs = (FRAME_SAMPLES * 1000L) / SAMPLE_RATE

        recordJob = scope.launch(Dispatchers.IO) {
            var wavRaf: RandomAccessFile? = null
            try {
                outputFile?.let { file ->
                    file.parentFile?.mkdirs()
                    wavRaf = RandomAccessFile(file, "rw").apply {
                        setLength(0L)
                        write(ByteArray(44)) // Reserve WAV header
                    }
                }

                recorder.startRecording()
                _liveMetrics.value = LiveAudioMetrics(isRecording = true)

                val shortBuf = ShortArray(FRAME_SAMPLES)
                val byteBuf = ByteArray(FRAME_SAMPLES * 2)
                var hasStartedSpeaking = false
                var currentSilenceMs = 0L
                var silenceStartMs = 0L

                while (isActive) {
                    val readCount = recorder.read(shortBuf, 0, FRAME_SAMPLES)
                    if (readCount <= 0) continue

                    // Write PCM bytes to WAV if enabled
                    if (wavRaf != null) {
                        val bb = ByteBuffer.wrap(byteBuf).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until readCount) {
                            bb.putShort(shortBuf[i])
                        }
                        wavRaf.write(byteBuf, 0, readCount * 2)
                        totalPcmBytes += readCount * 2L
                    }

                    // Compute RMS & peak
                    var sumSq = 0.0
                    var peak = 0
                    for (i in 0 until readCount) {
                        val s = shortBuf[i].toInt()
                        sumSq += s.toDouble() * s.toDouble()
                        val a = abs(s)
                        if (a > peak) peak = a
                    }
                    val rms = sqrt(sumSq / readCount).coerceAtLeast(1.0)
                    val db = (20.0 * log10(rms / 32768.0)).toFloat().coerceIn(-75f, 0f)
                    val normLevel = ((db + 60f) / 60f).coerceIn(0f, 1f)
                    val isSpeech = db > vadThresholdDb
                    val isClipping = peak >= 32200

                    totalFrames++
                    val elapsedMs = totalFrames * frameDurationMs

                    // Downsample waveform to ~120 buckets later; store every 2nd frame (~128ms)
                    if (totalFrames % 2L == 0L) {
                        waveformBuckets.add(normLevel)
                    }

                    if (isSpeech) {
                        activeSpeechFrames++
                        speechDbList.add(db)
                        if (hasStartedSpeaking && currentSilenceMs >= pauseThresholdMs) {
                            detectedPauses.add(
                                SessionEventEntity(
                                    sessionId = 0L,
                                    type = SessionEventType.LONG_PAUSE.key,
                                    timestampMs = silenceStartMs,
                                    durationMs = currentSilenceMs,
                                    excerpt = "${"%.1f".format(currentSilenceMs / 1000f)} s",
                                    confidence = 0.90f
                                )
                            )
                        }
                        hasStartedSpeaking = true
                        currentSilenceMs = 0L

                        // Estimate F0 pitch via normalized autocorrelation every 3rd voiced frame
                        if (totalFrames % 3L == 0L && readCount >= 512) {
                            estimatePitchHz(shortBuf, readCount)?.let { hz ->
                                pitchHzList.add(hz)
                            }
                        }
                    } else if (hasStartedSpeaking) {
                        if (currentSilenceMs == 0L) {
                            silenceStartMs = elapsedMs
                        }
                        currentSilenceMs += frameDurationMs
                    }

                    _liveMetrics.value = LiveAudioMetrics(
                        isRecording = true,
                        currentDb = db,
                        normalizedLevel = normLevel,
                        isSpeechActive = isSpeech,
                        isClipping = isClipping
                    )
                }
            } catch (e: Exception) {
                _liveMetrics.value = LiveAudioMetrics(
                    isRecording = false,
                    errorMessage = e.message ?: "Audio capture error"
                )
            } finally {
                runCatching {
                    wavRaf?.let { raf ->
                        writeWavHeader(raf, totalPcmBytes, SAMPLE_RATE, 1, 16)
                        raf.close()
                    }
                }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                audioRecord = null
                _liveMetrics.value = _liveMetrics.value.copy(isRecording = false, isSpeechActive = false)
            }
        }
        return true
    }

    suspend fun stopAndSummarize(): AudioAnalysisSummary {
        recordJob?.cancel()
        recordJob?.join()
        recordJob = null

        val frameDurationMs = (FRAME_SAMPLES * 1000L) / SAMPLE_RATE
        val durationMs = totalFrames * frameDurationMs
        val activeSpeechMs = activeSpeechFrames * frameDurationMs

        val totalLongPauseMs = detectedPauses.sumOf { it.durationMs }
        val longPauseRatio = if (durationMs > 0L) (totalLongPauseMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

        val avgDb = if (speechDbList.isNotEmpty()) speechDbList.average().toFloat() else -60f
        val dynamicRangeDb = if (speechDbList.size >= 10) {
            val sorted = speechDbList.sorted()
            val p10 = sorted[(sorted.size * 0.10f).toInt()]
            val p90 = sorted[(sorted.size * 0.90f).toInt()]
            (p90 - p10).coerceAtLeast(0f)
        } else 0f

        // Compute F0 median and semitone variability only if >= 12 confident voiced frames exist
        var medianPitch: Float? = null
        var pitchVarSt: Float? = null
        val qualityNote: String
        if (pitchHzList.size >= 12) {
            val sortedHz = pitchHzList.sorted()
            medianPitch = sortedHz[sortedHz.size / 2]
            val p15 = sortedHz[(sortedHz.size * 0.15f).toInt()]
            val p85 = sortedHz[(sortedHz.size * 0.85f).toInt()]
            if (p15 > 0f && p85 > p15) {
                pitchVarSt = (12.0 * (ln(p85.toDouble() / p15.toDouble()) / ln(2.0))).toFloat()
            }
            qualityNote = "Voiced frames: ${pitchHzList.size} (reliable F0 estimate)"
        } else {
            qualityNote = "Low voiced signal frames (${pitchHzList.size}) — F0 omitted"
        }

        // Compress waveform to max 120 bars for clean Canvas rendering
        val compactWaveform = compressWaveform(waveformBuckets, 120)
        val validWavPath = outputFile?.takeIf { keepOutputFile && it.exists() && it.length() > 44 }?.absolutePath

        return AudioAnalysisSummary(
            wavFilePath = validWavPath,
            durationMs = durationMs,
            activeSpeechMs = activeSpeechMs,
            longPauseCount = detectedPauses.size,
            longPauseRatio = longPauseRatio,
            avgDb = avgDb,
            dynamicRangeDb = dynamicRangeDb,
            medianPitchHz = medianPitch,
            pitchVariabilitySt = pitchVarSt,
            signalQualityNote = qualityNote,
            waveformSamples = compactWaveform,
            pauseEvents = detectedPauses.toList()
        )
    }

    fun stopImmediately() {
        stopInternal()
    }

    private fun stopInternal() {
        recordJob?.cancel()
        recordJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        _liveMetrics.value = LiveAudioMetrics(isRecording = false)
    }

    /**
     * Normalized autocorrelation F0 estimator over human speech fundamental range (75..380 Hz).
     * Returns null when correlation confidence < 0.55 (unvoiced/noisy frame).
     */
    private fun estimatePitchHz(samples: ShortArray, count: Int): Float? {
        val minLag = SAMPLE_RATE / 380 // ~42
        val maxLag = (SAMPLE_RATE / 75).coerceAtMost(count / 2) // ~213
        if (maxLag <= minLag) return null

        var energy0 = 0.0
        for (i in 0 until count - maxLag) {
            val v = samples[i].toDouble()
            energy0 += v * v
        }
        if (energy0 < 1e6) return null

        var bestLag = -1
        var bestCorr = 0.0
        for (lag in minLag..maxLag) {
            var cross = 0.0
            var energyLag = 0.0
            for (i in 0 until count - maxLag) {
                val a = samples[i].toDouble()
                val b = samples[i + lag].toDouble()
                cross += a * b
                energyLag += b * b
            }
            val denom = sqrt(energy0 * energyLag)
            if (denom > 0.0) {
                val corr = cross / denom
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestLag = lag
                }
            }
        }
        return if (bestLag > 0 && bestCorr >= 0.58) {
            SAMPLE_RATE.toFloat() / bestLag.toFloat()
        } else null
    }

    private fun compressWaveform(source: List<Float>, targetCount: Int): List<Float> {
        if (source.isEmpty()) return emptyList()
        if (source.size <= targetCount) return source
        val result = ArrayList<Float>(targetCount)
        val step = source.size.toFloat() / targetCount.toFloat()
        for (i in 0 until targetCount) {
            val start = (i * step).toInt().coerceIn(0, source.lastIndex)
            val end = ((i + 1) * step).toInt().coerceIn(start + 1, source.size)
            var peak = 0f
            for (j in start until end) {
                if (source[j] > peak) peak = source[j]
            }
            result.add(peak)
        }
        return result
    }

    private fun writeWavHeader(
        raf: RandomAccessFile,
        pcmLength: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8
        val totalDataLen = pcmLength + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmLength.toInt())
        }
        raf.seek(0)
        raf.write(header.array())
    }
}
