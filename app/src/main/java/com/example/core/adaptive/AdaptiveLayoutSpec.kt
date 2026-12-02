package com.example.core.adaptive

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-driven Material 3 Window Size Classes so StudioPrompt adapts dynamically
 * to phones (e.g., Galaxy S26 Ultra), foldables, multi-window split-screen,
 * and large tablets (e.g., Galaxy Tab S11) without hardcoding device models or raw screen pixels.
 */
enum class StudioWindowClass {
    COMPACT,   // < 600dp (phones portrait, narrow split-screen)
    MEDIUM,    // 600dp..839dp (foldables, phones landscape, portrait small tablets)
    EXPANDED   // >= 840dp (tablets like Galaxy Tab S11, DeX, wide landscape)
}

@Immutable
data class AdaptiveLayoutSpec(
    val widthClass: StudioWindowClass = StudioWindowClass.COMPACT,
    val availableWidthDp: Dp = 412.dp,
    val availableHeightDp: Dp = 915.dp,
    val isLandscape: Boolean = false
) {
    val useNavigationRail: Boolean get() = widthClass != StudioWindowClass.COMPACT
    val isTwoPaneSupported: Boolean get() = widthClass == StudioWindowClass.EXPANDED
    val gridColumns: Int get() = when (widthClass) {
        StudioWindowClass.COMPACT -> 1
        StudioWindowClass.MEDIUM -> 2
        StudioWindowClass.EXPANDED -> if (availableWidthDp >= 1100.dp) 3 else 2
    }
    val horizontalPadding: Dp get() = when (widthClass) {
        StudioWindowClass.COMPACT -> 16.dp
        StudioWindowClass.MEDIUM -> 20.dp
        StudioWindowClass.EXPANDED -> 28.dp
    }
    val contentMaxWidth: Dp get() = when (widthClass) {
        StudioWindowClass.COMPACT -> 600.dp
        StudioWindowClass.MEDIUM -> 840.dp
        StudioWindowClass.EXPANDED -> 1280.dp
    }

    /**
     * Automatically computes optimal Teleprompter typography & column geometry
     * when Auto-Adapt Display is enabled, scaling cleanly between phone (Galaxy S26 Ultra)
     * and large tablet (Galaxy Tab S11) or landscape rotation.
     */
    fun resolvePrompterFontSizeSp(baseFontSizeSp: Float, autoAdapt: Boolean): Float {
        if (!autoAdapt) return baseFontSizeSp
        val scale = when {
            widthClass == StudioWindowClass.EXPANDED -> 1.32f
            widthClass == StudioWindowClass.MEDIUM && isLandscape -> 1.12f
            widthClass == StudioWindowClass.MEDIUM -> 1.18f
            else -> 1.0f
        }
        return (baseFontSizeSp * scale).coerceIn(20f, 76f)
    }

    fun resolvePrompterColumnFraction(baseFraction: Float, autoAdapt: Boolean): Float {
        if (!autoAdapt) return baseFraction
        return when (widthClass) {
            StudioWindowClass.COMPACT -> baseFraction.coerceIn(0.84f, 0.98f)
            StudioWindowClass.MEDIUM -> baseFraction.coerceIn(0.72f, 0.88f)
            StudioWindowClass.EXPANDED -> baseFraction.coerceIn(0.62f, 0.78f)
        }
    }

    fun resolvePrompterGuideFraction(baseGuideFraction: Float, autoAdapt: Boolean): Float {
        if (!autoAdapt) return baseGuideFraction
        return if (isLandscape && availableHeightDp < 500.dp) {
            baseGuideFraction.coerceIn(0.18f, 0.34f)
        } else {
            baseGuideFraction
        }
    }

    companion object {
        fun fromDimensions(widthDp: Dp, heightDp: Dp): AdaptiveLayoutSpec {
            val clazz = when {
                widthDp >= 840.dp -> StudioWindowClass.EXPANDED
                widthDp >= 600.dp -> StudioWindowClass.MEDIUM
                else -> StudioWindowClass.COMPACT
            }
            return AdaptiveLayoutSpec(
                widthClass = clazz,
                availableWidthDp = widthDp,
                availableHeightDp = heightDp,
                isLandscape = widthDp > heightDp
            )
        }
    }
}

val LocalAdaptiveLayout = staticCompositionLocalOf { AdaptiveLayoutSpec() }
