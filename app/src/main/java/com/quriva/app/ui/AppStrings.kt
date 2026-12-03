package com.quriva.app.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Lightweight runtime localisation for the surfaces that are already migrated.
 * The app still contains older Indonesian-only screens; new screens use this
 * provider so English and Indonesian can coexist while the migration continues.
 */
class AppText(val english: Boolean) {
    fun s(indonesian: String, english: String): String =
        if (this.english) english else indonesian
}

val LocalAppText = staticCompositionLocalOf { AppText(false) }

fun resolveEnglishUi(mode: String): Boolean = when (mode) {
    "en" -> true
    "id" -> false
    else -> {
        val language = Locale.getDefault().language
        language != "id" && language != "in"
    }
}
