package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScriptDao {
    @Query("SELECT * FROM scripts ORDER BY updatedAt DESC")
    fun observeAllScripts(): Flow<List<ScriptEntity>>

    @Query("SELECT * FROM scripts WHERE id = :id")
    fun observeScriptById(id: Long): Flow<ScriptEntity?>

    @Query("SELECT * FROM scripts WHERE id = :id")
    suspend fun getScriptById(id: Long): ScriptEntity?

    @Query("SELECT COUNT(*) FROM scripts")
    suspend fun countScripts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScript(script: ScriptEntity): Long

    @Update
    suspend fun updateScript(script: ScriptEntity)

    @Query("DELETE FROM scripts WHERE id = :id")
    suspend fun deleteScriptById(id: Long)

    @Query("SELECT * FROM script_versions WHERE scriptId = :scriptId ORDER BY createdAt DESC LIMIT 30")
    fun observeVersionsForScript(scriptId: Long): Flow<List<ScriptVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: ScriptVersionEntity): Long
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM practice_sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<PracticeSessionEntity>>

    @Query("SELECT * FROM practice_sessions WHERE scriptId = :scriptId ORDER BY startedAt DESC")
    fun observeSessionsForScript(scriptId: Long): Flow<List<PracticeSessionEntity>>

    @Query("SELECT * FROM practice_sessions WHERE id = :id")
    fun observeSessionById(id: Long): Flow<PracticeSessionEntity?>

    @Query("SELECT * FROM practice_sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): PracticeSessionEntity?

    @Query("SELECT * FROM practice_sessions WHERE scriptId = :scriptId AND id != :excludeId ORDER BY startedAt DESC LIMIT 1")
    suspend fun getPreviousSessionForScript(scriptId: Long, excludeId: Long): PracticeSessionEntity?

    @Query("SELECT mediaFilePath FROM practice_sessions WHERE scriptId = :scriptId AND mediaFilePath IS NOT NULL")
    suspend fun getMediaPathsForScript(scriptId: Long): List<String>

    @Query("SELECT mediaFilePath FROM practice_sessions WHERE mediaFilePath IS NOT NULL")
    suspend fun getAllMediaPaths(): List<String>

    @Query("UPDATE practice_sessions SET mediaFilePath = NULL, mediaType = 'none'")
    suspend fun clearAllMediaPaths()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: PracticeSessionEntity): Long

    @Query("DELETE FROM practice_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("SELECT * FROM session_events WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeEventsForSession(sessionId: Long): Flow<List<SessionEventEntity>>

    @Query("SELECT * FROM session_events WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getEventsForSession(sessionId: Long): List<SessionEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<SessionEventEntity>)

    @Query("UPDATE session_events SET markedAsAnalysisError = :marked WHERE id = :eventId")
    suspend fun setEventAnalysisError(eventId: Long, marked: Boolean)
}
