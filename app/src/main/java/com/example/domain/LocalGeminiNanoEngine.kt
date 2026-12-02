package com.example.domain

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

enum class GeminiNanoAvailability {
    CHECKING,
    AVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    UNAVAILABLE
}

sealed interface GeminiDownloadUpdate {
    data class Started(val totalBytes: Long) : GeminiDownloadUpdate
    data class Progress(val bytesDownloaded: Long) : GeminiDownloadUpdate
    data object Completed : GeminiDownloadUpdate
    data class Failed(val message: String) : GeminiDownloadUpdate
}

/**
 * Optional local on-device Gemini Nano engine via Android AICore (ML Kit GenAI Prompt API).
 * Runs strictly offline on supported flagship devices (e.g. Samsung Galaxy S26 Ultra) and degrades
 * gracefully to UNAVAILABLE on devices without AICore without crashing.
 */
class LocalGeminiNanoEngine {

    private var client: GenerativeModel? = null

    private fun getOrCreateClient(): GenerativeModel? {
        return runCatching {
            client ?: Generation.getClient().also { client = it }
        }.getOrNull()
    }

    suspend fun checkAvailability(): GeminiNanoAvailability = withContext(Dispatchers.IO) {
        val model = getOrCreateClient() ?: return@withContext GeminiNanoAvailability.UNAVAILABLE
        runCatching {
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> GeminiNanoAvailability.AVAILABLE
                FeatureStatus.DOWNLOADABLE -> GeminiNanoAvailability.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> GeminiNanoAvailability.DOWNLOADING
                else -> GeminiNanoAvailability.UNAVAILABLE
            }
        }.getOrDefault(GeminiNanoAvailability.UNAVAILABLE)
    }

    fun downloadModel(): Flow<GeminiDownloadUpdate> = flow {
        val model = getOrCreateClient()
        if (model == null) {
            emit(GeminiDownloadUpdate.Failed("AICore client unavailable on this device"))
            return@flow
        }
        try {
            model.download().collect { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> {
                        emit(GeminiDownloadUpdate.Started(status.bytesToDownload))
                    }
                    is DownloadStatus.DownloadProgress -> {
                        emit(GeminiDownloadUpdate.Progress(status.totalBytesDownloaded))
                    }
                    DownloadStatus.DownloadCompleted -> {
                        emit(GeminiDownloadUpdate.Completed)
                    }
                    is DownloadStatus.DownloadFailed -> {
                        emit(
                            GeminiDownloadUpdate.Failed(
                                status.e.localizedMessage ?: "Download failed"
                            )
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            emit(GeminiDownloadUpdate.Failed(t.localizedMessage ?: "Download unavailable"))
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Multimodal OCR + intelligent cleanup for scanned PDF pages, photos, and screenshots.
     * Supports Russian Cyrillic, English, Polish, and French natively on Gemini Nano,
     * improving text quality and stripping cropped edge fragments, running headers,
     * UI bars, watermarks, and extraneous titles outside the main body text.
     */
    suspend fun extractTextFromBitmap(bitmap: Bitmap, languageCode: String): Result<String> =
        withContext(Dispatchers.IO) {
            val model = getOrCreateClient()
                ?: return@withContext Result.failure(IllegalStateException("Gemini Nano unavailable"))
            runCatching {
                val status = model.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    error("Gemini Nano status is not AVAILABLE ($status)")
                }
                val langName = when (languageCode.lowercase()) {
                    "ru" -> "Russian"
                    "pl" -> "Polish"
                    "fr" -> "French"
                    else -> "English"
                }
                val prompt = "Extract the main readable text from this photo or scan in its original language (likely $langName) " +
                    "for teleprompter reading. Improve OCR accuracy (fix broken words, hyphenated line wraps, and minor scan artifacts). " +
                    "Remove irrelevant clutter outside the main text: cropped/cut-off words at the photo edges, phone status bars, " +
                    "page numbers, watermarks, running headers/footers, and stray unrelated labels or titles outside the main passage. " +
                    "Do NOT translate, summarize, or invent new text. Output ONLY the clean extracted body text."

                val request = generateContentRequest(ImagePart(bitmap), TextPart(prompt)) {
                    temperature = 0.1f
                    topK = 10
                    maxOutputTokens = 2048
                }
                val response = model.generateContent(request)
                val out = response.candidates.firstOrNull()?.text?.trim().orEmpty()
                if (out.isBlank()) error("No text recognized in image")
                out
            }
        }

    /**
     * Cleans raw imported text (from PDF, scan, photo OCR, or documents) by removing cropped edge artifacts,
     * running headers/footers, stray labels outside the main text, and fixing broken wraps for teleprompter reading.
     */
    suspend fun cleanImportedDocumentText(rawText: String, languageCode: String): Result<String> =
        withContext(Dispatchers.IO) {
            val trimmed = rawText.trim()
            if (trimmed.isBlank()) return@withContext Result.success("")
            val model = getOrCreateClient()
                ?: return@withContext Result.failure(IllegalStateException("Gemini Nano unavailable"))
            runCatching {
                val status = model.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    error("Gemini Nano is not available on this device")
                }
                val langLabel = when (languageCode.lowercase()) {
                    "ru" -> "Russian"
                    "pl" -> "Polish"
                    "fr" -> "French"
                    else -> "English"
                }
                val safeInput = trimmed.take(9000)
                val prompt = "Clean up this extracted $langLabel document/OCR text for a teleprompter: " +
                    "fix OCR typos and broken line wraps, and remove extraneous clutter such as cut-off edge fragments, " +
                    "page numbers, running headers, and stray unrelated titles outside the main body text. " +
                    "Preserve the original meaning and language ($langLabel). Return ONLY the cleaned text.\n\nText:\n$safeInput"

                val request = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.15f
                    topK = 15
                    maxOutputTokens = 2048
                }
                val response = model.generateContent(request)
                val out = response.candidates.firstOrNull()?.text?.trim().orEmpty()
                if (out.isBlank()) trimmed else out
            }
        }

    /**
     * Cleans raw dictated ASR transcript into crisp, punctuated teleprompter paragraphs
     * without inventing new ideas or changing the speaker's meaning.
     */
    suspend fun polishDictatedScript(rawTranscript: String, languageCode: String): Result<String> =
        withContext(Dispatchers.IO) {
            val trimmed = rawTranscript.trim()
            if (trimmed.isBlank()) return@withContext Result.success("")
            val model = getOrCreateClient()
                ?: return@withContext Result.failure(IllegalStateException("Gemini Nano unavailable"))
            runCatching {
                val status = model.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    error("Gemini Nano is not available on this device")
                }
                val langLabel = when (languageCode.lowercase()) {
                    "ru" -> "Russian"
                    "pl" -> "Polish"
                    "fr" -> "French"
                    else -> "English"
                }
                // Keep within Gemini Nano's ~4000-token context window
                val safeInput = trimmed.take(9000)
                val prompt = "You are a teleprompter copy editor. Clean up the following spoken $langLabel transcript: " +
                    "fix punctuation, capitalization, and obvious speech-recognition typos, remove accidental filler stutters, " +
                    "and split into short easy-to-read paragraphs. Keep the exact meaning and language ($langLabel). " +
                    "Return ONLY the cleaned teleprompter script without explanations.\n\nTranscript:\n$safeInput"

                val request = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.2f
                    topK = 20
                    maxOutputTokens = 2048
                }
                val response = model.generateContent(request)
                val out = response.candidates.firstOrNull()?.text?.trim().orEmpty()
                if (out.isBlank()) trimmed else out
            }
        }

    fun close() {
        runCatching { client?.close() }
        client = null
    }
}
