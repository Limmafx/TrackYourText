package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class EditorThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String): EditorThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioPrimaryBlue,
    onPrimary = StudioOnPrimary,
    primaryContainer = StudioPrimaryBlueContainer,
    onPrimaryContainer = Color(0xFFBBD7FF),
    secondary = StudioCyan,
    onSecondary = Color(0xFF0A192E),
    secondaryContainer = StudioCyanContainer,
    onSecondaryContainer = StudioOnCyan,
    tertiary = StudioEmerald,
    onTertiary = Color(0xFF042211),
    tertiaryContainer = StudioEmeraldContainer,
    onTertiaryContainer = StudioEmerald,
    error = StudioRecRed,
    onError = Color.White,
    errorContainer = StudioRecRedContainer,
    onErrorContainer = Color(0xFFFFB4B6),
    background = StudioBg,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioBg,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceVariant,
    surfaceContainerHigh = StudioSurfaceElevated,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle
)

private val StudioLightColorScheme = lightColorScheme(
    primary = LightPrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryBlueContainer,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = LightCyanContainer,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF14532D),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE4E4E7)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun StudioPromptTheme(
    themeMode: EditorThemeMode = EditorThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        EditorThemeMode.DARK -> true
        EditorThemeMode.LIGHT -> false
        EditorThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (isDark) StudioDarkColorScheme else StudioLightColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
