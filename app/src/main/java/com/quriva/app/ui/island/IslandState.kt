package com.quriva.app.ui.island

import androidx.compose.runtime.Immutable

/**
 * A live activity that the in-app dynamic island can surface.
 *
 * The island is a floating capsule below the status bar, not a system cutout:
 * Android has no API to draw over the camera cutout or other apps' status
 * bars, so this mirrors the iOS interaction inside Quriva only.
 */
@Immutable
sealed interface IslandActivity {
    /** Stable identity so the expanded state survives progress ticks. */
    val id: String

    @Immutable
    data class NowPlaying(
        val surahName: String,
        val reciterName: String,
        val playing: Boolean,
        val buffering: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val ayahNumber: Int,
        val ayahCount: Int,
        val reciterId: Int = 0,
        val surahArabicName: String = "",
        val canPrevious: Boolean = false,
        val canNext: Boolean = false
    ) : IslandActivity {
        override val id: String get() = "now-playing"

        val progress: Float
            get() = if (durationMs > 0L) {
                (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    @Immutable
    data class Downloading(
        val surahNumber: Int,
        val surahName: String,
        val progress: Int
    ) : IslandActivity {
        override val id: String get() = "download-$surahNumber"
    }
}

/** State rendered by the floating (system overlay) island. */
@Immutable
data class FloatingIslandState(
    val activity: IslandActivity? = null,
    val expanded: Boolean = false
)
