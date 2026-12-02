package com.example.data.repository

import android.content.Context
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.ScriptDao
import com.example.data.local.ScriptEntity
import com.example.data.local.ScriptVersionEntity
import com.example.data.local.SessionDao
import com.example.data.local.SessionEventEntity
import com.example.domain.ScriptParserEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class StudioRepository(
    private val context: Context,
    private val scriptDao: ScriptDao,
    private val sessionDao: SessionDao
) {
    val scriptsFlow: Flow<List<ScriptEntity>> = scriptDao.observeAllScripts()
    val sessionsFlow: Flow<List<PracticeSessionEntity>> = sessionDao.observeAllSessions()

    fun observeScript(id: Long): Flow<ScriptEntity?> = scriptDao.observeScriptById(id)

    fun observeVersions(scriptId: Long): Flow<List<ScriptVersionEntity>> =
        scriptDao.observeVersionsForScript(scriptId)

    fun observeSession(sessionId: Long): Flow<PracticeSessionEntity?> =
        sessionDao.observeSessionById(sessionId)

    fun observeEvents(sessionId: Long): Flow<List<SessionEventEntity>> =
        sessionDao.observeEventsForSession(sessionId)

    fun observeSessionsForScript(scriptId: Long): Flow<List<PracticeSessionEntity>> =
        sessionDao.observeSessionsForScript(scriptId)

    suspend fun ensureStarterScriptsSeeded() = withContext(Dispatchers.IO) {
        if (scriptDao.countScripts() > 0) return@withContext
        val now = System.currentTimeMillis()
        val ruNews = """
            [Секция: Открытие выпуска]
            Добрый вечер! В эфире студийный дайджест технологий и медиа.
            (спокойный темп, взгляд прямо в объектив, пауза 1 сек)
            Сегодня расскажем, как подготовить текст для уверенной подачи без единой запинки и зачем ведущим важно измерять собственный ритм речи.

            [Секция: Главная тема]
            Большинство ошибок перед камерой возникает не из-за памяти, а из-за слишком мелкого шрифта и рваной скорости прокрутки.
            Когда взгляд успевает считывать фразу заранее, дыхание становится ровным, а паузы на смысловых границах звучат естественно.
            (лёгкое выделение голосом на слове «естественно»)

            [Секция: Финал и призыв]
            Попробуйте прочитать этот отрывок в авторежиме или включите голосовое следование, а затем откройте отчёт, чтобы увидеть свой реальный темп и паузы.
        """.trimIndent()

        val enPitch = """
            [Section: Opening Hook]
            Good afternoon everyone, and thank you for joining today's product briefing.
            (breathe, steady eye contact near the top camera lens)
            Delivering a clear presentation on camera isn't about sounding robotic — it's about steady pacing, deliberate pauses, and owning every transition.

            [Section: Core Insight]
            Notice how stage cues in parentheses stay muted so your eyes skip them automatically while keeping your timing sharp.
            Use section markers to loop difficult paragraphs until the phrasing feels effortless.

            [Section: Closing]
            When you finish this rehearsal, open the session report to inspect your real words-per-minute pace, pause map, and audio waveform.
        """.trimIndent()

        createScript(
            title = "Новости · Студийный тренировочный выпуск",
            rawContent = ruNews,
            cleanedContent = ruNews,
            language = "ru",
            sourceType = "SAMPLE",
            createdAt = now
        )
        createScript(
            title = "Keynote Pitch · Camera Delivery Drill",
            rawContent = enPitch,
            cleanedContent = enPitch,
            language = "en",
            sourceType = "SAMPLE",
            createdAt = now - 60_000L
        )
    }

    suspend fun createScript(
        title: String,
        rawContent: String,
        cleanedContent: String = rawContent,
        language: String = "ru",
        sourceType: String = "MANUAL",
        createdAt: Long = System.currentTimeMillis()
    ): Long = withContext(Dispatchers.IO) {
        val parsed = ScriptParserEngine.parse(cleanedContent)
        val id = scriptDao.insertScript(
            ScriptEntity(
                title = title.ifBlank { "Untitled Script" },
                rawContent = rawContent,
                cleanedContent = cleanedContent,
                language = language,
                sourceType = sourceType,
                wordCount = parsed.speakableWordCount,
                sectionCount = parsed.sections.size,
                createdAt = createdAt,
                updatedAt = createdAt
            )
        )
        scriptDao.insertVersion(
            ScriptVersionEntity(
                scriptId = id,
                contentSnapshot = cleanedContent,
                changeNote = if (sourceType == "MANUAL") "Initial draft" else "Imported ($sourceType)",
                createdAt = createdAt
            )
        )
        id
    }

    suspend fun updateScript(
        scriptId: Long,
        title: String,
        cleanedContent: String,
        language: String? = null,
        saveVersionNote: String? = null
    ) = withContext(Dispatchers.IO) {
        val existing = scriptDao.getScriptById(scriptId) ?: return@withContext
        val parsed = ScriptParserEngine.parse(cleanedContent)
        val now = System.currentTimeMillis()
        scriptDao.updateScript(
            existing.copy(
                title = title.ifBlank { existing.title },
                cleanedContent = cleanedContent,
                language = language ?: existing.language,
                wordCount = parsed.speakableWordCount,
                sectionCount = parsed.sections.size,
                updatedAt = now
            )
        )
        if (saveVersionNote != null) {
            scriptDao.insertVersion(
                ScriptVersionEntity(
                    scriptId = scriptId,
                    contentSnapshot = cleanedContent,
                    changeNote = saveVersionNote,
                    createdAt = now
                )
            )
        }
    }

    suspend fun duplicateScript(scriptId: Long): Long? = withContext(Dispatchers.IO) {
        val existing = scriptDao.getScriptById(scriptId) ?: return@withContext null
        createScript(
            title = "${existing.title} (Copy)",
            rawContent = existing.rawContent,
            cleanedContent = existing.cleanedContent,
            language = existing.language,
            sourceType = existing.sourceType
        )
    }

    suspend fun renameScript(scriptId: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val existing = scriptDao.getScriptById(scriptId) ?: return@withContext
        scriptDao.updateScript(
            existing.copy(
                title = newTitle.trim().ifBlank { existing.title },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteScript(scriptId: Long) = withContext(Dispatchers.IO) {
        val mediaPaths = sessionDao.getMediaPathsForScript(scriptId)
        mediaPaths.forEach { path -> runCatching { File(path).delete() } }
        scriptDao.deleteScriptById(scriptId)
    }

    suspend fun saveSessionWithEvents(
        session: PracticeSessionEntity,
        events: List<SessionEventEntity>
    ): Long = withContext(Dispatchers.IO) {
        val sessionId = sessionDao.insertSession(session)
        if (events.isNotEmpty()) {
            sessionDao.insertEvents(events.map { it.copy(sessionId = sessionId) })
        }
        sessionId
    }

    suspend fun getPreviousSessionForScript(scriptId: Long, excludeSessionId: Long): PracticeSessionEntity? =
        withContext(Dispatchers.IO) {
            sessionDao.getPreviousSessionForScript(scriptId, excludeSessionId)
        }

    suspend fun toggleEventAnalysisError(eventId: Long, marked: Boolean) = withContext(Dispatchers.IO) {
        sessionDao.setEventAnalysisError(eventId, marked)
    }

    suspend fun deleteSession(sessionId: Long) = withContext(Dispatchers.IO) {
        val session = sessionDao.getSessionById(sessionId)
        session?.mediaFilePath?.let { runCatching { File(it).delete() } }
        sessionDao.deleteSessionById(sessionId)
    }

    suspend fun deleteAllLocalMediaRecordings() = withContext(Dispatchers.IO) {
        sessionDao.getAllMediaPaths().forEach { path -> runCatching { File(path).delete() } }
        val dir = getSessionsMediaDir()
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        sessionDao.clearAllMediaPaths()
    }

    fun getSessionsMediaDir(): File {
        val dir = File(context.filesDir, "sessions")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun buildReportJson(sessionId: Long): String = withContext(Dispatchers.IO) {
        val s = sessionDao.getSessionById(sessionId) ?: return@withContext "{}"
        val events = sessionDao.getEventsForSession(sessionId)
        fun esc(v: String) = v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        val eventsJson = events.joinToString(",\n    ") { e ->
            """{"type":"${e.type}","timestampMs":${e.timestampMs},"durationMs":${e.durationMs},"tokenIndex":${e.tokenIndex},"excerpt":"${esc(e.excerpt)}","confidence":${e.confidence},"markedAsAnalysisError":${e.markedAsAnalysisError}}"""
        }
        """
        {
          "sessionId": ${s.id},
          "scriptTitle": "${esc(s.scriptTitleSnapshot)}",
          "startedAtEpochMs": ${s.startedAt},
          "durationMs": ${s.durationMs},
          "activeSpeechMs": ${s.activeSpeechMs},
          "scrollMode": "${s.scrollMode}",
          "presetLevel": ${s.presetLevel},
          "mediaType": "${s.mediaType}",
          "spokenWordCount": ${s.spokenWordCount},
          "targetWordCount": ${s.targetWordCount},
          "wpmOverall": ${"%.1f".format(s.wpmOverall)},
          "wpmActiveSpeech": ${"%.1f".format(s.wpmActiveSpeech)},
          "longPauseCount": ${s.longPauseCount},
          "longPauseRatio": ${"%.3f".format(s.longPauseRatio)},
          "pauseThresholdMs": ${s.pauseThresholdMs},
          "avgDb": ${"%.1f".format(s.avgDb)},
          "dynamicRangeDb": ${"%.1f".format(s.dynamicRangeDb)},
          "pitchVariabilitySt": ${s.pitchVariabilitySt?.let { "%.2f".format(it) } ?: "null"},
          "medianPitchHz": ${s.medianPitchHz?.let { "%.1f".format(it) } ?: "null"},
          "signalQualityNote": "${esc(s.signalQualityNote)}",
          "events": [
            $eventsJson
          ]
        }
        """.trimIndent()
    }

    suspend fun buildReportCsv(sessionId: Long): String = withContext(Dispatchers.IO) {
        val s = sessionDao.getSessionById(sessionId) ?: return@withContext ""
        val events = sessionDao.getEventsForSession(sessionId)
        val sb = StringBuilder()
        sb.appendLine("metric,value")
        sb.appendLine("script_title,\"${s.scriptTitleSnapshot.replace("\"", "\"\"")}\"")
        sb.appendLine("duration_ms,${s.durationMs}")
        sb.appendLine("active_speech_ms,${s.activeSpeechMs}")
        sb.appendLine("scroll_mode,${s.scrollMode}")
        sb.appendLine("spoken_words,${s.spokenWordCount}")
        sb.appendLine("wpm_overall,${"%.1f".format(s.wpmOverall)}")
        sb.appendLine("wpm_active_speech,${"%.1f".format(s.wpmActiveSpeech)}")
        sb.appendLine("long_pause_count,${s.longPauseCount}")
        sb.appendLine("long_pause_ratio,${"%.3f".format(s.longPauseRatio)}")
        sb.appendLine("avg_db,${"%.1f".format(s.avgDb)}")
        sb.appendLine("dynamic_range_db,${"%.1f".format(s.dynamicRangeDb)}")
        sb.appendLine("pitch_variability_st,${s.pitchVariabilitySt ?: ""}")
        sb.appendLine()
        sb.appendLine("event_type,timestamp_ms,duration_ms,token_index,confidence,marked_error,excerpt")
        events.forEach { e ->
            sb.appendLine("${e.type},${e.timestampMs},${e.durationMs},${e.tokenIndex},${e.confidence},${e.markedAsAnalysisError},\"${e.excerpt.replace("\"", "\"\"")}\"")
        }
        sb.toString()
    }
}
