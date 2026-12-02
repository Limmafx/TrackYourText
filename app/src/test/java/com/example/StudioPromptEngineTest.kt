package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.adaptive.AdaptiveLayoutSpec
import com.example.core.adaptive.StudioWindowClass
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.stringsFor
import com.example.core.util.StudioFormatters
import com.example.data.local.ScrollMode
import com.example.data.preferences.UserPreferences
import com.example.domain.AlignmentUpdate
import com.example.domain.CleanupOptions
import com.example.domain.DocumentImportEngine
import com.example.domain.EyeGazeMath
import com.example.domain.EyeGazeTelemetry
import com.example.domain.GazeZone
import com.example.domain.ScriptParserEngine
import com.example.domain.ScriptSearchEngine
import com.example.domain.SpeechAlignerEngine
import com.example.domain.SpeechTrainerCatalog
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledWarmWhite
import com.example.ui.theme.calculateContrastRatio
import com.example.ui.viewmodel.PrompterViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPromptEngineTest {

    @Test
    fun `parser separates sections stage cues and speakable words`() {
        val raw = """
            [Секция: Вступление]
            (пауза 1 сек, взгляд в камеру)
            Добрый вечер! Сегодня (улыбка) важный выпуск.
            [Секция: Финал]
            Спасибо за внимание.
        """.trimIndent()

        val parsed = ScriptParserEngine.parse(raw)
        assertEquals(2, parsed.sections.size)
        assertEquals("Вступление", parsed.sections[0].title)
        assertEquals("Финал", parsed.sections[1].title)
        // Speakable words: Добрый, вечер, Сегодня, важный, выпуск, Спасибо, за, внимание = 8
        assertEquals(8, parsed.speakableWordCount)
    }

    @Test
    fun `cleanup rules merge broken lines strip page numbers and wrap urls`() {
        val dirty = "Первая часть строки\nпродолжение фразы.\n\n12\n\nСмотрите https://example.com/very-long-article-link  тут."
        val summary = DocumentImportEngine.applyCleanupRules(dirty, CleanupOptions())
        assertTrue(summary.cleanedText.contains("Первая часть строки продолжение фразы."))
        assertTrue(summary.strippedPageNumbersCount >= 1)
        assertTrue(summary.flaggedUrlsCount == 1)
        assertTrue(summary.cleanedText.contains("(ссылка: https://example.com/very-long-article-link)"))
    }

    @Test
    fun `speech aligner advances smoothly and detects repeated words`() {
        val parsed = ScriptParserEngine.parse(
            "Добрый вечер в эфире студийный дайджест технологий и медиа сегодня расскажем о ритме речи"
        )
        val aligner = SpeechAlignerEngine(parsed.tokens, personalGlossary = listOf("дайджест"))
        val u1 = aligner.alignHypothesis("добрый вечер в эфире")
        assertTrue(u1 is AlignmentUpdate.Matched)
        assertTrue((u1 as AlignmentUpdate.Matched).tokenIndex >= 2)

        val anomalies = SpeechAlignerEngine.detectTranscriptAnomalies(
            scriptTokens = parsed.tokens,
            transcriptText = "добрый вечер в эфире эфире студийный дайджест",
            sessionDurationMs = 10_000L
        )
        assertTrue(anomalies.any { it.excerpt.contains("эфире") })
    }

    @Test
    fun `oled prompter theme exceeds wcag aaa contrast`() {
        val ratio = calculateContrastRatio(OledWarmWhite, OledBlack)
        assertTrue("Expected high contrast ratio, got $ratio", ratio >= 15.0)
        val low = calculateContrastRatio(Color(0xFF444444), Color(0xFF333333))
        assertTrue("Expected low contrast ratio, got $low", low < 4.5)
    }

    @Test
    fun `progressive ramp speed accelerates in manual and auto modes up to ceiling`() {
        val manualStep0 = com.example.ui.viewmodel.PrompterViewModel.computeEffectiveRampSpeed(
            baseSpeed = 60f,
            elapsedMs = 5_000L,
            rampEnabled = true,
            rampMode = "manual",
            rampStepPx = 10f,
            rampIntervalSec = 10,
            rampMaxSpeedPx = 100f
        )
        assertEquals(60f, manualStep0, 0.01f)

        val manualStep2 = com.example.ui.viewmodel.PrompterViewModel.computeEffectiveRampSpeed(
            baseSpeed = 60f,
            elapsedMs = 25_000L,
            rampEnabled = true,
            rampMode = "manual",
            rampStepPx = 10f,
            rampIntervalSec = 10,
            rampMaxSpeedPx = 100f
        )
        assertEquals(80f, manualStep2, 0.01f)

        val manualCapped = com.example.ui.viewmodel.PrompterViewModel.computeEffectiveRampSpeed(
            baseSpeed = 60f,
            elapsedMs = 120_000L,
            rampEnabled = true,
            rampMode = "manual",
            rampStepPx = 10f,
            rampIntervalSec = 10,
            rampMaxSpeedPx = 100f
        )
        assertEquals(100f, manualCapped, 0.01f)

        val autoMid = com.example.ui.viewmodel.PrompterViewModel.computeEffectiveRampSpeed(
            baseSpeed = 60f,
            elapsedMs = 30_000L,
            rampEnabled = true,
            rampMode = "auto",
            rampStepPx = 10f,
            rampIntervalSec = 10,
            rampMaxSpeedPx = 120f
        )
        assertEquals(90f, autoMid, 0.1f)
    }

    @Test
    fun `rtf and legacy doc extractors recover clean readable script text`() {
        val sampleRtf = """{\rtf1\ansi{\fonttbl\f0 Arial;}Hello studio prompter!\par Second line here.}"""
        val rtfOut = DocumentImportEngine.extractTextFromRtf(sampleRtf)
        assertTrue(rtfOut.contains("Hello studio prompter!"))
        assertTrue(rtfOut.contains("Second line here."))

        val cyrillicPhrase = "Добрый вечер в эфире студийный суфлёр с плавным ускорением текста."
        val fakeOleBytes = ByteArray(16) + cyrillicPhrase.toByteArray(Charsets.UTF_16LE) + ByteArray(16)
        val docOut = DocumentImportEngine.extractTextFromLegacyDoc(fakeOleBytes)
        assertTrue(docOut.contains("Добрый вечер в эфире студийный суфлёр"))
    }

    @Test
    fun `countdown toggle preserves duration and returns zero when disabled`() {
        val enabled = UserPreferences(countdownEnabled = true, countdownSeconds = 7)
        assertEquals(7, enabled.effectiveCountdownSeconds)

        val disabled = enabled.copy(countdownEnabled = false)
        assertEquals(0, disabled.effectiveCountdownSeconds)
        assertEquals(7, disabled.countdownSeconds)
    }

    @Test
    fun `adaptive layout auto-detects phone vs tablet and scales teleprompter cleanly`() {
        val galaxyPhone = AdaptiveLayoutSpec.fromDimensions(412.dp, 915.dp)
        assertEquals(StudioWindowClass.COMPACT, galaxyPhone.widthClass)
        assertFalse(galaxyPhone.useNavigationRail)
        assertFalse(galaxyPhone.isTwoPaneSupported)
        assertEquals(1, galaxyPhone.gridColumns)
        assertEquals(32f, galaxyPhone.resolvePrompterFontSizeSp(32f, autoAdapt = true), 0.1f)

        val galaxyTab = AdaptiveLayoutSpec.fromDimensions(1120.dp, 700.dp)
        assertEquals(StudioWindowClass.EXPANDED, galaxyTab.widthClass)
        assertTrue(galaxyTab.useNavigationRail)
        assertTrue(galaxyTab.isTwoPaneSupported)
        assertTrue(galaxyTab.gridColumns >= 2)
        assertTrue(galaxyTab.resolvePrompterFontSizeSp(32f, autoAdapt = true) > 40f)
        assertEquals(32f, galaxyTab.resolvePrompterFontSizeSp(32f, autoAdapt = false), 0.01f)
    }

    @Test
    fun `speech trainer catalog provides all 8 exercises across 4 languages and accurate phases`() {
        AppLanguage.entries.forEach { lang ->
            val all = SpeechTrainerCatalog.exercisesFor(lang)
            assertEquals("Expected 8 exercises for $lang", 8, all.size)
            assertTrue(all.all { it.steps.isNotEmpty() && it.phases.isNotEmpty() })
            val warmup = SpeechTrainerCatalog.quickWarmupExercises(lang)
            assertEquals(5, warmup.size)
        }

        val breathing = SpeechTrainerCatalog.exercisesFor(AppLanguage.RU).first { it.id == "diaphragm_448" }
        val p0 = SpeechTrainerCatalog.resolvePhase(breathing.phases, 1_500L)
        assertEquals(0, p0.phaseIndex)
        val p1 = SpeechTrainerCatalog.resolvePhase(breathing.phases, 5_000L)
        assertEquals(1, p1.phaseIndex)
        val p2 = SpeechTrainerCatalog.resolvePhase(breathing.phases, 10_000L)
        assertEquals(2, p2.phaseIndex)
    }

    @Test
    fun `studio formatters format timers and resolve speech locales cleanly`() {
        assertEquals("01:05", StudioFormatters.formatMmSs(65_000L))
        assertEquals("00:48", StudioFormatters.formatSecondsMmSs(48))
        assertEquals("pl-PL", StudioFormatters.resolveSpeechLocale("pl", "en-US"))
        assertEquals("fr-FR", StudioFormatters.resolveSpeechLocale("FR", "en-US"))
        assertEquals("en-US", StudioFormatters.resolveSpeechLocale(null, "en-US"))
    }

    @Test
    fun `eye gaze math accelerates downward gaze, slows upward gaze, and pauses when looking away`() {
        val (steadyMult, steadyZone) = EyeGazeMath.computeSpeedMultiplier(
            calibratedGazeY = 0.05f,
            sensitivity = 1.0f,
            faceDetected = true,
            isLookingAway = false,
            pauseOnLookAway = true
        )
        assertEquals(1.0f, steadyMult, 0.001f)
        assertEquals(GazeZone.STEADY_CENTER, steadyZone)

        val (fastMult, fastZone) = EyeGazeMath.computeSpeedMultiplier(
            calibratedGazeY = 0.65f,
            sensitivity = 1.2f,
            faceDetected = true,
            isLookingAway = false,
            pauseOnLookAway = true
        )
        assertEquals(GazeZone.FASTER_DOWN, fastZone)
        assertTrue("Expected acceleration > 1.3x, got $fastMult", fastMult > 1.3f)

        val (slowMult, slowZone) = EyeGazeMath.computeSpeedMultiplier(
            calibratedGazeY = -0.65f,
            sensitivity = 1.2f,
            faceDetected = true,
            isLookingAway = false,
            pauseOnLookAway = true
        )
        assertEquals(GazeZone.SLOWER_UP, slowZone)
        assertTrue("Expected slowdown < 0.7x, got $slowMult", slowMult < 0.7f)

        val (awayMult, awayZone) = EyeGazeMath.computeSpeedMultiplier(
            calibratedGazeY = 0.0f,
            sensitivity = 1.0f,
            faceDetected = true,
            isLookingAway = true,
            pauseOnLookAway = true
        )
        assertEquals(0f, awayMult, 0.001f)
        assertEquals(GazeZone.LOOKING_AWAY, awayZone)
    }

    @Test
    fun `dark pupil estimator detects vertical iris shift and modulates prompter speed`() {
        val w = 16
        val h = 10
        // Bright sclera (210) with dark pupil (25) positioned near the lower half of the eye patch
        val lowerPupilPatch = ByteArray(w * h) { 210.toByte() }
        for (y in 6..8) {
            for (x in 6..9) {
                lowerPupilPatch[y * w + x] = 25.toByte()
            }
        }
        val offsetDown = EyeGazeMath.estimateDarkPupilVerticalOffset(lowerPupilPatch, w, h)
        assertNotNull(offsetDown)
        assertTrue("Expected positive downward iris offset, got $offsetDown", offsetDown!! > 0.2f)

        val fusedDown = EyeGazeMath.fuseVerticalGaze(irisOffsetY = offsetDown, headPitchDeg = -8f)
        assertTrue("Expected fused downward gaze > 0.3, got $fusedDown", fusedDown > 0.3f)

        val prefs = UserPreferences(eyeTrackingEnabled = true, rampSpeedEnabled = false)
        val telemetry = EyeGazeTelemetry(active = true, faceDetected = true, speedMultiplier = 1.5f, zone = GazeZone.FASTER_DOWN)
        val effective = PrompterViewModel.computeFinalEffectiveSpeed(
            baseSpeed = 80f,
            elapsedMs = 2_000L,
            scrollMode = ScrollMode.AUTO,
            prefs = prefs,
            eyeGaze = telemetry
        )
        assertEquals(120f, effective, 0.1f)
    }

    @Test
    fun `script search finds words and phrases with cyrillic yo normalization and word-style wrap stepping`() {
        val raw = """
            [Секция: Начало]
            Лёгкий ветер и лёгкое дыхание помогают ведущему говорить уверенно.
            (спокойная пауза перед камерой)
            Повторим: легкое дыхание даёт чистый звук и ровный темп.
        """.trimIndent()

        val parsed = ScriptParserEngine.parse(raw)
        val phraseMatches = ScriptSearchEngine.findMatches(parsed, "легкое дыхание")
        assertEquals(2, phraseMatches.size)
        assertTrue(phraseMatches[0].blockIndex != phraseMatches[1].blockIndex)
        assertNotNull(phraseMatches[0].firstTokenIndex)
        assertNotNull(phraseMatches[1].firstTokenIndex)

        // Word-style Up/Down wrap-around
        assertEquals(1, ScriptSearchEngine.stepMatchIndex(0, 2, +1))
        assertEquals(0, ScriptSearchEngine.stepMatchIndex(1, 2, +1))
        assertEquals(1, ScriptSearchEngine.stepMatchIndex(0, 2, -1))
        assertEquals(-1, ScriptSearchEngine.stepMatchIndex(0, 0, +1))

        // Broadcast mode hides cues & section headers from search
        assertEquals(1, ScriptSearchEngine.findMatches(parsed, "камерой", hideCuesAndHeaders = false).size)
        assertEquals(0, ScriptSearchEngine.findMatches(parsed, "камерой", hideCuesAndHeaders = true).size)
    }

    @Test
    fun `circular endless loop wrap math and 4-language strings integrity`() {
        assertEquals(0f, ScriptSearchEngine.computeCircularWrapOffset(1000f, 1000f), 0.01f)
        assertEquals(42f, ScriptSearchEngine.computeCircularWrapOffset(1042f, 1000f), 0.01f)
        assertEquals(350f, ScriptSearchEngine.computeCircularWrapOffset(350f, 1000f), 0.01f)

        AppLanguage.entries.forEach { lang ->
            val str = stringsFor(lang)
            assertTrue(str.circularLoopLabel.isNotBlank())
            assertTrue(str.circularLoopDivider.isNotBlank())
            assertTrue(str.returnToStartBtn.isNotBlank())
            assertTrue(str.findInScriptBtn.isNotBlank())
            assertTrue(str.findInScriptHint.isNotBlank())
        }
    }
}
