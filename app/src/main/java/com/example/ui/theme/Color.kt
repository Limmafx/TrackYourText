package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

// DaVinci Resolve & Adobe Premiere Pro (Spectrum Dark) Neutral Carbon Palette
val StudioBg = Color(0xFF141416)            // Deepest NLE workspace canvas (achromatic charcoal)
val StudioSurface = Color(0xFF1D1D20)       // Primary panel surface
val StudioSurfaceVariant = Color(0xFF26262A) // Elevated panel / card / dock surface
val StudioSurfaceElevated = Color(0xFF303036) // Interactive track / active segment
val StudioOutline = Color(0xFF3C3C44)       // Crisp 1dp NLE hairline border
val StudioOutlineSubtle = Color(0xFF2A2A30) // Subtle panel divider

// Premiere Pro Spectrum Blue (Primary Focus, Selection, Playhead, Active UI)
val StudioPrimaryBlue = Color(0xFF3D8BFF)
val StudioPrimaryBlueDark = Color(0xFF2563EB)
val StudioPrimaryBlueContainer = Color(0xFF1A2B45)
val StudioOnPrimary = Color(0xFFFFFFFF)

// Secondary Pro Steel-Cyan (Voice tracking lock, stage cues, subtle telemetry)
val StudioCyan = Color(0xFF60A5FA)
val StudioCyanContainer = Color(0xFF1B2738)
val StudioOnCyan = Color(0xFFEBF4FF)

// DaVinci Resolve Broadcast Crimson (REC Tally, Stop/Armed, Reading Guide Tick, Clipping)
val StudioRecRed = Color(0xFFE5484D)
val StudioRecRedContainer = Color(0xFF3B181B)

// Pro VU Meter Green & Warning Amber (Strictly reserved for audio meters & caution badges)
val StudioEmerald = Color(0xFF2ECC71)
val StudioEmeraldContainer = Color(0xFF143020)
val StudioAmber = Color(0xFFE0A025)
val StudioAmberContainer = Color(0xFF332710)

// Neutral High-Legibility NLE Typography
val StudioTextPrimary = Color(0xFFEDEDEF)
val StudioTextSecondary = Color(0xFF9C9CA6)
val StudioTextMuted = Color(0xFF6C6C75)

// Crisp Light Editor Palette (Neutral Studio Paper)
val LightBg = Color(0xFFF4F4F6)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEAEAEF)
val LightOutline = Color(0xFFC8C8D0)
val LightPrimaryBlue = Color(0xFF1D6FE2)
val LightPrimaryBlueContainer = Color(0xFFDBEAFE)
val LightCyan = Color(0xFF0369A1)
val LightCyanContainer = Color(0xFFE0F2FE)
val LightTextPrimary = Color(0xFF141416)
val LightTextSecondary = Color(0xFF52525B)

// OLED Pure Black & Soft Charcoal Prompter Surfaces
val OledBlack = Color(0xFF000000)
val OledWarmWhite = Color(0xFFF5F5F7)
val SoftDarkBg = Color(0xFF161618)

/**
 * WCAG 2.2 contrast ratio between foreground and background colors (range 1.0..21.0).
 * Normal text target >= 4.5, large display text target >= 3.0.
 */
fun calculateContrastRatio(foreground: Color, background: Color): Double {
    val l1 = foreground.luminance().toDouble()
    val l2 = background.luminance().toDouble()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}
