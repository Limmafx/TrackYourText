package com.example.domain

import com.example.data.local.SessionEventEntity
import com.example.data.local.SessionEventType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed interface AlignmentUpdate {
    data class Matched(
        val tokenIndex: Int,
        val confidence: Float
    ) : AlignmentUpdate

    data class Uncertain(
        val consecutiveMisses: Int,
        val lastKnownTokenIndex: Int
    ) : AlignmentUpdate
}

/**
 * Sliding-window token aligner with hysteresis, jump-limiting, and personal glossary normalization.
 * Never allows abrupt single-word jumps; freezes on uncertainty until confident re-lock or manual override.
 */
class SpeechAlignerEngine(
    private val scriptTokens: List<ScriptToken>,
    personalGlossary: List<String> = emptyList()
) {
    private val glossaryNormalized: Set<String> = personalGlossary
        .map { ScriptParserEngine.normalizeWord(it) }
        .filter { it.length >= 3 }
        .toSet()

    private var currentTokenIndex: Int = 0
    private var consecutiveMisses: Int = 0
    private var pendingJumpCandidate: Int? = null

    fun resetTo(tokenIndex: Int) {
        currentTokenIndex = tokenIndex.coerceIn(0, (scriptTokens.size - 1).coerceAtLeast(0))
        consecutiveMisses = 0
        pendingJumpCandidate = null
    }

    fun currentPosition(): Int = currentTokenIndex

    fun alignHypothesis(hypothesisText: String): AlignmentUpdate {
        if (scriptTokens.isEmpty()) return AlignmentUpdate.Matched(0, 1f)
        val spokenWords = hypothesisText
            .split(Regex("""\s+"""))
            .map { ScriptParserEngine.normalizeWord(it) }
            .filter { it.isNotEmpty() }
        if (spokenWords.isEmpty()) {
            return AlignmentUpdate.Matched(currentTokenIndex, 0.5f)
        }

        // Examine the last 3–5 spoken words against a forward sliding window
        val tail = spokenWords.takeLast(min(5, spokenWords.size))
        val windowStart = (currentTokenIndex - 3).coerceAtLeast(0)
        val windowEnd = (currentTokenIndex + 22).coerceAtMost(scriptTokens.size - 1)

        var bestIndex = -1
        var bestScore = 0f

        for (candidateEnd in windowStart..windowEnd) {
            var matchedWeight = 0f
            var totalWeight = 0f
            val tailLen = tail.size
            for (k in 0 until tailLen) {
                val spoken = tail[tailLen - 1 - k]
                val scriptPos = candidateEnd - k
                if (scriptPos < 0 || scriptPos >= scriptTokens.size) continue
                val expected = scriptTokens[scriptPos].normalized
                val weight = if (k == 0) 1.5f else 1.0f
                val glossaryBoost = if (expected in glossaryNormalized) 1.25f else 1.0f
                totalWeight += weight * glossaryBoost
                val sim = wordSimilarity(spoken, expected)
                if (sim >= 0.72f) {
                    matchedWeight += sim * weight * glossaryBoost
                }
            }
            if (totalWeight > 0f) {
                val score = matchedWeight / totalWeight
                // Prefer modest forward progression over big backward or huge forward leaps
                val distancePenalty = when {
                    candidateEnd < currentTokenIndex -> 0.14f
                    candidateEnd - currentTokenIndex > 10 -> 0.10f
                    else -> 0f
                }
                val adjusted = score - distancePenalty
                if (adjusted > bestScore) {
                    bestScore = adjusted
                    bestIndex = candidateEnd
                }
            }
        }

        if (bestIndex >= 0 && bestScore >= 0.58f) {
            val delta = bestIndex - currentTokenIndex
            // Jump-limiting hysteresis: forward jump > 8 tokens requires 2 consecutive confirmations
            if (delta > 8) {
                val prevCandidate = pendingJumpCandidate
                if (prevCandidate != null && abs(prevCandidate - bestIndex) <= 3) {
                    currentTokenIndex = bestIndex
                    pendingJumpCandidate = null
                    consecutiveMisses = 0
                    return AlignmentUpdate.Matched(currentTokenIndex, bestScore.coerceIn(0f, 1f))
                } else {
                    pendingJumpCandidate = bestIndex
                    return AlignmentUpdate.Matched(currentTokenIndex, 0.5f)
                }
            }
            pendingJumpCandidate = null
            if (bestIndex >= currentTokenIndex || delta >= -2) {
                currentTokenIndex = bestIndex
            }
            consecutiveMisses = 0
            return AlignmentUpdate.Matched(currentTokenIndex, bestScore.coerceIn(0f, 1f))
        }

        consecutiveMisses++
        return AlignmentUpdate.Uncertain(
            consecutiveMisses = consecutiveMisses,
            lastKnownTokenIndex = currentTokenIndex
        )
    }

    companion object {
        fun wordSimilarity(a: String, b: String): Float {
            if (a == b) return 1f
            if (a.isEmpty() || b.isEmpty()) return 0f
            val maxLen = max(a.length, b.length)
            if (maxLen <= 2) return if (a == b) 1f else 0f
            val dist = levenshtein(a, b)
            return (1f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
        }

        private fun levenshtein(a: String, b: String): Int {
            val m = a.length
            val n = b.length
            val prev = IntArray(n + 1) { it }
            val curr = IntArray(n + 1)
            for (i in 1..m) {
                curr[0] = i
                for (j in 1..n) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                }
                System.arraycopy(curr, 0, prev, 0, n + 1)
            }
            return prev[n]
        }

        /**
         * Post-session comparison between script tokens and recognized transcript words.
         * Produces verifiable POSSIBLE_REPEAT and POSSIBLE_SKIP events with confidence scores.
         */
        fun detectTranscriptAnomalies(
            scriptTokens: List<ScriptToken>,
            transcriptText: String,
            sessionDurationMs: Long
        ): List<SessionEventEntity> {
            val spoken = transcriptText
                .split(Regex("""\s+"""))
                .map { ScriptParserEngine.normalizeWord(it) }
                .filter { it.length >= 2 }
            if (spoken.size < 4 || scriptTokens.size < 4 || sessionDurationMs <= 0L) return emptyList()

            val events = mutableListOf<SessionEventEntity>()

            // 1. Detect immediate word repetitions (e.g. "сегодня сегодня")
            for (i in 1 until spoken.size) {
                if (spoken[i] == spoken[i - 1] && spoken[i].length >= 3) {
                    val approxTime = ((i.toFloat() / spoken.size) * sessionDurationMs).toLong()
                    events.add(
                        SessionEventEntity(
                            sessionId = 0L,
                            type = SessionEventType.POSSIBLE_REPEAT.key,
                            timestampMs = approxTime,
                            durationMs = 0L,
                            tokenIndex = ((i.toFloat() / spoken.size) * scriptTokens.size).toInt()
                                .coerceIn(0, scriptTokens.lastIndex),
                            excerpt = "${spoken[i - 1]} → ${spoken[i]}",
                            confidence = 0.84f
                        )
                    )
                }
            }

            // 2. Detect multi-word skips via greedy forward matching
            var scriptCursor = 0
            for (i in spoken.indices) {
                val w = spoken[i]
                var foundAt = -1
                val limit = (scriptCursor + 10).coerceAtMost(scriptTokens.lastIndex)
                for (j in scriptCursor..limit) {
                    if (wordSimilarity(w, scriptTokens[j].normalized) >= 0.78f) {
                        foundAt = j
                        break
                    }
                }
                if (foundAt >= 0) {
                    val skipped = foundAt - scriptCursor
                    if (skipped >= 3) {
                        val approxTime = ((i.toFloat() / spoken.size) * sessionDurationMs).toLong()
                        val skippedSnippet = scriptTokens
                            .subList(scriptCursor, foundAt)
                            .joinToString(" ") { it.displayWord }
                        events.add(
                            SessionEventEntity(
                                sessionId = 0L,
                                type = SessionEventType.POSSIBLE_SKIP.key,
                                timestampMs = approxTime,
                                durationMs = 0L,
                                tokenIndex = scriptCursor,
                                excerpt = skippedSnippet,
                                confidence = 0.72f
                            )
                        )
                    }
                    scriptCursor = foundAt + 1
                }
                if (scriptCursor >= scriptTokens.size) break
            }

            return events.take(25)
        }
    }
}
