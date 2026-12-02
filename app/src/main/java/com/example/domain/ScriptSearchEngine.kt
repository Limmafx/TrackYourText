package com.example.domain

/**
 * Represents a single Word-style match inside a rendered [ScriptBlock].
 * [startCharInBlock] and [endCharInBlock] are exact character offsets into the
 * rendered block text so Jetpack Compose can highlight the exact word/phrase
 * and query [androidx.compose.ui.text.TextLayoutResult.getLineForOffset] to scroll precisely to it.
 */
data class ScriptSearchMatch(
    val matchIndex: Int,
    val blockIndex: Int,
    val startCharInBlock: Int,
    val endCharInBlock: Int,
    val firstTokenIndex: Int?
)

/**
 * Pure, deterministic engine for Word-style script search (find + Prev/Next navigation)
 * and seamless circular endless scroll wrap math.
 */
object ScriptSearchEngine {

    /**
     * 1-to-1 character normalization (preserves exact string length & character indices):
     * lowercases characters and normalizes Russian 'ё'/'Ё' to 'е'.
     */
    fun normalizePreservingIndices(text: String): String {
        if (text.isEmpty()) return ""
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val lower = ch.lowercaseChar()
            sb.append(if (lower == 'ё') 'е' else lower)
        }
        return sb.toString()
    }

    /**
     * Finds every non-overlapping case-insensitive occurrence of [query] across all visible
     * blocks of [parsed]. Supports single words, multi-word phrases, and full sentences.
     */
    fun findMatches(
        parsed: ParsedScript,
        query: String,
        hideCuesAndHeaders: Boolean = false
    ): List<ScriptSearchMatch> {
        val cleanQuery = normalizePreservingIndices(query.trim())
        if (cleanQuery.isEmpty()) return emptyList()

        val results = mutableListOf<ScriptSearchMatch>()
        for (block in parsed.blocks) {
            when (block) {
                is ScriptBlock.SectionHeader -> {
                    if (hideCuesAndHeaders) continue
                    val normTitle = normalizePreservingIndices(block.title)
                    val firstTok = parsed.sections.getOrNull(block.sectionIndex)?.startTokenIndex
                    collectOccurrences(
                        normalizedHaystack = normTitle,
                        normalizedNeedle = cleanQuery,
                        blockIndex = block.index,
                        tokenResolver = { _, _ -> firstTok },
                        out = results
                    )
                }

                is ScriptBlock.StageCue -> {
                    if (hideCuesAndHeaders) continue
                    val normCue = normalizePreservingIndices(block.text)
                    collectOccurrences(
                        normalizedHaystack = normCue,
                        normalizedNeedle = cleanQuery,
                        blockIndex = block.index,
                        tokenResolver = { _, _ -> null },
                        out = results
                    )
                }

                is ScriptBlock.SpokenParagraph -> {
                    // Build exact rendered text matching PrompterScreen's AnnotatedString
                    val rendered = StringBuilder()
                    val spanRanges = mutableListOf<Triple<Int, Int, Int?>>() // start, end, tokenIndex
                    for (span in block.spans) {
                        if (span.isCue && hideCuesAndHeaders) continue
                        val start = rendered.length
                        rendered.append(span.text)
                        val end = rendered.length
                        if (span.tokenIndex != null) {
                            spanRanges.add(Triple(start, end, span.tokenIndex))
                        }
                    }
                    val normParagraph = normalizePreservingIndices(rendered.toString())
                    collectOccurrences(
                        normalizedHaystack = normParagraph,
                        normalizedNeedle = cleanQuery,
                        blockIndex = block.index,
                        tokenResolver = { matchStart, matchEnd ->
                            spanRanges.firstOrNull { (s, e, _) ->
                                e > matchStart && s < matchEnd
                            }?.third ?: spanRanges.lastOrNull { (s, _, _) ->
                                s <= matchStart
                            }?.third ?: block.startTokenIndex
                        },
                        out = results
                    )
                }
            }
        }
        return results
    }

    private inline fun collectOccurrences(
        normalizedHaystack: String,
        normalizedNeedle: String,
        blockIndex: Int,
        tokenResolver: (startChar: Int, endChar: Int) -> Int?,
        out: MutableList<ScriptSearchMatch>
    ) {
        if (normalizedHaystack.isEmpty() || normalizedNeedle.isEmpty()) return
        var searchFrom = 0
        while (searchFrom <= normalizedHaystack.length - normalizedNeedle.length) {
            val foundAt = normalizedHaystack.indexOf(normalizedNeedle, startIndex = searchFrom)
            if (foundAt < 0) break
            val endAt = foundAt + normalizedNeedle.length
            out.add(
                ScriptSearchMatch(
                    matchIndex = out.size,
                    blockIndex = blockIndex,
                    startCharInBlock = foundAt,
                    endCharInBlock = endAt,
                    firstTokenIndex = tokenResolver(foundAt, endAt)
                )
            )
            searchFrom = endAt
        }
    }

    /**
     * Word-style Up/Down match stepping with wrap-around.
     * Returns -1 if [totalMatches] <= 0.
     */
    fun stepMatchIndex(currentIndex: Int, totalMatches: Int, delta: Int): Int {
        if (totalMatches <= 0) return -1
        if (currentIndex !in 0 until totalMatches) {
            return if (delta >= 0) 0 else totalMatches - 1
        }
        val shifted = (currentIndex + delta) % totalMatches
        return if (shifted < 0) shifted + totalMatches else shifted
    }

    /**
     * Computes seamless wrapped scroll offset when circular endless looping passes [loopSpanPx].
     */
    fun computeCircularWrapOffset(scrollY: Float, loopSpanPx: Float): Float {
        if (loopSpanPx <= 1f || scrollY < loopSpanPx) return scrollY.coerceAtLeast(0f)
        val wrapped = scrollY % loopSpanPx
        return if (wrapped < 0f) wrapped + loopSpanPx else wrapped
    }
}
