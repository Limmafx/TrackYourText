package com.example.core.util

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.graphics.Color
import com.example.core.i18n.AppLanguage
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioRecRed

/**
 * Single source of truth for shared pure formatting, clipboard, locale, and studio color mapping.
 * Eliminates duplicated helper routines across Prompter, Editor, Library, Sessions, and Settings.
 */
object StudioFormatters {

    fun formatMmSs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L).toInt()
        val minutes = totalSec / 60
        val seconds = totalSec % 60
        return "%02d:%02d".format(minutes, seconds)
    }

    fun formatSecondsMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        return "%02d:%02d".format(safe / 60, safe % 60)
    }

    fun readClipboardText(context: Context): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        return cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }

    fun resolveSpeechLocale(languageCode: String?, fallbackLocale: String): String {
        if (languageCode.isNullOrBlank()) return fallbackLocale
        return AppLanguage.entries
            .firstOrNull { it.code.equals(languageCode, ignoreCase = true) }
            ?.defaultSpeechLocale
            ?: fallbackLocale
    }

    fun resolveGuideColor(key: String): Color = when (key.lowercase()) {
        "blue" -> StudioPrimaryBlue
        "emerald" -> StudioEmerald
        "amber" -> StudioAmber
        "white" -> Color.White
        else -> StudioRecRed
    }
}
