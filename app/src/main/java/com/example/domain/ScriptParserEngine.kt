package com.example.domain

import java.util.Locale
import kotlin.math.roundToInt

data class ScriptSection(
    val index: Int,
    val title: String,
    val blockIndex: Int,
    val startTokenIndex: Int,
    val endTokenIndex: Int
)

sealed interface ScriptBlock {
    val index: Int

    data class SectionHeader(
        override val index: Int,
        val sectionIndex: Int,
        val title: String
    ) : ScriptBlock

    data class StageCue(
        override val index: Int,
        val text: String
    ) : ScriptBlock

    data class SpokenParagraph(
        override val index: Int,
        val rawText: String,
        val spans: List<ParagraphSpan>,
        val startTokenIndex: Int,
        val endTokenIndex: Int
    ) : ScriptBlock
}

data class ParagraphSpan(
    val text: String,
    val isCue: Boolean,
    val tokenIndex: Int? = null
)

data class ScriptToken(
    val index: Int,
    val displayWord: String,
    val normalized: String,
    val blockIndex: Int,
    val sectionIndex: Int
)

data class ParsedScript(
    val blocks: List<ScriptBlock>,
    val sections: List<ScriptSection>,
    val tokens: List<ScriptToken>
) {
    val speakableWordCount: Int get() = tokens.size
}

object ScriptParserEngine {

    private val sectionHeaderRegex = Regex("""^\s*\[(?:Section|Секция|Метка|Cue)\s*:\s*(.+?)\]\s*$""", RegexOption.IGNORE_CASE)
    private val bracketOnlySectionRegex = Regex("""^\s*\[([^\]\n]{2,80})\]\s*$""")
    private val fullLineCueRegex = Regex("""^\s*\(([^)\n]{2,220})\)\s*$""")
    private val inlineCueSplitRegex = Regex("""(\([^)\n]{1,160}\))""")
    private val wordRegex = Regex("""[\p{L}\p{N}'’-]+""")

    fun normalizeWord(raw: String): String {
        return raw
            .lowercase(Locale.ROOT)
            .replace('ё', 'е')
            .replace(Regex("""[^\p{L}\p{N}]"""), "")
            .trim()
    }

    fun parse(content: String): ParsedScript {
        val lines = content.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        val blocks = mutableListOf<ScriptBlock>()
        val tokens = mutableListOf<ScriptToken>()
        val rawSections = mutableListOf<Triple<String, Int, Int>>() // title, blockIndex, startTokenIndex

        var currentSectionIndex = -1

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val explicitSection = sectionHeaderRegex.matchEntire(trimmed)
            val simpleSection = if (explicitSection == null) bracketOnlySectionRegex.matchEntire(trimmed) else null
            if (explicitSection != null || simpleSection != null) {
                val title = (explicitSection?.groupValues?.get(1) ?: simpleSection!!.groupValues[1]).trim()
                val blockIdx = blocks.size
                currentSectionIndex = rawSections.size
                rawSections.add(Triple(title, blockIdx, tokens.size))
                blocks.add(
                    ScriptBlock.SectionHeader(
                        index = blockIdx,
                        sectionIndex = currentSectionIndex,
                        title = title
                    )
                )
                continue
            }

            val fullCue = fullLineCueRegex.matchEntire(trimmed)
            if (fullCue != null) {
                blocks.add(
                    ScriptBlock.StageCue(
                        index = blocks.size,
                        text = fullCue.groupValues[1].trim()
                    )
                )
                continue
            }

            // Spoken paragraph (may contain inline parenthetical "(do not read)" cues)
            val blockIdx = blocks.size
            val startTokenIdx = tokens.size
            val spans = mutableListOf<ParagraphSpan>()
            var lastEnd = 0
            val cueMatches = inlineCueSplitRegex.findAll(trimmed)

            fun appendSpokenChunk(chunk: String) {
                if (chunk.isEmpty()) return
                var cursor = 0
                for (wMatch in wordRegex.findAll(chunk)) {
                    if (wMatch.range.first > cursor) {
                        spans.add(ParagraphSpan(chunk.substring(cursor, wMatch.range.first), isCue = false, tokenIndex = null))
                    }
                    val wordText = wMatch.value
                    val norm = normalizeWord(wordText)
                    val tokIdx = if (norm.isNotEmpty()) {
                        val idx = tokens.size
                        tokens.add(
                            ScriptToken(
                                index = idx,
                                displayWord = wordText,
                                normalized = norm,
                                blockIndex = blockIdx,
                                sectionIndex = currentSectionIndex
                            )
                        )
                        idx
                    } else null
                    spans.add(ParagraphSpan(wordText, isCue = false, tokenIndex = tokIdx))
                    cursor = wMatch.range.last + 1
                }
                if (cursor < chunk.length) {
                    spans.add(ParagraphSpan(chunk.substring(cursor), isCue = false, tokenIndex = null))
                }
            }

            for (m in cueMatches) {
                if (m.range.first > lastEnd) {
                    appendSpokenChunk(trimmed.substring(lastEnd, m.range.first))
                }
                spans.add(ParagraphSpan(m.value, isCue = true, tokenIndex = null))
                lastEnd = m.range.last + 1
            }
            if (lastEnd < trimmed.length) {
                appendSpokenChunk(trimmed.substring(lastEnd))
            }

            val endTokenIdx = (tokens.size - 1).coerceAtLeast(startTokenIdx)
            blocks.add(
                ScriptBlock.SpokenParagraph(
                    index = blockIdx,
                    rawText = trimmed,
                    spans = spans,
                    startTokenIndex = startTokenIdx,
                    endTokenIndex = endTokenIdx
                )
            )
        }

        val sections = rawSections.mapIndexed { idx, (title, blockIdx, startTok) ->
            val endTok = if (idx + 1 < rawSections.size) {
                (rawSections[idx + 1].third - 1).coerceAtLeast(startTok)
            } else {
                (tokens.size - 1).coerceAtLeast(startTok)
            }
            ScriptSection(
                index = idx,
                title = title,
                blockIndex = blockIdx,
                startTokenIndex = startTok,
                endTokenIndex = endTok
            )
        }

        return ParsedScript(blocks = blocks, sections = sections, tokens = tokens)
    }

    /**
     * Honest reading time estimate: uses user's calibrated baseline WPM if available,
     * otherwise displays a realistic 120–150 WPM range.
     */
    fun formatReadingTimeEstimate(wordCount: Int, baselineWpm: Float?, isRu: Boolean): String {
        if (wordCount <= 0) return if (isRu) "0 сек" else "0s"
        if (baselineWpm != null && baselineWpm >= 60f) {
            val sec = ((wordCount / baselineWpm) * 60f).roundToInt().coerceAtLeast(1)
            val fmt = formatSeconds(sec, isRu)
            return if (isRu) "~$fmt (${baselineWpm.roundToInt()} сл/мин)" else "~$fmt (${baselineWpm.roundToInt()} WPM)"
        }
        val fastSec = ((wordCount / 150f) * 60f).roundToInt().coerceAtLeast(1)
        val slowSec = ((wordCount / 120f) * 60f).roundToInt().coerceAtLeast(fastSec)
        return "${formatSeconds(fastSec, isRu)}–${formatSeconds(slowSec, isRu)}"
    }

    fun formatSeconds(totalSeconds: Int, isRu: Boolean): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return when {
            m == 0 -> if (isRu) "$s сек" else "${s}s"
            s == 0 -> if (isRu) "$m мин" else "${m}m"
            else -> if (isRu) "$m мин $s с" else "${m}m ${s}s"
        }
    }
}
