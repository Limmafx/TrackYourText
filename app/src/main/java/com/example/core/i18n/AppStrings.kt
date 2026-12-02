package com.example.core.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage(val code: String, val nativeLabel: String, val defaultSpeechLocale: String) {
    RU("ru", "Русский", "ru-RU"),
    EN("en", "English", "en-US"),
    PL("pl", "Polski", "pl-PL"),
    FR("fr", "Français", "fr-FR");

    companion object {
        fun defaultForSystem(): AppLanguage {
            val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
            return when (lang) {
                "ru", "uk", "be", "kk" -> RU
                "pl" -> PL
                "fr" -> FR
                else -> EN
            }
        }

        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: defaultForSystem()
    }
}

/**
 * Interface-based localization contract (zero constructor arguments so JVM/ART 255-param limit
 * can never be exceeded regardless of how many localized strings are added).
 */
@Immutable
interface AppStrings {
    val language: AppLanguage
    val appTitle: String
    val navLibrary: String
    val navTrainer: String
    val navSessions: String
    val navCalibration: String
    val navSettings: String
    // Library & Quick Paste
    val libraryTitle: String
    val searchScriptsHint: String
    val newScript: String
    val importFile: String
    val quickPasteTitle: String
    val quickPasteHint: String
    val quickPasteLaunch: String
    val quickPasteSave: String
    val emptyLibraryTitle: String
    val emptyLibraryHint: String
    val calibrationBannerTitle: String
    val calibrationBannerSubtitle: String
    val startCalibration: String
    val calibratedBadge: String
    val wordsUnit: String
    val sectionsUnit: String
    val openPrompter: String
    val editScript: String
    val duplicate: String
    val rename: String
    val delete: String
    val deleteScriptTitle: String
    val deleteScriptConfirm: String
    val cancel: String
    val confirm: String
    val save: String
    val apply: String
    val close: String
    val filterAll: String
    // Import
    val importPreviewTitle: String
    val importSupportedHint: String
    val importWarningLabel: String
    val pasteFromClipboard: String
    val importSaveScript: String
    // Editor
    val editorTitle: String
    val scriptTitleHint: String
    val scriptBodyHint: String
    val insertSection: String
    val insertCue: String
    val pasteBtn: String
    val cleanupText: String
    val versionHistory: String
    val unsavedChanges: String
    val savedLabel: String
    val restoreVersion: String
    val rawOriginalKept: String
    val cleanupTitle: String
    val ruleMergeLines: String
    val ruleNormalizeSpaces: String
    val ruleFlagUrls: String
    val ruleStripPageNumbers: String
    val beforeLabel: String
    val afterLabel: String
    val estReadTime: String
    val livePreview: String
    // Prompter
    val modeManual: String
    val modeAuto: String
    val modeVoice: String
    val play: String
    val pause: String
    val stop: String
    val prevMarker: String
    val nextMarker: String
    val slower: String
    val faster: String
    val speedLabel: String
    val textSettingsBtn: String
    val markBtn: String
    val topBtn: String
    val mirrorH: String
    val mirrorV: String
    val cameraOff: String
    val cameraPreview: String
    val cameraVideo: String
    val micRec: String
    val sectionLoop: String
    val allScript: String
    val positionLostBanner: String
    val returnToLine: String
    val switchToAuto: String
    val voiceExperimentalNote: String
    val prompterSettings: String
    val profileHandheld: String
    val profileTripod: String
    val profileTablet: String
    val profileGlass: String
    val levelFree: String
    val levelRhythm: String
    val levelTiming: String
    val levelBroadcast: String
    val fontSize: String
    val lineSpacing: String
    val columnWidth: String
    val guideHeight: String
    val countdownSec: String
    val dimOutsideGuide: String
    val cameraDim: String
    val targetWpm: String
    val fontChoice: String
    val prompterTheme: String
    val themeOled: String
    val themeSoftDark: String
    val themeHighLight: String
    val finishAndAnalyze: String
    val readyCountdownPrompt: String
    val listeningSpeech: String
    val voiceReady: String
    // Sessions & Report
    val sessionsTitle: String
    val noSessionsTitle: String
    val noSessionsHint: String
    val reportTitle: String
    val wpmOverallLabel: String
    val wpmActiveLabel: String
    val longPausesLabel: String
    val loudnessDynLabel: String
    val pitchVarLabel: String
    val howCalculated: String
    val timelineEvents: String
    val noEventsFound: String
    val markAnalysisError: String
    val markedAsError: String
    val rehearseSection: String
    val exportJson: String
    val exportCsv: String
    val comparisonBaseline: String
    val noRecordingNote: String
    val lowSignalNote: String
    // Calibration
    val calibrationTitle: String
    val micCheckTitle: String
    val micCheckHint: String
    val testMic: String
    val stopTest: String
    val readCalibrationTitle: String
    val startReading: String
    val finishReading: String
    val personalGlossary: String
    val addGlossaryHint: String
    val addBtn: String
    val calibrationPassage: String
    // Settings
    val settingsTitle: String
    val searchSettingsHint: String
    val sectionSpeedAndText: String
    val sectionDisplay: String
    val sectionControls: String
    val sectionAudio: String
    val sectionPrivacy: String
    val sectionLanguage: String
    val editorThemeLabel: String
    val themeDark: String
    val themeLight: String
    val themeSystem: String
    val volumeKeysMode: String
    val volumePlayPause: String
    val volumeSpeed: String
    val volumeOff: String
    val pauseThresholdLabel: String
    val voiceLocaleLabel: String
    val dontStoreRecordings: String
    val deleteAllRecordings: String
    val deleteAllConfirm: String
    val offlinePrivacyNote: String
    val contrastWarning: String
    // Guide Line customization
    val guideThicknessLabel: String
    val guideOpacityLabel: String
    val guideColorLabel: String
    val guideBandStyleLabel: String
    val colorCrimson: String
    val colorBlue: String
    val colorEmerald: String
    val colorAmber: String
    val colorWhite: String
    // Speed Numeric Input & Progressive Ramp-Up
    val enterSpeedTitle: String
    val enterSpeedHint: String
    val rampSpeedTitle: String
    val rampSpeedEnable: String
    val rampModeAuto: String
    val rampModeManual: String
    val rampStepLabel: String
    val rampIntervalLabel: String
    val rampMaxSpeedLabel: String
    // Universal OCR & Scan Photo
    val importScanPhotoBtn: String
    // Voice Dictation (Audio -> Text -> Prompter)
    val dictateBtn: String
    val dictateTitle: String
    val dictateHint: String
    val dictateStart: String
    val dictateStop: String
    val dictateListening: String
    val dictateClear: String
    val dictateInsertToEditor: String
    val dictateEngineOnDevice: String
    val dictateEngineSystem: String
    // Optional Local Gemini Nano (Galaxy S26 Ultra / AICore)
    val sectionGeminiNano: String
    val geminiNanoToggle: String
    val geminiNanoSubtitle: String
    val geminiNanoStatusChecking: String
    val geminiNanoStatusAvailable: String
    val geminiNanoStatusDownloadable: String
    val geminiNanoStatusDownloading: String
    val geminiNanoStatusUnavailable: String
    val geminiNanoDownloadBtn: String
    val geminiNanoRefreshBtn: String
    val geminiNanoPolishBtn: String
    val geminiNanoPolishing: String
    // AI Feature Badges & Contextual Descriptions (shown when Local AI is enabled)
    val aiActiveBadge: String
    val aiDictationDesc: String
    val aiScanOcrDesc: String
    val aiEditorCleanDesc: String
    val aiImportRefineBtn: String
    // Countdown Control
    val countdownToggleLabel: String
    val countdownOffLabel: String
    val countdownDurationLabel: String
    val enterCountdownTitle: String
    val enterCountdownHint: String
    val skipCountdownNow: String
    // Speech & Articulation Trainer
    val trainerTitle: String
    val trainerSubtitle: String
    val trainerQuickWarmupTitle: String
    val trainerQuickWarmupDesc: String
    val trainerStartWarmupBtn: String
    val trainerCompletedBadge: String
    val trainerCatAll: String
    val trainerCatArticulation: String
    val trainerCatBreathing: String
    val trainerCatResonance: String
    val trainerCatDiction: String
    val trainerHowToTitle: String
    val trainerCommonMistakeTitle: String
    val trainerPracticeLinesTitle: String
    val trainerStartExercise: String
    val trainerPauseExercise: String
    val trainerResetExercise: String
    val trainerNextExercise: String
    val trainerExerciseDone: String
    val trainerWarmupCompleteTitle: String
    val trainerWarmupCompleteDesc: String
    // Adaptive Multi-Device Screen Auto-Detection
    val autoAdaptDisplayTitle: String
    val autoAdaptDisplaySubtitle: String
    val detectedDevicePhone: String
    val detectedDeviceMedium: String
    val detectedDeviceTablet: String
    // Experimental On-Device Eye-Gaze Scroll Control (ML Kit)
    val eyeTrackingTitle: String
    val eyeTrackingBadge: String
    val eyeTrackingSubtitle: String
    val eyeTrackingSensitivityLabel: String
    val eyeTrackingPauseAwayLabel: String
    val eyeTrackingPauseAwaySubtitle: String
    val eyeTrackingShowHudLabel: String
    val eyeTrackingPill: String
    val eyeTrackingCalibrate: String
    val eyeTrackingCalibrated: String
    val eyeZoneFaster: String
    val eyeZoneSteady: String
    val eyeZoneSlower: String
    val eyeZoneAway: String
    val eyeZoneSearching: String
    // Circular Endless Loop, Return to Start & Word-style Find in Script
    val circularLoopLabel: String
    val circularLoopSubtitle: String
    val circularLoopDivider: String
    val returnToStartBtn: String
    val findInScriptBtn: String
    val findInScriptHint: String
    val findPrevMatch: String
    val findNextMatch: String
    val findNoMatches: String
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.RU -> RussianStrings
    AppLanguage.EN -> EnglishStrings
    AppLanguage.PL -> PolishStrings
    AppLanguage.FR -> FrenchStrings
}

val LocalStrings = staticCompositionLocalOf<AppStrings> { RussianStrings }
