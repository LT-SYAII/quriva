package com.quriva.app.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** Runtime localisation shared by application screens. */
class AppText(val english: Boolean) {
    fun s(indonesian: String, english: String): String =
        if (this.english) english else indonesian
}

val LocalAppText = staticCompositionLocalOf { AppText(false) }

fun resolveEnglishUi(mode: String): Boolean = mode == "en"
