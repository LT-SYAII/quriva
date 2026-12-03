package com.quriva.app.data

import androidx.compose.runtime.Immutable

@Immutable
data class AyahAudio(
    val ayahNumber: Int,
    val verseKey: String,
    val url: String
)

/** Verse boundaries inside one chapter audio file, in milliseconds. */
@Immutable
data class AyahTiming(
    val ayahNumber: Int,
    val startMs: Long,
    val endMs: Long
)

/** Chapter audio plus the verse timings published for that exact file. */
@Immutable
data class ChapterAudio(
    val url: String,
    val timings: List<AyahTiming> = emptyList()
)

enum class RepeatMode(val label: String) {
    OFF("Mati"),
    SURAH("Surah"),
    AYAH("Ayat")
}

@Immutable
data class AudioStateSnapshot(
    val surahNumber: Int,
    val surahName: String,
    val reciterId: Int,
    val reciterName: String,
    val ayahNumber: Int,
    val positionMs: Long
)
