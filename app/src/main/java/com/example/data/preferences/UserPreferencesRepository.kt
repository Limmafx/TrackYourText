package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import com.example.data.local.DisplayProfilePreset
import com.example.data.local.PrompterThemeMode
import com.example.data.local.ScrollMode
import com.example.data.local.TrainingLevel
import com.example.data.local.VolumeKeyAction
import com.example.ui.theme.EditorThemeMode
import com.example.ui.theme.PrompterFontChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "studioprompt_prefs")

data class UserPreferences(
    val language: AppLanguage = AppLanguage.defaultForSystem(),
    val editorTheme: EditorThemeMode = EditorThemeMode.DARK,
    val prompterTheme: PrompterThemeMode = PrompterThemeMode.OLED_BLACK,
    val displayProfile: DisplayProfilePreset = DisplayProfilePreset.HANDHELD,
    val fontChoice: PrompterFontChoice = PrompterFontChoice.INTER,
    val fontSizeSp: Float = 32f,
    val lineSpacingMultiplier: Float = 1.44f,
    val columnWidthFraction: Float = 0.90f,
    val guideHeightFraction: Float = 0.30f,
    val guideLineThicknessDp: Float = 3.5f,
    val guideLineAlpha: Float = 0.85f,
    val guideLineColorKey: String = "crimson", // crimson, blue, emerald, amber, white
    val guideBandStyle: Boolean = false,
    val dimOutsideGuide: Boolean = true,
    val mirrorHorizontal: Boolean = false,
    val mirrorVertical: Boolean = false,
    val countdownEnabled: Boolean = true,
    val countdownSeconds: Int = 3,
    val autoAdaptDisplay: Boolean = true,
    val cameraOverlayDim: Float = 0.58f,
    val defaultScrollMode: ScrollMode = ScrollMode.AUTO,
    val trainingLevel: TrainingLevel = TrainingLevel.FREE,
    val targetWpm: Int = 135,
    val autoScrollSpeedPxPerSec: Float = 68f,
    // Endless / Circular Loop Mode
    val circularLoopEnabled: Boolean = false,
    // Progressive / Ramp-Up Speed Mode
    val rampSpeedEnabled: Boolean = false,
    val rampMode: String = "auto", // "auto" or "manual"
    val rampStepPxPerSec: Float = 6f,
    val rampIntervalSec: Int = 10,
    val rampMaxSpeedPxPerSec: Float = 160f,
    // Controls & audio
    val longPauseThresholdMs: Long = 1500L,
    val volumeKeyAction: VolumeKeyAction = VolumeKeyAction.PLAY_PAUSE,
    val speechLocaleTag: String = "ru-RU",
    val dontStoreRecordings: Boolean = false,
    // Optional Local On-Device Gemini Nano (Galaxy S26 Ultra / AICore)
    val geminiNanoEnabled: Boolean = false,
    // Calibration baseline
    val isCalibrated: Boolean = false,
    val baselineWpm: Float = 0f,
    val baselineMedianPitchHz: Float = 0f,
    val baselineNoiseFloorDb: Float = -55f,
    val personalGlossary: List<String> = emptyList(),
    val completedWarmupCount: Int = 0,
    // Experimental On-Device Eye-Gaze Scroll Control (ML Kit Face Detection + Iris)
    val eyeTrackingEnabled: Boolean = false,
    val eyeTrackingSensitivity: Float = 1.0f,
    val eyeTrackingPauseOnLookAway: Boolean = true,
    val eyeTrackingShowHud: Boolean = true
) {
    val effectiveCountdownSeconds: Int
        get() = if (countdownEnabled) countdownSeconds.coerceIn(1, 15) else 0
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val EDITOR_THEME = stringPreferencesKey("editor_theme")
        val PROMPTER_THEME = stringPreferencesKey("prompter_theme")
        val DISPLAY_PROFILE = stringPreferencesKey("display_profile")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val COLUMN_WIDTH = floatPreferencesKey("column_width")
        val GUIDE_HEIGHT = floatPreferencesKey("guide_height")
        val GUIDE_THICKNESS_DP = floatPreferencesKey("guide_thickness_dp")
        val GUIDE_ALPHA = floatPreferencesKey("guide_alpha")
        val GUIDE_COLOR = stringPreferencesKey("guide_color")
        val GUIDE_BAND_STYLE = booleanPreferencesKey("guide_band_style")
        val DIM_OUTSIDE_GUIDE = booleanPreferencesKey("dim_outside_guide")
        val MIRROR_H = booleanPreferencesKey("mirror_h")
        val MIRROR_V = booleanPreferencesKey("mirror_v")
        val COUNTDOWN_ENABLED = booleanPreferencesKey("countdown_enabled")
        val COUNTDOWN_SEC = intPreferencesKey("countdown_sec")
        val AUTO_ADAPT_DISPLAY = booleanPreferencesKey("auto_adapt_display")
        val CAMERA_DIM = floatPreferencesKey("camera_dim")
        val DEFAULT_SCROLL_MODE = stringPreferencesKey("default_scroll_mode")
        val TRAINING_LEVEL = intPreferencesKey("training_level")
        val TARGET_WPM = intPreferencesKey("target_wpm")
        val SCROLL_SPEED_PX = floatPreferencesKey("scroll_speed_px")
        val CIRCULAR_LOOP_ENABLED = booleanPreferencesKey("circular_loop_enabled")
        val RAMP_ENABLED = booleanPreferencesKey("ramp_enabled")
        val RAMP_MODE = stringPreferencesKey("ramp_mode")
        val RAMP_STEP_PX = floatPreferencesKey("ramp_step_px")
        val RAMP_INTERVAL_SEC = intPreferencesKey("ramp_interval_sec")
        val RAMP_MAX_SPEED_PX = floatPreferencesKey("ramp_max_speed_px")
        val PAUSE_THRESHOLD_MS = longPreferencesKey("pause_threshold_ms")
        val VOLUME_KEY_ACTION = stringPreferencesKey("volume_key_action")
        val SPEECH_LOCALE = stringPreferencesKey("speech_locale")
        val DONT_STORE_REC = booleanPreferencesKey("dont_store_rec")
        val GEMINI_NANO_ENABLED = booleanPreferencesKey("gemini_nano_enabled")
        val IS_CALIBRATED = booleanPreferencesKey("is_calibrated")
        val BASELINE_WPM = floatPreferencesKey("baseline_wpm")
        val BASELINE_PITCH_HZ = floatPreferencesKey("baseline_pitch_hz")
        val BASELINE_NOISE_DB = floatPreferencesKey("baseline_noise_db")
        val GLOSSARY = stringPreferencesKey("personal_glossary")
        val COMPLETED_WARMUPS = intPreferencesKey("completed_warmups")
        val EYE_TRACKING_ENABLED = booleanPreferencesKey("eye_tracking_enabled")
        val EYE_TRACKING_SENSITIVITY = floatPreferencesKey("eye_tracking_sensitivity")
        val EYE_TRACKING_PAUSE_AWAY = booleanPreferencesKey("eye_tracking_pause_away")
        val EYE_TRACKING_SHOW_HUD = booleanPreferencesKey("eye_tracking_show_hud")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { p ->
            val defaultLang = AppLanguage.defaultForSystem()
            val lang = p[Keys.LANGUAGE]?.let { AppLanguage.fromCode(it) } ?: defaultLang
            val rawCountdownSec = p[Keys.COUNTDOWN_SEC]
            val countdownEnabled = p[Keys.COUNTDOWN_ENABLED] ?: (rawCountdownSec != 0)
            val countdownSeconds = (rawCountdownSec?.takeIf { it > 0 } ?: 3).coerceIn(1, 15)
            UserPreferences(
                language = lang,
                editorTheme = EditorThemeMode.fromKey(p[Keys.EDITOR_THEME] ?: EditorThemeMode.DARK.key),
                prompterTheme = PrompterThemeMode.fromKey(p[Keys.PROMPTER_THEME] ?: PrompterThemeMode.OLED_BLACK.key),
                displayProfile = DisplayProfilePreset.fromKey(p[Keys.DISPLAY_PROFILE] ?: DisplayProfilePreset.HANDHELD.key),
                fontChoice = PrompterFontChoice.fromKey(p[Keys.FONT_CHOICE] ?: PrompterFontChoice.INTER.key),
                fontSizeSp = (p[Keys.FONT_SIZE_SP] ?: 32f).coerceIn(18f, 72f),
                lineSpacingMultiplier = (p[Keys.LINE_SPACING] ?: 1.44f).coerceIn(1.1f, 2.2f),
                columnWidthFraction = (p[Keys.COLUMN_WIDTH] ?: 0.90f).coerceIn(0.45f, 1.0f),
                guideHeightFraction = (p[Keys.GUIDE_HEIGHT] ?: 0.30f).coerceIn(0.15f, 0.60f),
                guideLineThicknessDp = (p[Keys.GUIDE_THICKNESS_DP] ?: 3.5f).coerceIn(1f, 10f),
                guideLineAlpha = (p[Keys.GUIDE_ALPHA] ?: 0.85f).coerceIn(0.20f, 1.0f),
                guideLineColorKey = p[Keys.GUIDE_COLOR] ?: "crimson",
                guideBandStyle = p[Keys.GUIDE_BAND_STYLE] ?: false,
                dimOutsideGuide = p[Keys.DIM_OUTSIDE_GUIDE] ?: true,
                mirrorHorizontal = p[Keys.MIRROR_H] ?: false,
                mirrorVertical = p[Keys.MIRROR_V] ?: false,
                countdownEnabled = countdownEnabled,
                countdownSeconds = countdownSeconds,
                autoAdaptDisplay = p[Keys.AUTO_ADAPT_DISPLAY] ?: true,
                cameraOverlayDim = (p[Keys.CAMERA_DIM] ?: 0.58f).coerceIn(0.15f, 0.90f),
                defaultScrollMode = ScrollMode.fromKey(p[Keys.DEFAULT_SCROLL_MODE] ?: ScrollMode.AUTO.key),
                trainingLevel = TrainingLevel.fromLevel(p[Keys.TRAINING_LEVEL] ?: 1),
                targetWpm = (p[Keys.TARGET_WPM] ?: 135).coerceIn(70, 240),
                autoScrollSpeedPxPerSec = (p[Keys.SCROLL_SPEED_PX] ?: 68f).coerceIn(18f, 260f),
                circularLoopEnabled = p[Keys.CIRCULAR_LOOP_ENABLED] ?: false,
                rampSpeedEnabled = p[Keys.RAMP_ENABLED] ?: false,
                rampMode = p[Keys.RAMP_MODE]?.takeIf { it == "auto" || it == "manual" } ?: "auto",
                rampStepPxPerSec = (p[Keys.RAMP_STEP_PX] ?: 6f).coerceIn(1f, 30f),
                rampIntervalSec = (p[Keys.RAMP_INTERVAL_SEC] ?: 10).coerceIn(3, 60),
                rampMaxSpeedPxPerSec = (p[Keys.RAMP_MAX_SPEED_PX] ?: 160f).coerceIn(40f, 260f),
                longPauseThresholdMs = (p[Keys.PAUSE_THRESHOLD_MS] ?: 1500L).coerceIn(600L, 4000L),
                volumeKeyAction = VolumeKeyAction.fromKey(p[Keys.VOLUME_KEY_ACTION] ?: VolumeKeyAction.PLAY_PAUSE.key),
                speechLocaleTag = p[Keys.SPEECH_LOCALE] ?: lang.defaultSpeechLocale,
                dontStoreRecordings = p[Keys.DONT_STORE_REC] ?: false,
                geminiNanoEnabled = p[Keys.GEMINI_NANO_ENABLED] ?: false,
                isCalibrated = p[Keys.IS_CALIBRATED] ?: false,
                baselineWpm = p[Keys.BASELINE_WPM] ?: 0f,
                baselineMedianPitchHz = p[Keys.BASELINE_PITCH_HZ] ?: 0f,
                baselineNoiseFloorDb = p[Keys.BASELINE_NOISE_DB] ?: -55f,
                personalGlossary = (p[Keys.GLOSSARY] ?: "")
                    .split("\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() },
                completedWarmupCount = p[Keys.COMPLETED_WARMUPS] ?: 0,
                eyeTrackingEnabled = p[Keys.EYE_TRACKING_ENABLED] ?: false,
                eyeTrackingSensitivity = (p[Keys.EYE_TRACKING_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 2.0f),
                eyeTrackingPauseOnLookAway = p[Keys.EYE_TRACKING_PAUSE_AWAY] ?: true,
                eyeTrackingShowHud = p[Keys.EYE_TRACKING_SHOW_HUD] ?: true
            )
        }

    suspend fun updateLanguage(language: AppLanguage) {
        context.dataStore.edit {
            it[Keys.LANGUAGE] = language.code
            it[Keys.SPEECH_LOCALE] = language.defaultSpeechLocale
        }
    }

    suspend fun updateEditorTheme(mode: EditorThemeMode) {
        context.dataStore.edit { it[Keys.EDITOR_THEME] = mode.key }
    }

    suspend fun updatePrompterTheme(mode: PrompterThemeMode) {
        context.dataStore.edit { it[Keys.PROMPTER_THEME] = mode.key }
    }

    suspend fun applyDisplayProfile(profile: DisplayProfilePreset) {
        context.dataStore.edit {
            it[Keys.DISPLAY_PROFILE] = profile.key
            it[Keys.FONT_SIZE_SP] = profile.fontSizeSp
            it[Keys.LINE_SPACING] = profile.lineHeightMultiplier
            it[Keys.COLUMN_WIDTH] = profile.columnWidthFraction
            it[Keys.GUIDE_HEIGHT] = profile.guideHeightFraction
            it[Keys.MIRROR_H] = profile.mirrorHorizontal
            it[Keys.MIRROR_V] = profile.mirrorVertical
        }
    }

    suspend fun updateTypography(
        fontChoice: PrompterFontChoice? = null,
        fontSizeSp: Float? = null,
        lineSpacing: Float? = null,
        columnWidth: Float? = null,
        guideHeight: Float? = null,
        guideThicknessDp: Float? = null,
        guideAlpha: Float? = null,
        guideColorKey: String? = null,
        guideBandStyle: Boolean? = null,
        dimOutsideGuide: Boolean? = null,
        mirrorH: Boolean? = null,
        mirrorV: Boolean? = null,
        countdownEnabled: Boolean? = null,
        countdownSec: Int? = null,
        autoAdaptDisplay: Boolean? = null,
        cameraDim: Float? = null
    ) {
        context.dataStore.edit { p ->
            fontChoice?.let { p[Keys.FONT_CHOICE] = it.key }
            fontSizeSp?.let { p[Keys.FONT_SIZE_SP] = it.coerceIn(18f, 72f) }
            lineSpacing?.let { p[Keys.LINE_SPACING] = it.coerceIn(1.1f, 2.2f) }
            columnWidth?.let { p[Keys.COLUMN_WIDTH] = it.coerceIn(0.45f, 1.0f) }
            guideHeight?.let { p[Keys.GUIDE_HEIGHT] = it.coerceIn(0.15f, 0.60f) }
            guideThicknessDp?.let { p[Keys.GUIDE_THICKNESS_DP] = it.coerceIn(1f, 10f) }
            guideAlpha?.let { p[Keys.GUIDE_ALPHA] = it.coerceIn(0.20f, 1.0f) }
            guideColorKey?.let { p[Keys.GUIDE_COLOR] = it }
            guideBandStyle?.let { p[Keys.GUIDE_BAND_STYLE] = it }
            dimOutsideGuide?.let { p[Keys.DIM_OUTSIDE_GUIDE] = it }
            mirrorH?.let { p[Keys.MIRROR_H] = it }
            mirrorV?.let { p[Keys.MIRROR_V] = it }
            countdownEnabled?.let { p[Keys.COUNTDOWN_ENABLED] = it }
            countdownSec?.let { sec ->
                if (sec <= 0) {
                    p[Keys.COUNTDOWN_ENABLED] = false
                } else {
                    p[Keys.COUNTDOWN_ENABLED] = true
                    p[Keys.COUNTDOWN_SEC] = sec.coerceIn(1, 15)
                }
            }
            autoAdaptDisplay?.let { p[Keys.AUTO_ADAPT_DISPLAY] = it }
            cameraDim?.let { p[Keys.CAMERA_DIM] = it.coerceIn(0.15f, 0.90f) }
        }
    }

    suspend fun incrementCompletedWarmups() {
        context.dataStore.edit { p ->
            p[Keys.COMPLETED_WARMUPS] = (p[Keys.COMPLETED_WARMUPS] ?: 0) + 1
        }
    }

    suspend fun updateRampSettings(
        enabled: Boolean? = null,
        mode: String? = null,
        stepPxPerSec: Float? = null,
        intervalSec: Int? = null,
        maxSpeedPxPerSec: Float? = null
    ) {
        context.dataStore.edit { p ->
            enabled?.let { p[Keys.RAMP_ENABLED] = it }
            mode?.let { if (it == "auto" || it == "manual") p[Keys.RAMP_MODE] = it }
            stepPxPerSec?.let { p[Keys.RAMP_STEP_PX] = it.coerceIn(1f, 30f) }
            intervalSec?.let { p[Keys.RAMP_INTERVAL_SEC] = it.coerceIn(3, 60) }
            maxSpeedPxPerSec?.let { p[Keys.RAMP_MAX_SPEED_PX] = it.coerceIn(40f, 260f) }
        }
    }

    suspend fun updateGeminiNanoEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GEMINI_NANO_ENABLED] = enabled }
    }

    suspend fun updateCircularLoopEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CIRCULAR_LOOP_ENABLED] = enabled }
    }

    suspend fun updateEyeTrackingSettings(
        enabled: Boolean? = null,
        sensitivity: Float? = null,
        pauseOnLookAway: Boolean? = null,
        showHud: Boolean? = null
    ) {
        context.dataStore.edit { p ->
            enabled?.let { p[Keys.EYE_TRACKING_ENABLED] = it }
            sensitivity?.let { p[Keys.EYE_TRACKING_SENSITIVITY] = it.coerceIn(0.5f, 2.0f) }
            pauseOnLookAway?.let { p[Keys.EYE_TRACKING_PAUSE_AWAY] = it }
            showHud?.let { p[Keys.EYE_TRACKING_SHOW_HUD] = it }
        }
    }

    suspend fun updateTrainingSettings(
        trainingLevel: TrainingLevel? = null,
        targetWpm: Int? = null,
        scrollSpeedPx: Float? = null,
        scrollMode: ScrollMode? = null,
        pauseThresholdMs: Long? = null,
        volumeKeyAction: VolumeKeyAction? = null,
        speechLocaleTag: String? = null,
        dontStoreRecordings: Boolean? = null
    ) {
        context.dataStore.edit { p ->
            trainingLevel?.let { p[Keys.TRAINING_LEVEL] = it.level }
            targetWpm?.let { p[Keys.TARGET_WPM] = it.coerceIn(70, 240) }
            scrollSpeedPx?.let { p[Keys.SCROLL_SPEED_PX] = it.coerceIn(18f, 260f) }
            scrollMode?.let { p[Keys.DEFAULT_SCROLL_MODE] = it.key }
            pauseThresholdMs?.let { p[Keys.PAUSE_THRESHOLD_MS] = it.coerceIn(600L, 4000L) }
            volumeKeyAction?.let { p[Keys.VOLUME_KEY_ACTION] = it.key }
            speechLocaleTag?.let { p[Keys.SPEECH_LOCALE] = it }
            dontStoreRecordings?.let { p[Keys.DONT_STORE_REC] = it }
        }
    }

    suspend fun saveCalibrationBaseline(wpm: Float, medianPitchHz: Float, noiseFloorDb: Float) {
        context.dataStore.edit {
            it[Keys.IS_CALIBRATED] = true
            it[Keys.BASELINE_WPM] = wpm
            it[Keys.BASELINE_PITCH_HZ] = medianPitchHz
            it[Keys.BASELINE_NOISE_DB] = noiseFloorDb
            if (wpm in 75f..220f) {
                it[Keys.TARGET_WPM] = wpm.toInt()
            }
        }
    }

    suspend fun updatePersonalGlossary(terms: List<String>) {
        val cleaned = terms.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        context.dataStore.edit {
            it[Keys.GLOSSARY] = cleaned.joinToString("\n")
        }
    }
}
