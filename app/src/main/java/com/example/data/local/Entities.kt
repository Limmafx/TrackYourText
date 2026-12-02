package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ScrollMode(val key: String) {
    MANUAL("manual"),
    AUTO("auto"),
    VOICE("voice");

    companion object {
        fun fromKey(key: String): ScrollMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class MediaCaptureType(val key: String) {
    NONE("none"),
    AUDIO("audio"),
    VIDEO("video");

    companion object {
        fun fromKey(key: String): MediaCaptureType =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class SessionEventType(val key: String) {
    LONG_PAUSE("long_pause"),
    POSSIBLE_REPEAT("possible_repeat"),
    POSSIBLE_SKIP("possible_skip"),
    SECTION_MARK("section_mark"),
    MANUAL_OVERRIDE("manual_override"),
    POSITION_LOST("position_lost");

    companion object {
        fun fromKey(key: String): SessionEventType =
            entries.firstOrNull { it.key == key } ?: LONG_PAUSE
    }
}

enum class DisplayProfilePreset(
    val key: String,
    val fontSizeSp: Float,
    val lineHeightMultiplier: Float,
    val columnWidthFraction: Float,
    val guideHeightFraction: Float,
    val mirrorHorizontal: Boolean,
    val mirrorVertical: Boolean
) {
    HANDHELD("handheld", 30f, 1.42f, 0.92f, 0.28f, false, false),
    TRIPOD_2M("tripod_2m", 46f, 1.48f, 0.86f, 0.32f, false, false),
    TABLET("tablet", 40f, 1.45f, 0.72f, 0.34f, false, false),
    GLASS_RIG("glass_rig", 48f, 1.50f, 0.84f, 0.35f, true, false);

    companion object {
        fun fromKey(key: String): DisplayProfilePreset =
            entries.firstOrNull { it.key == key } ?: HANDHELD
    }
}

enum class TrainingLevel(val level: Int) {
    FREE(1),
    RHYTHM(2),
    TIMING(3),
    BROADCAST(4);

    companion object {
        fun fromLevel(level: Int): TrainingLevel =
            entries.firstOrNull { it.level == level } ?: FREE
    }
}

enum class PrompterThemeMode(val key: String) {
    OLED_BLACK("oled_black"),
    SOFT_DARK("soft_dark"),
    HIGH_LIGHT("high_light");

    companion object {
        fun fromKey(key: String): PrompterThemeMode =
            entries.firstOrNull { it.key == key } ?: OLED_BLACK
    }
}

enum class VolumeKeyAction(val key: String) {
    PLAY_PAUSE("play_pause"),
    SPEED("speed"),
    OFF("off");

    companion object {
        fun fromKey(key: String): VolumeKeyAction =
            entries.firstOrNull { it.key == key } ?: PLAY_PAUSE
    }
}

@Entity(tableName = "scripts")
data class ScriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val rawContent: String,
    val cleanedContent: String,
    val language: String = "ru",
    val sourceType: String = "MANUAL",
    val wordCount: Int = 0,
    val sectionCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "script_versions",
    foreignKeys = [
        ForeignKey(
            entity = ScriptEntity::class,
            parentColumns = ["id"],
            childColumns = ["scriptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("scriptId")]
)
data class ScriptVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scriptId: Long,
    val contentSnapshot: String,
    val changeNote: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "practice_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ScriptEntity::class,
            parentColumns = ["id"],
            childColumns = ["scriptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("scriptId"), Index("startedAt")]
)
data class PracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scriptId: Long,
    val scriptTitleSnapshot: String,
    val startedAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val activeSpeechMs: Long = 0L,
    val scrollMode: String = ScrollMode.AUTO.key,
    val presetLevel: Int = 1,
    val mediaType: String = MediaCaptureType.NONE.key,
    val mediaFilePath: String? = null,
    val spokenWordCount: Int = 0,
    val targetWordCount: Int = 0,
    val wpmOverall: Float = 0f,
    val wpmActiveSpeech: Float = 0f,
    val longPauseCount: Int = 0,
    val longPauseRatio: Float = 0f,
    val pauseThresholdMs: Long = 1500L,
    val avgDb: Float = -60f,
    val dynamicRangeDb: Float = 0f,
    val pitchVariabilitySt: Float? = null,
    val medianPitchHz: Float? = null,
    val signalQualityNote: String = "",
    val waveformCsv: String = "",
    val transcriptText: String = ""
)

@Entity(
    tableName = "session_events",
    foreignKeys = [
        ForeignKey(
            entity = PracticeSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class SessionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val type: String,
    val timestampMs: Long,
    val durationMs: Long = 0L,
    val tokenIndex: Int = 0,
    val excerpt: String = "",
    val confidence: Float = 1f,
    val markedAsAnalysisError: Boolean = false
)
