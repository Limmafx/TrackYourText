package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Xml
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.Inflater
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume

data class ImportResult(
    val suggestedTitle: String,
    val rawText: String,
    val sourceType: String,
    val detectedEncoding: String,
    val warning: String? = null,
    val isPartialOrUnsupported: Boolean = false
)

data class CleanupOptions(
    val mergeBrokenLines: Boolean = true,
    val normalizeSpacesAndDashes: Boolean = true,
    val flagUrlsAsCues: Boolean = true,
    val stripPageNumbers: Boolean = true
)

data class CleanupSummary(
    val cleanedText: String,
    val mergedLinesCount: Int,
    val normalizedSpacesCount: Int,
    val flaggedUrlsCount: Int,
    val strippedPageNumbersCount: Int
)

object DocumentImportEngine {

    private const val MAX_FILE_BYTES = 25L * 1024L * 1024L // 25 MB guard for scans & PDFs
    private const val MAX_UNZIPPED_XML_BYTES = 12 * 1024 * 1024 // Zip-bomb protection
    private const val MAX_ZIP_ENTRIES = 300
    private const val MAX_PDF_OCR_PAGES = 12
    private const val MAX_OCR_BITMAP_DIM = 2048

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif", "gif", "tif", "tiff")

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        isRu: Boolean,
        languageCode: String = if (isRu) "ru" else "en",
        useGeminiNanoOcr: Boolean = false,
        geminiEngine: LocalGeminiNanoEngine? = null
    ): ImportResult = withContext(Dispatchers.IO) {
        val fileName = resolveDisplayName(context, uri) ?: "Imported Script"
        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase(Locale.ROOT)
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val baseTitle = fileName.substringBeforeLast('.').ifBlank { fileName }

        val sizeBytes = resolveFileSize(context, uri)
        if (sizeBytes > MAX_FILE_BYTES) {
            return@withContext ImportResult(
                suggestedTitle = baseTitle,
                rawText = "",
                sourceType = ext.uppercase(Locale.ROOT).ifBlank { "FILE" },
                detectedEncoding = "-",
                warning = if (isRu) {
                    "Файл превышает лимит 25 МБ. Сожмите скан или скопируйте текст через буфер обмена."
                } else {
                    "File exceeds the 25 MB safety limit. Compress the scan or paste via clipboard."
                },
                isPartialOrUnsupported = true
            )
        }

        // Fast route for images (photos, screenshots, scans via Photo Picker or OpenDocument)
        if (mimeType.startsWith("image/") || ext in IMAGE_EXTENSIONS) {
            return@withContext parseImageWithOcr(
                context = context,
                uri = uri,
                title = baseTitle,
                sourceType = ext.uppercase(Locale.ROOT).ifBlank { "IMAGE" },
                isRu = isRu,
                languageCode = languageCode,
                useGeminiNano = useGeminiNanoOcr,
                geminiEngine = geminiEngine
            )
        }

        val bytes = readUriBytes(context, uri)
        if (bytes == null || bytes.isEmpty()) {
            return@withContext ImportResult(
                suggestedTitle = baseTitle,
                rawText = "",
                sourceType = ext.uppercase(Locale.ROOT).ifBlank { "FILE" },
                detectedEncoding = "-",
                warning = if (isRu) "Не удалось прочитать файл или он пуст." else "Could not read file or file is empty.",
                isPartialOrUnsupported = true
            )
        }

        // Sniff magic bytes so extensionless files or wrong MIME types still work seamlessly
        val isPdfMagic = bytes.size >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "%PDF"
        val isZipMagic = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val isRtfMagic = bytes.size >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "{\\rtf"
        val isOleMagic = bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()
        val isImageMagic = isImageHeader(bytes)

        when {
            isImageMagic -> parseImageBytesWithOcr(
                bytes = bytes,
                title = baseTitle,
                sourceType = ext.uppercase(Locale.ROOT).ifBlank { "IMAGE" },
                isRu = isRu,
                languageCode = languageCode,
                useGeminiNano = useGeminiNanoOcr,
                geminiEngine = geminiEngine
            )
            ext == "pdf" || mimeType == "application/pdf" || isPdfMagic -> parsePdfUniversal(
                context = context,
                title = baseTitle,
                bytes = bytes,
                isRu = isRu,
                languageCode = languageCode,
                useGeminiNano = useGeminiNanoOcr,
                geminiEngine = geminiEngine
            )
            ext == "docx" || mimeType.contains("wordprocessingml") -> parseDocxSafe(baseTitle, bytes, isRu)
            ext == "odt" || mimeType.contains("opendocument.text") -> parseOdtSafe(baseTitle, bytes, isRu)
            ext == "rtf" || mimeType.contains("rtf") || isRtfMagic -> parseRtfSafe(baseTitle, bytes)
            ext == "doc" || mimeType == "application/msword" || isOleMagic -> parseLegacyDocSafe(baseTitle, bytes, isRu)
            ext == "html" || ext == "htm" || mimeType == "text/html" -> parseHtmlSafe(baseTitle, bytes, isRu)
            ext in setOf("txt", "md", "markdown", "csv", "srt", "vtt", "xml", "json") -> {
                parsePlainText(baseTitle, bytes, ext.uppercase(Locale.ROOT))
            }
            isZipMagic -> {
                // Unknown ZIP container: try DOCX first, then ODT
                val docx = parseDocxSafe(baseTitle, bytes, isRu)
                if (docx.rawText.isNotBlank()) docx else parseOdtSafe(baseTitle, bytes, isRu)
            }
            else -> {
                // Fallback: extract text runs even from unknown binary documents if possible
                val looksBinary = bytes.take(512).count { it == 0.toByte() } > 4
                if (looksBinary) {
                    parseLegacyDocSafe(baseTitle, bytes, isRu).copy(
                        sourceType = ext.uppercase(Locale.ROOT).ifBlank { "BIN" }
                    )
                } else {
                    parsePlainText(baseTitle, bytes, ext.uppercase(Locale.ROOT).ifBlank { "TXT" })
                }
            }
        }
    }

    private fun readUriBytes(context: Context, uri: Uri): ByteArray? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_FILE_BYTES) error("FILE_TOO_LARGE")
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
    }

    private fun isImageHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val jpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val png = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val webp = String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
        val bmp = bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte()
        return jpeg || png || webp || bmp
    }

    // ==================== IMAGE & SCAN OCR ====================

    private suspend fun parseImageWithOcr(
        context: Context,
        uri: Uri,
        title: String,
        sourceType: String,
        isRu: Boolean,
        languageCode: String,
        useGeminiNano: Boolean,
        geminiEngine: LocalGeminiNanoEngine?
    ): ImportResult {
        val bytes = readUriBytes(context, uri)
            ?: return ImportResult(
                suggestedTitle = title,
                rawText = "",
                sourceType = sourceType,
                detectedEncoding = "Image",
                warning = if (isRu) "Не удалось открыть изображение." else "Could not open image.",
                isPartialOrUnsupported = true
            )
        return parseImageBytesWithOcr(bytes, title, sourceType, isRu, languageCode, useGeminiNano, geminiEngine)
    }

    private suspend fun parseImageBytesWithOcr(
        bytes: ByteArray,
        title: String,
        sourceType: String,
        isRu: Boolean,
        languageCode: String,
        useGeminiNano: Boolean,
        geminiEngine: LocalGeminiNanoEngine?
    ): ImportResult {
        val bitmap = decodeDownsampledBitmap(bytes, MAX_OCR_BITMAP_DIM)
            ?: return ImportResult(
                suggestedTitle = title,
                rawText = "",
                sourceType = sourceType,
                detectedEncoding = "Image",
                warning = if (isRu) "Не удалось декодировать изображение." else "Could not decode image.",
                isPartialOrUnsupported = true
            )

        return try {
            val (ocrText, engineName, warning) = runOcrOnBitmap(
                bitmap = bitmap,
                isRu = isRu,
                languageCode = languageCode,
                useGeminiNano = useGeminiNano,
                geminiEngine = geminiEngine
            )
            ImportResult(
                suggestedTitle = title,
                rawText = ocrText,
                sourceType = sourceType,
                detectedEncoding = engineName,
                warning = warning,
                isPartialOrUnsupported = ocrText.isBlank()
            )
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun runOcrOnBitmap(
        bitmap: Bitmap,
        isRu: Boolean,
        languageCode: String,
        useGeminiNano: Boolean,
        geminiEngine: LocalGeminiNanoEngine?
    ): Triple<String, String, String?> {
        // 1. Prefer Local Gemini Nano Multimodal OCR when enabled & available (handles Russian Cyrillic + Latin!)
        if (useGeminiNano && geminiEngine != null) {
            val nanoRes = geminiEngine.extractTextFromBitmap(bitmap, languageCode)
            val nanoText = nanoRes.getOrNull()?.trim().orEmpty()
            if (nanoText.isNotBlank()) {
                return Triple(nanoText, "Gemini Nano OCR (On-Device)", null)
            }
        }

        // 2. Fallback: Offline ML Kit Text Recognition (fast bundled Latin OCR)
        val mlText = recognizeWithMlKit(bitmap).trim()
        val cyrillicNotice = if (isRu || languageCode == "ru") {
            if (mlText.isBlank()) {
                "Текст не распознан (офлайн ML Kit распознаёт латиницу). Для кириллических сканов включите локальную Gemini Nano в Настройках на поддерживаемом устройстве (Galaxy S26 Ultra) или скопируйте текст."
            } else {
                "Распознано через офлайн ML Kit (латиница). Для русских сканов включите локальную Gemini Nano в Настройках."
            }
        } else if (mlText.isBlank()) {
            "No readable text was detected in this image."
        } else null

        return Triple(mlText, "ML Kit Offline OCR", cyrillicNotice)
    }

    private suspend fun recognizeWithMlKit(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    runCatching { recognizer.close() }
                    if (cont.isActive) cont.resume(visionText.text.orEmpty())
                }
                .addOnFailureListener {
                    runCatching { recognizer.close() }
                    if (cont.isActive) cont.resume("")
                }
        }

    private fun decodeDownsampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
        var sample = 1
        while ((boundsOpts.outWidth / sample) > maxDim || (boundsOpts.outHeight / sample) > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    // ==================== UNIVERSAL PDF (TEXT LAYER + FLATEDECODE + SCANNED OCR) ====================

    private suspend fun parsePdfUniversal(
        context: Context,
        title: String,
        bytes: ByteArray,
        isRu: Boolean,
        languageCode: String,
        useGeminiNano: Boolean,
        geminiEngine: LocalGeminiNanoEngine?
    ): ImportResult {
        val ascii = String(bytes, Charsets.ISO_8859_1)
        if (ascii.contains("/Encrypt")) {
            return ImportResult(
                suggestedTitle = title,
                rawText = "",
                sourceType = "PDF",
                detectedEncoding = "Encrypted PDF",
                warning = if (isRu) {
                    "PDF защищён паролем. Скопируйте текст из программы просмотра и вставьте его."
                } else {
                    "This PDF is password-protected. Copy the text from your PDF viewer and paste it."
                },
                isPartialOrUnsupported = true
            )
        }

        // Step A: Attempt fast text-layer extraction (uncompressed + FlateDecode streams)
        val extractedLayer = extractPdfTextStreams(bytes)
        if (extractedLayer.length >= 40) {
            return ImportResult(
                suggestedTitle = title,
                rawText = extractedLayer,
                sourceType = "PDF",
                detectedEncoding = "PDF Text Layer",
                warning = if (isRu) {
                    "Текст извлечён из PDF-слоя. Проверьте переносы перед чтением."
                } else {
                    "Text extracted from PDF text layer. Review line wraps before reading."
                }
            )
        }

        // Step B: Scanned or vector-outlined PDF -> render pages with Android PdfRenderer & run on-device OCR!
        val tempFile = File(context.cacheDir, "import_scan_${System.currentTimeMillis()}.pdf")
        return try {
            tempFile.writeBytes(bytes)
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val pagesText = StringBuilder()
            var lastEngine = "PDF Scan OCR"
            var totalPages = 0
            var processedPages = 0

            pfd.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    totalPages = renderer.pageCount
                    val limit = totalPages.coerceAtMost(MAX_PDF_OCR_PAGES)
                    for (i in 0 until limit) {
                        renderer.openPage(i).use { page ->
                            val scale = (1600f / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(1f, 2.5f)
                            val w = (page.width * scale).toInt().coerceIn(320, MAX_OCR_BITMAP_DIM)
                            val h = (page.height * scale).toInt().coerceIn(320, MAX_OCR_BITMAP_DIM)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            try {
                                val canvas = Canvas(bmp)
                                canvas.drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val (pageOcr, engineName, _) = runOcrOnBitmap(
                                    bitmap = bmp,
                                    isRu = isRu,
                                    languageCode = languageCode,
                                    useGeminiNano = useGeminiNano,
                                    geminiEngine = geminiEngine
                                )
                                lastEngine = engineName
                                if (pageOcr.isNotBlank()) {
                                    if (pagesText.isNotEmpty()) pagesText.append("\n\n")
                                    pagesText.append(pageOcr)
                                }
                                processedPages++
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                }
            }

            val finalText = pagesText.toString().trim()
            val note = buildString {
                if (totalPages > MAX_PDF_OCR_PAGES) {
                    append(
                        if (isRu) "Распознаны первые $MAX_PDF_OCR_PAGES из $totalPages страниц. "
                        else "OCR processed first $MAX_PDF_OCR_PAGES of $totalPages pages. "
                    )
                }
                if (finalText.isBlank()) {
                    append(
                        if (isRu) {
                            "Не удалось распознать текст со скана PDF. Для русских сканов включите локальную Gemini Nano в Настройках."
                        } else {
                            "Could not recognize text from this scanned PDF."
                        }
                    )
                }
            }.ifBlank { null }

            ImportResult(
                suggestedTitle = title,
                rawText = finalText,
                sourceType = "PDF SCAN",
                detectedEncoding = "$lastEngine ($processedPages p.)",
                warning = note,
                isPartialOrUnsupported = finalText.isBlank()
            )
        } catch (t: Throwable) {
            ImportResult(
                suggestedTitle = title,
                rawText = extractedLayer,
                sourceType = "PDF",
                detectedEncoding = "PDF",
                warning = if (isRu) {
                    "Не удалось отрисовать PDF для OCR (${t.localizedMessage ?: "ошибка"})."
                } else {
                    "Could not render PDF for OCR (${t.localizedMessage ?: "error"})."
                },
                isPartialOrUnsupported = extractedLayer.isBlank()
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun extractPdfTextStreams(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()

        fun collectFromContent(content: String) {
            // Standard (text) Tj
            val tjRegex = Regex("""\(([^()\\]{1,220})\)\s*Tj""")
            for (m in tjRegex.findAll(content)) {
                val part = m.groupValues[1]
                if (part.any { it.isLetterOrDigit() }) out.append(part).append(" ")
            }
            // Array [(text) -20 (more)] TJ
            val tjArrayRegex = Regex("""\[([^\]]{2,800})\]\s*TJ""")
            val innerStr = Regex("""\(([^()\\]{1,200})\)""")
            for (arr in tjArrayRegex.findAll(content)) {
                for (s in innerStr.findAll(arr.groupValues[1])) {
                    out.append(s.groupValues[1])
                }
                out.append(" ")
            }
        }

        collectFromContent(raw)

        // Also inflate FlateDecode streams safely
        var searchIdx = 0
        var streamsChecked = 0
        while (searchIdx < raw.length && streamsChecked < 40) {
            val streamPos = raw.indexOf("stream", searchIdx)
            if (streamPos < 0) break
            val endStreamPos = raw.indexOf("endstream", streamPos + 6)
            if (endStreamPos < 0) break
            streamsChecked++
            var dataStart = streamPos + 6
            if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) dataStart++
            val dataLen = (endStreamPos - dataStart).coerceAtLeast(0)
            if (dataLen in 16..512_000) {
                val inflated = tryInflate(bytes, dataStart, dataLen)
                if (inflated != null) {
                    val text = String(inflated, Charsets.ISO_8859_1)
                    if (text.contains("Tj") || text.contains("TJ")) {
                        collectFromContent(text)
                    }
                }
            }
            searchIdx = endStreamPos + 9
        }

        return out.toString()
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    private fun tryInflate(src: ByteArray, offset: Int, length: Int): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            try {
                inflater.setInput(src, offset, length)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (!inflater.finished() && total < 1_000_000) {
                    val count = inflater.inflate(buf)
                    if (count <= 0) break
                    total += count
                    out.write(buf, 0, count)
                }
                if (total > 0) out.toByteArray() else null
            } finally {
                inflater.end()
            }
        }.getOrNull()
    }

    // ==================== PLAIN TEXT, DOCX, ODT, RTF, LEGACY DOC, HTML ====================

    private fun parsePlainText(title: String, bytes: ByteArray, sourceType: String): ImportResult {
        val (text, encoding) = decodeWithEncodingDetection(bytes)
        return ImportResult(
            suggestedTitle = title,
            rawText = text,
            sourceType = sourceType,
            detectedEncoding = encoding
        )
    }

    private fun decodeWithEncodingDetection(bytes: ByteArray): Pair<String, String> {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8) to "UTF-8 (BOM)"
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE) to "UTF-16LE"
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE) to "UTF-16BE"
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        val replacementCount = utf8.count { it == '\uFFFD' }
        if (replacementCount > 2) {
            val cp1251 = runCatching { Charset.forName("windows-1251") }.getOrNull()
            if (cp1251 != null) {
                return String(bytes, cp1251) to "Windows-1251"
            }
        }
        return utf8 to "UTF-8"
    }

    private fun parseDocxSafe(title: String, bytes: ByteArray, isRu: Boolean): ImportResult {
        return runCatching {
            val xmlBytes = readZipEntrySafe(bytes, "word/document.xml")
                ?: return ImportResult(
                    suggestedTitle = title,
                    rawText = "",
                    sourceType = "DOCX",
                    detectedEncoding = "ZIP/XML",
                    warning = if (isRu) {
                        "Файл DOCX повреждён или защищён паролем (word/document.xml не найден)."
                    } else {
                        "DOCX file is corrupted or password-protected (word/document.xml missing)."
                    },
                    isPartialOrUnsupported = true
                )

            val sb = StringBuilder()
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

            var eventType = parser.eventType
            var insideText = false
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.substringAfter(':')
                        when (name) {
                            "t" -> insideText = true
                            "br", "cr" -> sb.append("\n")
                            "tab" -> sb.append(" ")
                        }
                    }
                    XmlPullParser.TEXT -> if (insideText) sb.append(parser.text)
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.substringAfter(':')
                        if (name == "t") insideText = false
                        if (name == "p") sb.append("\n\n")
                    }
                }
                eventType = parser.next()
            }

            val extracted = sb.toString().replace(Regex("""\n{3,}"""), "\n\n").trim()
            ImportResult(
                suggestedTitle = title,
                rawText = extracted,
                sourceType = "DOCX",
                detectedEncoding = "DOCX XML (UTF-8)",
                warning = if (extracted.isBlank()) {
                    if (isRu) "Текстовые абзацы в DOCX не найдены." else "No text paragraphs found in DOCX."
                } else null
            )
        }.getOrElse {
            ImportResult(
                suggestedTitle = title,
                rawText = "",
                sourceType = "DOCX",
                detectedEncoding = "DOCX",
                warning = if (isRu) {
                    "Не удалось разобрать DOCX (возможно, документ зашифрован)."
                } else {
                    "Could not safely parse DOCX (document may be encrypted)."
                },
                isPartialOrUnsupported = true
            )
        }
    }

    private fun parseOdtSafe(title: String, bytes: ByteArray, isRu: Boolean): ImportResult {
        return runCatching {
            val xmlBytes = readZipEntrySafe(bytes, "content.xml")
                ?: return ImportResult(
                    suggestedTitle = title,
                    rawText = "",
                    sourceType = "ODT",
                    detectedEncoding = "ODF",
                    warning = if (isRu) "Файл ODT не содержит content.xml." else "ODT file is missing content.xml.",
                    isPartialOrUnsupported = true
                )
            val sb = StringBuilder()
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
            var eventType = parser.eventType
            var insideParagraph = false
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.substringAfter(':')
                        when (name) {
                            "p", "h" -> insideParagraph = true
                            "line-break" -> sb.append("\n")
                            "s", "tab" -> sb.append(" ")
                        }
                    }
                    XmlPullParser.TEXT -> if (insideParagraph) sb.append(parser.text)
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.substringAfter(':')
                        if (name == "p" || name == "h") {
                            insideParagraph = false
                            sb.append("\n\n")
                        }
                    }
                }
                eventType = parser.next()
            }
            val extracted = sb.toString().replace(Regex("""\n{3,}"""), "\n\n").trim()
            ImportResult(
                suggestedTitle = title,
                rawText = extracted,
                sourceType = "ODT",
                detectedEncoding = "ODT XML (UTF-8)"
            )
        }.getOrElse {
            ImportResult(
                suggestedTitle = title,
                rawText = "",
                sourceType = "ODT",
                detectedEncoding = "ODT",
                warning = if (isRu) "Не удалось разобрать файл ODT." else "Could not parse ODT file.",
                isPartialOrUnsupported = true
            )
        }
    }

    private fun readZipEntrySafe(zipBytes: ByteArray, entryName: String): ByteArray? {
        var entryCount = 0
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) error("TOO_MANY_ENTRIES")
                if (entry.name.equals(entryName, ignoreCase = true)) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val r = zis.read(buf)
                        if (r <= 0) break
                        total += r
                        if (total > MAX_UNZIPPED_XML_BYTES) error("XML_TOO_LARGE")
                        out.write(buf, 0, r)
                    }
                    return out.toByteArray()
                }
            }
        }
        return null
    }

    private fun parseRtfSafe(title: String, bytes: ByteArray): ImportResult {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val extracted = extractTextFromRtf(raw)
        return ImportResult(
            suggestedTitle = title,
            rawText = extracted,
            sourceType = "RTF",
            detectedEncoding = "RTF"
        )
    }

    /**
     * Pure RTF text extractor (handles Unicode \uN escapes, CP1251 hex \'xx escapes, \par breaks, and skips header groups).
     */
    fun extractTextFromRtf(rtf: String): String {
        val cp1251 = runCatching { Charset.forName("windows-1251") }.getOrDefault(Charsets.ISO_8859_1)
        val out = StringBuilder()
        var i = 0
        val n = rtf.length
        var skipDepth = 0
        var depth = 0
        val skipGroups = setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "header", "footer")

        while (i < n) {
            val ch = rtf[i]
            when (ch) {
                '{' -> {
                    depth++
                    if (skipDepth == 0) {
                        val look = rtf.substring(i + 1, (i + 24).coerceAtMost(n))
                        if (look.startsWith("\\*") || skipGroups.any { look.startsWith("\\$it") }) {
                            skipDepth = depth
                        }
                    }
                    i++
                }
                '}' -> {
                    if (skipDepth == depth) skipDepth = 0
                    depth = (depth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    if (i + 1 >= n) break
                    val next = rtf[i + 1]
                    if (skipDepth > 0) {
                        i += 2
                        continue
                    }
                    when (next) {
                        '\\', '{', '}' -> {
                            out.append(next)
                            i += 2
                        }
                        '\'' -> {
                            // Hex byte \'xx (decode via windows-1251 for Cyrillic/European RTFs)
                            if (i + 3 < n) {
                                val hex = rtf.substring(i + 2, i + 4)
                                val bVal = hex.toIntOrNull(16)
                                if (bVal != null) {
                                    out.append(String(byteArrayOf(bVal.toByte()), cp1251))
                                }
                                i += 4
                            } else i += 2
                        }
                        '~' -> {
                            out.append(' ')
                            i += 2
                        }
                        '\r', '\n' -> {
                            out.append('\n')
                            i += 2
                        }
                        else -> {
                            var j = i + 1
                            while (j < n && rtf[j].isLetter()) j++
                            val word = rtf.substring(i + 1, j)
                            var k = j
                            if (k < n && (rtf[k] == '-' || rtf[k].isDigit())) {
                                k++
                                while (k < n && rtf[k].isDigit()) k++
                            }
                            val numStr = rtf.substring(j, k)
                            if (k < n && rtf[k] == ' ') k++

                            when (word) {
                                "par", "line" -> out.append("\n")
                                "tab" -> out.append(" ")
                                "u" -> {
                                    val code = numStr.toIntOrNull()
                                    if (code != null) {
                                        val unsigned = if (code < 0) code + 65536 else code
                                        out.append(unsigned.toChar())
                                        // Skip fallback replacement char (usually '?')
                                        if (k < n && rtf[k] != '\\' && rtf[k] != '{' && rtf[k] != '}') k++
                                    }
                                }
                            }
                            i = k
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (skipDepth == 0) out.append(ch)
                    i++
                }
            }
        }
        return out.toString().replace(Regex("""\n{3,}"""), "\n\n").trim()
    }

    /**
     * Safe legacy .DOC (binary Word 97-2003 OLE) text extractor: scans UTF-16LE & CP1251/ASCII printable runs
     * without executing macros or parsing untrusted pointers.
     */
    private fun parseLegacyDocSafe(title: String, bytes: ByteArray, isRu: Boolean): ImportResult {
        val extracted = extractTextFromLegacyDoc(bytes)
        return ImportResult(
            suggestedTitle = title,
            rawText = extracted,
            sourceType = "DOC",
            detectedEncoding = "Legacy Word Binary",
            warning = if (extracted.isBlank()) {
                if (isRu) {
                    "Не удалось извлечь текст из старого .DOC (возможно, файл зашифрован). Сохраните его как DOCX или скопируйте текст."
                } else {
                    "Could not extract text from legacy .DOC (file may be encrypted). Convert to DOCX or paste from clipboard."
                }
            } else {
                if (isRu) {
                    "Текст извлечён из бинарного .DOC — проверьте начало и конец перед чтением."
                } else {
                    "Extracted from legacy binary .DOC — please review boundaries before reading."
                }
            },
            isPartialOrUnsupported = extracted.isBlank()
        )
    }

    fun extractTextFromLegacyDoc(bytes: ByteArray): String {
        // 1. Scan UTF-16LE runs (standard Word Unicode storage for Cyrillic, Polish, French, English)
        val utf16Blocks = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt() and 0xFF
            val code = (hi shl 8) or lo
            val ch = code.toChar()
            val isReadable = ch in ' '..'~' ||
                ch in '\u00A0'..'\u024F' || // Latin-1 & Polish/French diacritics
                ch in '\u0400'..'\u04FF' || // Cyrillic
                ch == '\r' || ch == '\n' || ch == '\t' ||
                ch == '\u2014' || ch == '\u2013' || ch == '\u00AB' || ch == '\u00BB'
            if (isReadable) {
                cur.append(if (ch == '\r') '\n' else ch)
            } else {
                if (cur.length >= 24) {
                    val candidate = cur.toString().trim()
                    if (isPlausibleHumanText(candidate)) utf16Blocks.add(candidate)
                }
                cur.clear()
            }
            i += 2
        }
        if (cur.length >= 24) {
            val candidate = cur.toString().trim()
            if (isPlausibleHumanText(candidate)) utf16Blocks.add(candidate)
        }

        val utf16Combined = utf16Blocks
            .filterNot { it.contains("Root Entry") || it.contains("WordDocument") || it.contains("Microsoft Word") }
            .joinToString("\n\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        if (utf16Combined.length >= 30) return utf16Combined

        // 2. Fallback: scan single-byte ASCII/CP1251 runs
        val cp1251 = runCatching { Charset.forName("windows-1251") }.getOrDefault(Charsets.ISO_8859_1)
        val decoded = String(bytes, cp1251)
        val runs = Regex("""[\p{L}\p{N} ,.;:!?«»"'—–()\-\r\n]{28,}""")
            .findAll(decoded)
            .map { it.value.replace('\r', '\n').trim() }
            .filter { isPlausibleHumanText(it) && !it.contains("Microsoft") && !it.contains("Normal.dot") }
            .toList()
        return runs.joinToString("\n\n").replace(Regex("""\n{3,}"""), "\n\n").trim()
    }

    private fun isPlausibleHumanText(s: String): Boolean {
        if (s.length < 20) return false
        val letters = s.count { it.isLetter() }
        val spaces = s.count { it == ' ' || it == '\n' }
        return letters.toFloat() / s.length >= 0.45f && spaces >= 2
    }

    private fun parseHtmlSafe(title: String, bytes: ByteArray, isRu: Boolean): ImportResult {
        val (raw, encoding) = decodeWithEncodingDetection(bytes)
        val sanitized = raw
            .replace(Regex("""<script[\s\S]*?</script>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<(?:br|p|div|h[1-6]|li|tr)[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<[^>]+>"""), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        return ImportResult(
            suggestedTitle = title,
            rawText = sanitized,
            sourceType = "HTML",
            detectedEncoding = encoding,
            warning = if (isRu) {
                "Скрипты, стили и внешние ссылки HTML удалены автоматически."
            } else {
                "HTML scripts, styles, and remote links were automatically stripped."
            }
        )
    }

    /**
     * Before/After text preparation engine: original raw text is never mutated directly.
     */
    fun applyCleanupRules(rawText: String, options: CleanupOptions): CleanupSummary {
        var text = rawText.replace("\r\n", "\n").replace("\r", "\n")
        var strippedPages = 0
        var mergedLines = 0
        var normalizedSpaces = 0
        var flaggedUrls = 0

        if (options.stripPageNumbers) {
            val pageRegex = Regex("""(?m)^\s*(?:-\s*)?(?:page|стр\.?)?\s*\d{1,4}\s*(?:-\s*)?$""", RegexOption.IGNORE_CASE)
            val matches = pageRegex.findAll(text).count()
            strippedPages = matches
            text = pageRegex.replace(text, "")
        }

        if (options.mergeBrokenLines) {
            text = text.replace(Regex("""([\p{L}])-\n([\p{L}])"""), "$1$2")
            val lines = text.split("\n")
            val result = StringBuilder()
            for (i in lines.indices) {
                val cur = lines[i].trim()
                val next = lines.getOrNull(i + 1)?.trim() ?: ""
                if (cur.isEmpty()) {
                    if (result.isNotEmpty() && !result.endsWith("\n\n")) {
                        result.append("\n\n")
                    }
                    continue
                }
                val isSpecialCur = cur.startsWith("[") || (cur.startsWith("(") && cur.endsWith(")"))
                val isSpecialNext = next.isEmpty() || next.startsWith("[") || (next.startsWith("(") && next.endsWith(")"))
                val endsSentence = cur.endsWith(".") || cur.endsWith("!") || cur.endsWith("?") || cur.endsWith(":")
                result.append(cur)
                if (next.isNotEmpty()) {
                    if (!isSpecialCur && !isSpecialNext && !endsSentence) {
                        result.append(" ")
                        mergedLines++
                    } else {
                        result.append("\n")
                    }
                }
            }
            text = result.toString()
        }

        if (options.normalizeSpacesAndDashes) {
            val multiSpace = Regex("""[ \t]{2,}""")
            normalizedSpaces += multiSpace.findAll(text).count()
            text = multiSpace.replace(text, " ")
            text = text.replace(" -- ", " — ").replace(" - ", " — ")
            text = text.replace(Regex("""\n{3,}"""), "\n\n")
        }

        if (options.flagUrlsAsCues) {
            val urlRegex = Regex("""(?<!\()https?://\S{12,}""")
            flaggedUrls = urlRegex.findAll(text).count()
            text = urlRegex.replace(text) { m -> "(ссылка: ${m.value})" }
        }

        return CleanupSummary(
            cleanedText = text.trim(),
            mergedLinesCount = mergedLines,
            normalizedSpacesCount = normalizedSpaces,
            flaggedUrlsCount = flaggedUrls,
            strippedPageNumbersCount = strippedPages
        )
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun resolveFileSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }
}
