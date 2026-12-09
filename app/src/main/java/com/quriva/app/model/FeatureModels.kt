package com.quriva.app.model

import androidx.compose.runtime.Immutable

@Immutable
data class QuranNavPoint(
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val juz: Int,
    val hizb: Int,
    val rub: Int,
    val ruku: Int,
    val manzil: Int,
    val sajdah: Int
)

@Immutable
data class IslamicContentItem(
    val id: String,
    val category: String,
    val categoryName: String,
    val title: String,
    val arabic: String,
    val latin: String,
    val translation: String,
    val notes: String,
    val benefit: String,
    val source: String,
    val repeat: Int,
    val titleEn: String,
    val categoryNameEn: String
) {
    fun displayTitle(english: Boolean): String = if (english) titleEn else title
    fun displayCategory(english: Boolean): String = if (english) categoryNameEn else categoryName
}

@Immutable
data class AsmaName(
    val number: Int,
    val latin: String,
    val arabic: String,
    val meaning: String,
    val meaningEn: String
) {
    fun displayMeaning(english: Boolean): String = if (english) meaningEn else meaning
}

@Immutable
data class HadithItem(
    val number: Int,
    val title: String,
    val arabic: String,
    val translationEnglish: String,
    val source: String
) {
    fun displayTitle(english: Boolean): String = if (english) "Nawawi Hadith $number" else title
}

enum class MemorizationStatus(val label: String, val labelEn: String, val intervalDays: Int) {
    NEW("Baru", "New", 1),
    LEARNING("Sedang dihafal", "Learning", 1),
    REVIEW("Perlu murajaah", "Needs review", 3),
    FLUENT("Lancar", "Fluent", 14);

    fun displayLabel(english: Boolean): String = if (english) labelEn else label
}

@Immutable
data class MemorizationEntry(
    val surah: Int,
    val surahName: String,
    val startAyah: Int,
    val endAyah: Int,
    val status: MemorizationStatus,
    val reviewAt: Long,
    val updatedAt: Long
) {
    val key: String get() = "$surah:$startAyah-$endAyah"
}

@Immutable
data class IslamicEvent(
    val id: String,
    val name: String,
    val hijriMonth: Int,
    val hijriDay: Int,
    val description: String,
    val estimated: Boolean = true,
    val durationDays: Int = 1,
    val nameEn: String = name,
    val descriptionEn: String = description
) {
    fun displayName(english: Boolean): String = if (english) nameEn else name
    fun displayDescription(english: Boolean): String = if (english) descriptionEn else description
}

@Immutable
data class UpcomingIslamicEvent(
    val event: IslamicEvent,
    val targetMillis: Long,
    val hijriYear: Int
)
