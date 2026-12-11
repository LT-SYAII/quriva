package com.quriva.app.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Canonical qari catalog entities.
 *
 * A qari is a person, a recitation is one published recording edition by that
 * person, a riwayah is the reading tradition, availability says which surahs
 * exist in that edition, and an audio asset is the resolved provider URL for a
 * single surah. Keeping these separate prevents a provider id from becoming
 * the app's identity for a reciter.
 */
@Immutable
data class Qari(
    val id: String,
    val providerId: Int,
    val name: String,
    val arabicName: String? = null,
    /** Existing Quran.com recitation id, when this qari is also available there. */
    val legacyReciterId: Int? = null,
    /** Provider-specific profile slug, e.g. Way2Quran's "saud-al-shuraim". */
    val providerSlug: String? = null,
    /** Real provider photo. Never invent or bundle a portrait. */
    val portraitUrl: String? = null,
    val countryCode: String? = null,
    val providerProfileUrl: String? = null,
    val aliases: List<String> = emptyList(),
    val provenance: ContentProvenance,
    val biographies: Map<String, String> = emptyMap(),
    val socialLinks: List<QariSocialLink> = emptyList(),
    val isNew: Boolean = false
)

@Immutable
data class QariSocialLink(val platform: String, val label: String, val url: String)

@Immutable
data class Riwayah(
    val id: String,
    val name: String,
    val arabicName: String? = null
)

enum class RecitationStyle(val label: String, val labelEn: String) {
    MURATTAL("Murattal", "Murattal"),
    MUJAWWAD("Mujawwad", "Mujawwad"),
    MUALLIM("Muallim", "Muallim"),
    FEATURED("Pilihan", "Featured"),
    OTHER("Tilawah", "Recitation");

    fun displayLabel(english: Boolean): String = if (english) labelEn else label
}

@Immutable
data class SurahAvailability(
    val surahNumbers: Set<Int>
) {
    val count: Int get() = surahNumbers.size
    val isComplete: Boolean get() = surahNumbers.size == 114

    fun contains(surah: Int): Boolean = surah in surahNumbers
}

@Immutable
data class AudioAsset(
    val id: String,
    val recitationId: String,
    val surahNumber: Int,
    val url: String,
    val mimeType: String = "audio/mpeg",
    val provider: String
)

@Immutable
data class Recitation(
    val id: String,
    val qariId: String,
    val title: String,
    val riwayah: Riwayah,
    val style: RecitationStyle,
    val availability: SurahAvailability,
    val baseUrl: String = "",
    /**
     * Full provider URL with a {surah} placeholder. This is resolved once from
     * a verified sample request and then reused for all 114 surahs.
     */
    val audioUrlTemplate: String? = null,
    val editionSlug: String? = null,
    val provenance: ContentProvenance,
    /** Some editions use recording IDs instead of padded chapter numbers as filenames. */
    val recordingIds: Map<Int, String>? = null
) {
    val surahCount: Int get() = availability.count

    /** Resolves the provider asset lazily instead of storing 114 URLs per edition. */
    fun audioAsset(surahNumber: Int): AudioAsset? {
        if (!availability.contains(surahNumber)) return null
        val fileId = if (recordingIds == null) {
            surahNumber.toString().padStart(3, '0')
        } else {
            recordingIds[surahNumber] ?: return null
        }
        val url = audioUrlTemplate?.replace("{surah}", fileId)?.takeIf { it.isNotBlank() }
            ?: baseUrl.trimEnd('/').takeIf { it.isNotBlank() }?.let { "$it/$fileId.mp3" }
            ?: return null
        return AudioAsset(
            id = id + ":" + surahNumber,
            recitationId = id,
            surahNumber = surahNumber,
            url = url,
            provider = provenance.providerId
        )
    }
}

@Immutable
data class QariCollection(
    val qari: Qari,
    val recitations: List<Recitation>,
    val preferredRecitationId: String? = null
) {
    val preferredRecitation: Recitation?
        get() = recitations.firstOrNull { it.id == preferredRecitationId } ?: recitations.firstOrNull()

    val isPlayable: Boolean get() = preferredRecitation != null

    /** Distinct positive id used by the legacy int-based playback service. */
    val playbackReciterId: Int get() = if (qari.provenance.providerId == QURANIFY_ID) {
        QURANIFY_RECITER_OFFSET + qari.providerId
    } else {
        CATALOG_RECITER_OFFSET + qari.providerId
    }

    companion object {
        const val CATALOG_RECITER_OFFSET = 100_000
        // Way2Quran's slug-derived playback IDs are below 2,100,000.
        const val QURANIFY_RECITER_OFFSET = 3_000_000
        fun isCatalogReciterId(id: Int): Boolean = id > CATALOG_RECITER_OFFSET
    }
}

/**
 * Quran.com chapter recitation id whose published timings match this edition.
 * Only Hafs editions are mapped; other riwayah recordings are different audio
 * files, so reusing Hafs timings would desynchronise the highlight.
 */
fun QariCollection.quranComReciterId(recitation: Recitation): Int? {
    if (recitation.riwayah.id != RIWAYAH_HAFS.id || recitation.provenance.providerId == QURANIFY_ID) return null
    // Only ids verified against /resources/chapter_reciters are used. Some
    // legacy ids in Reciters (for example 11) point at a different reciter on
    // Quran.com today, so guessing would play the wrong voice.
    return when (qari.providerSlug) {
        "abdul-basit-abdul-samad" ->
            if (recitation.style == RecitationStyle.MUJAWWAD) 1 else 2
        "muhammad-siddiq-al-minshawi" ->
            if (recitation.style == RecitationStyle.MUJAWWAD) 8 else 9
        "mahmoud-khalil-al-hosary" -> 6
        "mishary-alafasy" -> 7
        "abdul-rahman-al-sudais" -> 3
        "abu-bakr-al-shatri" -> 4
        "hani-al-rifai" -> 5
        "saud-al-shuraim" -> 10
        "yasser-al-dosary" -> 97
        else -> null
    }
}

/** Lightweight directory entry used by "Semua qari" before detail is opened. */
@Immutable
data class QariSummary(
    val id: String,
    val slug: String,
    val name: String,
    val arabicName: String? = null,
    val portraitUrl: String? = null,
    val countryCode: String? = null,
    val providerProfileUrl: String? = null,
    val provenance: ContentProvenance,
    val aliases: List<String> = emptyList()
)

@Immutable
data class QariDirectoryPage(
    val items: List<QariSummary>,
    val page: Int,
    val totalPages: Int,
    val totalItems: Int,
    val fromFallback: Boolean = false
)

/**
 * A provider portrait is usable only when it points at a real photo. Way2Quran
 * uses small-logo.png and social-media-logo.jpg for reciters without one, so
 * those placeholders must never be treated as a portrait.
 */
fun isUsableQariPhoto(url: String?): Boolean {
    val value = url?.trim().orEmpty()
    if (value.isEmpty()) return false
    val lower = value.lowercase(Locale.ROOT)
    return PLACEHOLDER_PHOTO_MARKERS.none { marker -> lower.contains(marker) }
}

private val PLACEHOLDER_PHOTO_MARKERS = listOf(
    "small-logo",
    "social-media-logo",
    "way2quran-icon",
    "main-logo",
    "default-logo",
    "placeholder"
)

/** Maps a full collection to the lightweight directory shape. */
fun QariCollection.toSummary(): QariSummary = QariSummary(
    id = qari.id,
    slug = qari.providerSlug ?: qari.id,
    name = qari.name,
    arabicName = qari.arabicName,
    portraitUrl = qari.portraitUrl?.takeIf { isUsableQariPhoto(it) },
    countryCode = qari.countryCode,
    providerProfileUrl = qari.providerProfileUrl,
    provenance = qari.provenance,
    aliases = qari.aliases
)

enum class VerificationStatus { SOURCE_VERIFIED, UNVERIFIED }

@Immutable
data class ContentProvenance(
    val providerId: String,
    val providerName: String,
    val sourceUrl: String,
    val retrievedAtMs: Long,
    val verification: VerificationStatus,
    val usageNote: String
)

@Immutable
data class QariCatalogResult(
    val featured: List<QariCollection>,
    val all: List<QariCollection>,
    val provenance: ContentProvenance,
    val remoteAvailable: Boolean,
    val stale: Boolean,
    val errorMessage: String? = null
) {
    fun findById(id: String?): QariCollection? =
        if (id == null) null else all.firstOrNull { it.qari.id == id }

    fun findByPlaybackId(reciterId: Int): QariCollection? =
        all.firstOrNull { it.playbackReciterId == reciterId }

    fun findByLegacyReciterId(reciterId: Int): QariCollection? =
        all.firstOrNull { it.qari.legacyReciterId == reciterId }
}

/** One provider implementation can be swapped without changing Home or the UI. */
interface QariCatalogProvider {
    val id: String
    val displayName: String
    val sourceUrl: String
    suspend fun fetch(): QariProviderResult
}

@Immutable
data class QariProviderResult(
    val qaris: List<QariCollection>,
    val provenance: ContentProvenance,
    val rawJson: String? = null
)

/**
 * Process-wide catalog snapshot. Home, the qari page, and the mini player all
 * read the same object so a portrait resolved in one place is available in the
 * others without extra provider calls.
 */
object QariCatalogStore {
    private val _state = MutableStateFlow<QariCatalogResult?>(null)
    val state: StateFlow<QariCatalogResult?> = _state.asStateFlow()

    fun publish(result: QariCatalogResult) {
        _state.value = result
    }

    fun current(): QariCatalogResult? = _state.value

    fun findById(id: String?): QariCollection? = _state.value?.findById(id)

    fun findByPlaybackId(reciterId: Int): QariCollection? =
        _state.value?.findByPlaybackId(reciterId)

    /** Replaces a detail entry after an on-demand fetch without losing order. */
    fun updateQari(collection: QariCollection) {
        val current = _state.value ?: return
        val exists = current.all.any { it.qari.id == collection.qari.id }
        val all = if (exists) {
            current.all.map { if (it.qari.id == collection.qari.id) collection else it }
        } else {
            current.all + collection
        }
        val featured = current.featured.map {
            if (it.qari.id == collection.qari.id) collection else it
        }
        _state.value = current.copy(featured = featured, all = all)
    }
}

private const val WAY2QURAN_BASE = "https://way2quran.com/api/public/v1"
private const val CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L
private const val WAY2QURAN_DIRECTORY_PAGE_SIZE = 100
private const val WAY2QURAN_DIRECTORY_MAX_PAGES = 20

private val WAY2QURAN_USAGE =
    "Metadata dan foto dari Way2Quran Public API v1. Audio dialirkan dari media.way2quran.com; " +
        "tinjau ketentuan penggunaan sebelum distribusi produksi."

private val MP3QURAN_USAGE =
    "Metadata dan audio dari MP3Quran API v3. Audio dialirkan dari CDN penyedia; " +
        "tinjau ketentuan penggunaan sebelum distribusi produksi."

private fun way2QuranProvenance(retrievedAt: Long = System.currentTimeMillis()): ContentProvenance =
    ContentProvenance(
        providerId = "way2quran",
        providerName = "Way2Quran",
        sourceUrl = WAY2QURAN_BASE,
        retrievedAtMs = retrievedAt,
        verification = VerificationStatus.SOURCE_VERIFIED,
        usageNote = WAY2QURAN_USAGE
    )

private fun mp3QuranProvenance(retrievedAt: Long = System.currentTimeMillis()): ContentProvenance =
    ContentProvenance(
        providerId = "mp3quran",
        providerName = "MP3Quran",
        sourceUrl = "https://mp3quran.net/api/v3/reciters?language=eng",
        retrievedAtMs = retrievedAt,
        verification = VerificationStatus.SOURCE_VERIFIED,
        usageNote = MP3QURAN_USAGE
    )

internal val RIWAYAH_HAFS = Riwayah(
    id = "hafs-an-asim",
    name = "Hafsh 'an Ashim",
    arabicName = "حفص عن عاصم"
)

internal fun riwayahForSlug(slug: String): Riwayah = when (slug) {
    "hafs-an-asim" -> RIWAYAH_HAFS
    "warsh-an-nafi" -> Riwayah(slug, "Warsh 'an Nafi'", "ورش عن نافع")
    "qalun-an-nafi" -> Riwayah(slug, "Qalun 'an Nafi'", "قالون عن نافع")
    "ad-duri-an-abu-amr" -> Riwayah(slug, "Ad-Duri 'an Abi Amr", "الدوري عن أبي عمرو")
    "ad-duri-an-al-kisai" -> Riwayah(slug, "Ad-Duri 'an Al-Kisa'i", "الدوري عن الكسائي")
    "shubah-an-asim" -> Riwayah(slug, "Syu'bah 'an Ashim", "شعبة عن عاصم")
    "ibn-dhakwan-an-ibn-amir" -> Riwayah(slug, "Ibn Dhakwan 'an Ibn Amir", "ابن ذكوان عن ابن عامر")
    "qunbul-an-ibn-kathir" -> Riwayah(slug, "Qunbul 'an Ibn Kathir", "قنبل عن ابن كثير")
    "abi-al-harith-an-al-kisai" -> Riwayah(slug, "Abi al-Harith 'an Al-Kisa'i", "أبي الحارث عن الكسائي")
    else -> Riwayah(slug, prettifySlug(slug))
}

private fun prettifySlug(slug: String): String = slug
    .split('-')
    .filter { it.isNotBlank() }
    .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }

private fun styleFrom(raw: String?): RecitationStyle = when (raw?.lowercase(Locale.ROOT)) {
    "mujawwad", "mujawad" -> RecitationStyle.MUJAWWAD
    "murattal", "muratall" -> RecitationStyle.MURATTAL
    "moaallam", "muallam", "muallim", "moallim" -> RecitationStyle.MUALLIM
    "featured" -> RecitationStyle.FEATURED
    else -> RecitationStyle.OTHER
}

private fun parseSurahSpec(spec: String): Set<Int> {
    if (spec.isBlank()) return emptySet()
    val result = linkedSetOf<Int>()
    spec.split(',').forEach { part ->
        val range = part.trim().split('-')
        if (range.size == 2) {
            val start = range[0].trim().toIntOrNull() ?: return@forEach
            val end = range[1].trim().toIntOrNull() ?: return@forEach
            if (start <= end) for (n in start..end) if (n in 1..114) result += n
        } else {
            part.trim().toIntOrNull()?.takeIf { it in 1..114 }?.let(result::add)
        }
    }
    return result
}

private fun JSONArray.toSurahSet(): Set<Int> {
    val result = linkedSetOf<Int>()
    for (i in 0 until length()) {
        val n = optInt(i, 0)
        if (n in 1..114) result += n
    }
    return result
}

internal fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).trim().takeIf { it.isNotBlank() }

private fun JSONObject.intOrNull(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

private fun stableProviderId(slug: String): Int =
    1_000_000 + ((slug.hashCode() and 0x7fffffff) % 1_000_000)

internal fun preferredRecitationId(recitations: List<Recitation>): String? =
    recitations.firstOrNull { it.riwayah.id == RIWAYAH_HAFS.id && it.availability.isComplete }?.id
        ?: recitations.firstOrNull { it.availability.isComplete }?.id
        ?: recitations.firstOrNull()?.id

private val MP3QURAN_SERVERS: Map<Int, String> = mapOf(
    51 to "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r3/",
    54 to "https://cdn.mp3quran.net/audio/abdulrahman-sudais/r1/",
    31 to "https://cdn.mp3quran.net/audio/saud-shuraim/r1/",
    4 to "https://cdn.mp3quran.net/audio/abubakr-shatri/r1/",
    30 to "https://cdn.mp3quran.net/audio/saad-ghamdi/r1/",
    92 to "https://cdn.mp3quran.net/audio/yasser-dosari/r1/",
    102 to "https://cdn.mp3quran.net/audio/maher-muaiqly/r1/",
    123 to "https://cdn.mp3quran.net/audio/mishary-alafasy/r1/",
    118 to "https://cdn.mp3quran.net/audio/mahmoud-husary/r1/",
    112 to "https://cdn.mp3quran.net/audio/muhammad-minshawi/r1/",
    106 to "https://cdn.mp3quran.net/audio/muhammad-tablawi/r1/",
    89 to "https://cdn.mp3quran.net/audio/hani-rifai/r1/"
)

private data class CuratedEdition(
    val slug: String,
    val name: String,
    val style: String?,
    val surahs: String,
    val audioTemplate: String
)

private data class CuratedQari(
    val slug: String,
    val mp3quranId: Int,
    val displayName: String,
    val arabicName: String,
    val countryCode: String,
    val photoUrl: String,
    val pageUrl: String,
    val legacyReciterId: Int?,
    val editions: List<CuratedEdition>
)

/**
 * Verified Way2Quran snapshot (2 Dec 2026). Photo URLs and audio templates were
 * read from the provider API, never guessed. This is only the offline seed;
 * the repository refreshes it from the live API and caches the result for 24h.
 */
private val CURATED_WAY2QURAN: List<CuratedQari> = listOf(
    CuratedQari(
        slug = "abdul-basit-abdul-samad",
        mp3quranId = 51,
        displayName = "Abdulbasit Abdulsamad",
        arabicName = "عبد الباسط عبد الصمد",
        countryCode = "EG",
        photoUrl = "https://media.way2quran.com/imgs/abdul-basit-abdul-samad.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/abdul-basit-abdul-samad",
        legacyReciterId = 2,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", "mujawwad", "1-114", "https://media.way2quran.com/abdul-basit-abdul-samad-mujawwad/hafs-an-asim/{surah}.mp3"),
            CuratedEdition("warsh-an-nafi", "Warsh an Nafi", null, "1-114", "https://media.way2quran.com/abdul-basit-abdul-samad/warsh-an-nafi/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "abdul-rahman-al-sudais",
        mp3quranId = 54,
        displayName = "Abdulrahman Alsudaes",
        arabicName = "عبد الرحمن السديس",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/abdul-rahman-al-sudais.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/abdul-rahman-al-sudais",
        legacyReciterId = 3,
        editions = emptyList()
    ),
    CuratedQari(
        slug = "saud-al-shuraim",
        mp3quranId = 31,
        displayName = "Saud Al-Shuraim",
        arabicName = "سعود الشريم",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/saud-al-shuraim.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/saud-al-shuraim",
        legacyReciterId = 10,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/saud-al-shuraim/hafs-an-asim/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "abu-bakr-al-shatri",
        mp3quranId = 4,
        displayName = "Shaik Abu Bakr Al Shatri",
        arabicName = "أبو بكر الشاطري",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/abu-bakr-al-shatri.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/abu-bakr-al-shatri",
        legacyReciterId = 4,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/abu-bakr-al-shatri/hafs-an-asim/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "saad-al-ghamdi",
        mp3quranId = 30,
        displayName = "Saad Al-Ghamdi",
        arabicName = "سعد الغامدي",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/saad-al-ghamdi.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/saad-al-ghamdi",
        legacyReciterId = null,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/saad-al-ghamdi/hafs-an-asim/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "yasser-al-dosary",
        mp3quranId = 92,
        displayName = "Yasser Al-Dosari",
        arabicName = "ياسر الدوسري",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/yasser-al-dosary.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/yasser-al-dosary",
        legacyReciterId = null,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/yasser-al-dosary/hafs-an-asim/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "maher-almaikulai",
        mp3quranId = 102,
        displayName = "Maher Al Meaqli",
        arabicName = "ماهر المعيقلي",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/maher-almaikulai.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/maher-almaikulai",
        legacyReciterId = null,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/maher-almaikulai/hafs-an-asim/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "mishary-alafasy",
        mp3quranId = 123,
        displayName = "Mishary Alafasi",
        arabicName = "مشاري راشد العفاسي",
        countryCode = "KW",
        photoUrl = "https://media.way2quran.com/imgs/mishary-alafasy.webp",
        pageUrl = "https://way2quran.com/ar/reciters/mishary-alafasy",
        legacyReciterId = 7,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/mishary-alafasy/hafs-an-asim/{surah}.mp3"),
            CuratedEdition("ishaq-al-waraq-and-idris-al-haddad-from-behind-al-bazr", "Ishaq al-Waraq and Idris al-Haddad from behind Al-Bazr", null, "1-114", "https://media.way2quran.com/mishary-alafasy/ishaq-al-waraq-and-idris-al-haddad-from-behind-al-bazr/{surah}.mp3"),
            CuratedEdition("ad-duri-an-al-kisai", "Ad-Duri an Al-Kisai", null, "1-114", "https://media.way2quran.com/mishary-alafasy/ad-duri-an-al-kisai/{surah}.mp3"),
            CuratedEdition("shubah-an-asim", "Shubah an Asim", null, "1-114", "https://media.way2quran.com/mishary-alafasy/shubah-an-asim/{surah}.mp3"),
            CuratedEdition("ibn-dhakwan-an-ibn-amir", "Ibn Dhakwan an Ibn Amir", null, "1-114", "https://media.way2quran.com/mishary-alafasy/ibn-dhakwan-an-ibn-amir/{surah}.mp3"),
            CuratedEdition("qunbul-an-ibn-kathir", "Qunbul an Ibn Kathir", null, "1,2", "https://media.way2quran.com/mishary-alafasy/qunbul-an-ibn-kathir/{surah}.mp3"),
            CuratedEdition("abi-al-harith-an-al-kisai", "Abi al-Harith an Al-Kisai", null, "1,2", "https://media.way2quran.com/mishary-alafasy/abi-al-harith-an-al-kisai/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "mahmoud-khalil-al-hosary",
        mp3quranId = 118,
        displayName = "Mahmoud Khalil Al-Hussary",
        arabicName = "محمود خليل الحصري",
        countryCode = "EG",
        photoUrl = "https://media.way2quran.com/imgs/mahmoud-khalil-al-hosary.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/mahmoud-khalil-al-hosary",
        legacyReciterId = 6,
        editions = listOf(
            CuratedEdition("qalun-an-nafi", "Qalun an Nafi", null, "1-114", "https://media.way2quran.com/mahmoud-khalil-al-hosary/qalun-an-nafi/{surah}.mp3"),
            CuratedEdition("ad-duri-an-abu-amr", "Ad-Duri an Abu Amr", null, "1-114", "https://media.way2quran.com/mahmoud-khalil-al-hosary/ad-duri-an-abu-amr/{surah}.mp3"),
            CuratedEdition("hafs-an-asim", "Hafs An Asim", "murattal", "1-114", "https://media.way2quran.com/mahmoud-khalil-al-hosary-(reciter)/hafs-an-asim/{surah}.mp3"),
            CuratedEdition("warsh-an-nafi", "Warsh an Nafi", "murattal", "1-114", "https://media.way2quran.com/mahmoud-khalil-al-hosary/warsh-an-nafi/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "muhammad-siddiq-al-minshawi",
        mp3quranId = 112,
        displayName = "Mohammed Siddiq Al-Minshawi",
        arabicName = "محمد صديق المنشاوي",
        countryCode = "EG",
        photoUrl = "https://media.way2quran.com/imgs/muhammad-siddiq-al-minshawi.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/muhammad-siddiq-al-minshawi",
        legacyReciterId = 9,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", "mujawwad", "1-114", "https://media.way2quran.com/muhammad-siddiq-al-minshawi-(mujawd)/hafs-an-asim/{surah}.mp3")
        )
    ),
    CuratedQari(
        slug = "muhammad-mahmoud-al-tablawi",
        mp3quranId = 106,
        displayName = "Mohammad Al-Tablaway",
        arabicName = "محمد محمود الطبلاوي",
        countryCode = "EG",
        photoUrl = "https://media.way2quran.com/imgs/muhammad-mahmoud-al-tablawi.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/muhammad-mahmoud-al-tablawi",
        // Quran.com id 11 is Abdul Muhsin Al-Qasim today, not Tablawi.
        legacyReciterId = null,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/muhammad-mahmoud-al-tablawi/hafs-an-asim/{surah}.MP3")
        )
    ),
    CuratedQari(
        slug = "hani-al-rifai",
        mp3quranId = 89,
        displayName = "Hani Arrifai",
        arabicName = "هاني الرفاعي",
        countryCode = "SA",
        photoUrl = "https://media.way2quran.com/imgs/hani-al-rifai.jpg",
        pageUrl = "https://way2quran.com/ar/reciters/hani-al-rifai",
        legacyReciterId = 5,
        editions = listOf(
            CuratedEdition("hafs-an-asim", "Hafs An Asim", null, "1-114", "https://media.way2quran.com/hani-al-rifai/hafs-an-asim/{surah}.mp3")
        )
    )
)

private fun curatedToCollection(
    curated: CuratedQari,
    provenance: ContentProvenance
): QariCollection {
    val qariId = "way2quran:" + curated.slug
    val recitations = curated.editions.map { edition ->
        Recitation(
            id = qariId + ":" + edition.slug,
            qariId = qariId,
            title = edition.name,
            riwayah = riwayahForSlug(edition.slug),
            style = styleFrom(edition.style),
            availability = SurahAvailability(parseSurahSpec(edition.surahs)),
            audioUrlTemplate = edition.audioTemplate,
            editionSlug = edition.slug,
            provenance = provenance
        )
    }.ifEmpty {
        listOf(mp3QuranFallbackRecitation(curated.mp3quranId, qariId))
    }
    return QariCollection(
        qari = Qari(
            id = qariId,
            providerId = curated.mp3quranId,
            name = curated.displayName,
            arabicName = curated.arabicName,
            legacyReciterId = curated.legacyReciterId,
            providerSlug = curated.slug,
            portraitUrl = curated.photoUrl,
            countryCode = curated.countryCode,
            providerProfileUrl = curated.pageUrl,
            provenance = provenance
        ),
        recitations = recitations,
        preferredRecitationId = preferredRecitationId(recitations)
    )
}

private fun mp3QuranFallbackRecitation(mp3quranId: Int, qariId: String): Recitation {
    val server = MP3QURAN_SERVERS[mp3quranId]
        ?: throw IllegalStateException("No MP3Quran fallback server for id " + mp3quranId)
    return Recitation(
        id = qariId + ":mp3quran:" + mp3quranId,
        qariId = qariId,
        title = "Hafsh 'an Ashim - Murattal",
        riwayah = RIWAYAH_HAFS,
        style = RecitationStyle.MURATTAL,
        availability = SurahAvailability((1..114).toSet()),
        baseUrl = server,
        audioUrlTemplate = server.trimEnd('/') + "/{surah}.mp3",
        editionSlug = "hafs-an-asim",
        provenance = mp3QuranProvenance()
    )
}

/**
 * Bundled, curated snapshot. Photos are the real provider URLs verified on
 * 2 Dec 2026; audio uses Way2Quran when an edition exists and MP3Quran for the
 * one reciter whose Way2Quran detail currently has no recitation.
 */
object BundledQariProvider : QariCatalogProvider {
    override val id = "way2quran-bundled"
    override val displayName = "Way2Quran (snapshot)"
    override val sourceUrl = WAY2QURAN_BASE

    private val retrievedAt = 1_796_169_600_000L

    override suspend fun fetch(): QariProviderResult = snapshot()

    fun snapshot(): QariProviderResult {
        val provenance = way2QuranProvenance(retrievedAt)
        val qaris = CURATED_WAY2QURAN.map { curatedToCollection(it, provenance) }
        return QariProviderResult(qaris, provenance)
    }
}

/**
 * MP3Quran public API v3. Kept as an audio fallback and as a source for
 * reciters that are not present in Way2Quran's curated set.
 */
class Mp3QuranQariProvider(
    private val language: String = "eng"
) : QariCatalogProvider {
    override val id = "mp3quran"
    override val displayName = "MP3Quran"
    override val sourceUrl = "https://mp3quran.net/api/v3/reciters?language=" + language

    override suspend fun fetch(): QariProviderResult = withContext(Dispatchers.IO) {
        val raw = getText(sourceUrl)
        val provenance = mp3QuranProvenance()
        QariProviderResult(parse(raw, provenance), provenance, raw)
    }

    fun parse(raw: String, provenance: ContentProvenance): List<QariCollection> {
        val root = runCatching { JSONObject(raw) }.getOrElse {
            throw IOException("Format katalog qari tidak dikenali")
        }
        val reciters = root.optJSONArray("reciters") ?: JSONArray()
        val result = ArrayList<QariCollection>(reciters.length())
        for (i in 0 until reciters.length()) {
            val item = reciters.optJSONObject(i) ?: continue
            val providerId = item.optInt("id", 0)
            val name = item.optString("name").trim()
            if (providerId <= 0 || name.isBlank()) continue
            val qariId = "mp3quran:" + providerId
            val moshafList = item.optJSONArray("moshaf") ?: JSONArray()
            val recitations = ArrayList<Recitation>(moshafList.length())
            for (j in 0 until moshafList.length()) {
                val moshaf = moshafList.optJSONObject(j) ?: continue
                parseRecitation(providerId, qariId, moshaf, provenance)?.let(recitations::add)
            }
            if (recitations.isEmpty()) continue
            result += QariCollection(
                qari = Qari(
                    id = qariId,
                    providerId = providerId,
                    name = name,
                    legacyReciterId = null,
                    provenance = provenance
                ),
                recitations = recitations,
                preferredRecitationId = preferredRecitationId(recitations)
            )
        }
        return result
    }

    private fun parseRecitation(
        providerId: Int,
        qariId: String,
        moshaf: JSONObject,
        provenance: ContentProvenance
    ): Recitation? {
        val moshafId = moshaf.optInt("id", 0)
        val server = moshaf.optString("server").trim()
        if (server.isBlank()) return null
        val numbers = parseSurahList(moshaf.optString("surah_list"))
        if (numbers.isEmpty()) return null
        val rawName = moshaf.optString("name").trim().ifBlank { "Tilawah" }
        val rewayaId = moshaf.optInt("rewaya_id", 0)
        val riwayahName = rawName.substringBefore(" - ").trim().ifBlank { "Riwayat" }
        val riwayah = RIWAYAH_BY_PROVIDER_ID[rewayaId] ?: Riwayah(
            id = "mp3quran:riwayah:" + rewayaId,
            name = riwayahName
        )
        val style = when {
            rawName.contains("Mojawwad", ignoreCase = true) ||
                rawName.contains("Mujawwad", ignoreCase = true) -> RecitationStyle.MUJAWWAD
            rawName.contains("Mo'lim", ignoreCase = true) ||
                rawName.contains("Muallim", ignoreCase = true) -> RecitationStyle.MUALLIM
            rawName.contains("Murattal", ignoreCase = true) -> RecitationStyle.MURATTAL
            rawName.contains("Featured", ignoreCase = true) -> RecitationStyle.FEATURED
            else -> RecitationStyle.OTHER
        }
        val base = server.trimEnd('/')
        return Recitation(
            id = qariId + ":" + moshafId,
            qariId = qariId,
            title = rawName,
            riwayah = riwayah,
            style = style,
            availability = SurahAvailability(numbers),
            baseUrl = base,
            audioUrlTemplate = base + "/{surah}.mp3",
            editionSlug = "mp3quran:" + moshafId,
            provenance = provenance
        )
    }

    private fun parseSurahList(raw: String): Set<Int> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .asSequence()
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..114 }
            .toSet()
    }
}

/**
 * Way2Quran Public API v1. Fetches the curated 12 reciters, their real photos,
 * recitation editions, and one verified audio sample per edition so a
 * {surah} URL template can be derived without 114 requests.
 */
class Way2QuranQariProvider : QariCatalogProvider {
    override val id = "way2quran"
    override val displayName = "Way2Quran"
    override val sourceUrl = WAY2QURAN_BASE

    private val audioSemaphore = Semaphore(4)
    private val directorySemaphore = Semaphore(4)

    override suspend fun fetch(): QariProviderResult = fetchCurated()

    suspend fun fetchCurated(): QariProviderResult = coroutineScope {
        val provenance = way2QuranProvenance()
        val qaris = CURATED_WAY2QURAN.map { curated ->
            async {
                runCatching { fetchOne(curated, provenance) }.getOrNull()
            }
        }.awaitAll().filterNotNull()
        QariProviderResult(qaris, provenance)
    }

    suspend fun fetchDetail(qariId: String): QariCollection? = withContext(Dispatchers.IO) {
        val slug = qariId.removePrefix("way2quran:")
        val curated = CURATED_WAY2QURAN.firstOrNull { it.slug == slug }
        if (curated != null) {
            runCatching { fetchOne(curated, way2QuranProvenance()) }.getOrNull()
        } else {
            runCatching { fetchUnknown(slug, way2QuranProvenance()) }.getOrNull()
        }
    }

    suspend fun fetchPage(
        page: Int,
        query: String = "",
        pageSize: Int = 30
    ): QariDirectoryPage = withContext(Dispatchers.IO) {
        val params = buildString {
            append("page=").append(page.coerceAtLeast(1))
            append("&pageSize=").append(pageSize.coerceIn(1, 100))
            if (query.isNotBlank()) {
                append("&q=").append(URLEncoder.encode(query.trim(), "UTF-8"))
            }
        }
        val root = JSONObject(getText(WAY2QURAN_BASE + "/reciters?" + params))
        val items = parseDirectoryItems(root, way2QuranProvenance())
        val pagination = root.optJSONObject("pagination")
        QariDirectoryPage(
            items = items,
            page = pagination?.optInt("currentPage", page) ?: page,
            totalPages = pagination?.optInt("totalPages", 1) ?: 1,
            totalItems = pagination?.optInt("totalItems", items.size) ?: items.size
        )
    }

    /**
     * Loads every directory page once so the app can search locally and show
     * only reciters whose provider entry has a real portrait. A full refresh is
     * about 14 requests per day, far below Way2Quran's daily limit.
     */
    suspend fun fetchFullDirectory(): List<QariSummary> = coroutineScope {
        val provenance = way2QuranProvenance()
        val first = fetchDirectoryPage(1)
        val totalPages = first.optJSONObject("pagination")?.optInt("totalPages", 1) ?: 1
        if (totalPages > WAY2QURAN_DIRECTORY_MAX_PAGES) {
            throw IOException(
                "Direktori Way2Quran melebihi " + WAY2QURAN_DIRECTORY_MAX_PAGES + " halaman."
            )
        }
        val roots = if (totalPages <= 1) {
            listOf(first)
        } else {
            listOf(first) + (2..totalPages).map { page ->
                async { fetchDirectoryPage(page) }
            }.awaitAll()
        }
        roots.asSequence()
            .flatMap { root -> parseDirectoryItems(root, provenance).asSequence() }
            .distinctBy { it.slug }
            .toList()
    }

    private suspend fun fetchDirectoryPage(page: Int): JSONObject =
        directorySemaphore.withPermit {
            var lastError: Throwable? = null
            repeat(2) { attempt ->
                try {
                    return@withPermit JSONObject(getText(directoryUrl(page)))
                } catch (t: Throwable) {
                    lastError = t
                    if (attempt == 0) delay(400)
                }
            }
            throw IOException("Halaman direktori " + page + " gagal dimuat.", lastError)
        }

    private fun directoryUrl(page: Int): String =
        WAY2QURAN_BASE + "/reciters?page=" + page +
            "&pageSize=" + WAY2QURAN_DIRECTORY_PAGE_SIZE

    private fun parseDirectoryItems(
        root: JSONObject,
        provenance: ContentProvenance
    ): List<QariSummary> {
        val data = root.optJSONArray("data") ?: return emptyList()
        val items = ArrayList<QariSummary>(data.length())
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val slug = item.stringOrNull("slug") ?: continue
            val name = item.stringOrNull("nameEn") ?: continue
            val photo = item.stringOrNull("photoUrl")
            if (!isUsableQariPhoto(photo)) continue
            items += QariSummary(
                id = "way2quran:" + slug,
                slug = slug,
                name = name,
                arabicName = item.stringOrNull("nameAr"),
                portraitUrl = photo,
                countryCode = item.stringOrNull("countryCode"),
                providerProfileUrl = item.stringOrNull("pageUrl"),
                provenance = provenance
            )
        }
        return items
    }

    private suspend fun fetchOne(curated: CuratedQari, provenance: ContentProvenance): QariCollection {
        val detail = JSONObject(getText(WAY2QURAN_BASE + "/reciters/" + curated.slug)).optJSONObject("data")
            ?: throw IOException("Detail qari " + curated.slug + " kosong")
        val qariId = "way2quran:" + curated.slug
        val recitations = parseEditions(detail, qariId, provenance).ifEmpty {
            listOf(mp3QuranFallbackRecitation(curated.mp3quranId, qariId))
        }
        val qari = Qari(
            id = qariId,
            providerId = curated.mp3quranId,
            name = detail.stringOrNull("nameEn") ?: curated.displayName,
            arabicName = detail.stringOrNull("nameAr") ?: curated.arabicName,
            legacyReciterId = curated.legacyReciterId,
            providerSlug = curated.slug,
            portraitUrl = detail.stringOrNull("photoUrl")?.takeIf { isUsableQariPhoto(it) }
                ?: curated.photoUrl,
            countryCode = detail.stringOrNull("countryCode") ?: curated.countryCode,
            providerProfileUrl = detail.stringOrNull("pageUrl") ?: curated.pageUrl,
            provenance = provenance
        )
        return QariCollection(
            qari = qari,
            recitations = recitations,
            preferredRecitationId = preferredRecitationId(recitations)
        )
    }

    private suspend fun fetchUnknown(slug: String, provenance: ContentProvenance): QariCollection {
        val detail = JSONObject(getText(WAY2QURAN_BASE + "/reciters/" + slug)).optJSONObject("data")
            ?: throw IOException("Detail qari " + slug + " kosong")
        val qariId = "way2quran:" + slug
        val recitations = parseEditions(detail, qariId, provenance)
        return QariCollection(
            qari = Qari(
                id = qariId,
                providerId = stableProviderId(slug),
                name = detail.stringOrNull("nameEn") ?: prettifySlug(slug),
                arabicName = detail.stringOrNull("nameAr"),
                providerSlug = slug,
                portraitUrl = detail.stringOrNull("photoUrl")?.takeIf { isUsableQariPhoto(it) },
                countryCode = detail.stringOrNull("countryCode"),
                providerProfileUrl = detail.stringOrNull("pageUrl"),
                provenance = provenance
            ),
            recitations = recitations,
            preferredRecitationId = preferredRecitationId(recitations)
        )
    }

    private suspend fun parseEditions(
        detail: JSONObject,
        qariId: String,
        provenance: ContentProvenance
    ): List<Recitation> = coroutineScope {
        val array = detail.optJSONArray("recitations") ?: JSONArray()
        val seen = HashSet<String>()
        val editions = ArrayList<Pair<JSONObject, String>>()
        for (i in 0 until array.length()) {
            val edition = array.optJSONObject(i) ?: continue
            val slug = edition.stringOrNull("slug") ?: continue
            if (!seen.add(slug)) continue
            val surahs = edition.optJSONArray("surahs") ?: JSONArray()
            if (surahs.length() == 0) continue
            editions += edition to slug
        }
        editions.map { (edition, slug) ->
            async {
                runCatching { resolveEdition(qariId, slug, edition, provenance) }.getOrNull()
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun resolveEdition(
        qariId: String,
        editionSlug: String,
        edition: JSONObject,
        provenance: ContentProvenance
    ): Recitation? {
        val slug = qariId.removePrefix("way2quran:")
        val surahs = edition.optJSONArray("surahs")?.toSurahSet() ?: emptySet()
        // Some reciters start at a later surah, so sample the first one that
        // the edition actually publishes instead of assuming Al-Fatihah.
        val firstSurah = surahs.minOrNull() ?: return null
        val audio = audioSemaphore.withPermit {
            JSONObject(getText(WAY2QURAN_BASE + "/audio/" + slug + "/" + editionSlug + "/" + firstSurah))
        }
        if (audio.optString("status") != "success") return null
        val data = audio.optJSONObject("data") ?: return null
        val sample = data.stringOrNull("url") ?: return null
        val sampleNumber = firstSurah.toString().padStart(3, '0')
        val match = Regex("""${Regex.escape(sampleNumber)}(\.[A-Za-z0-9]+)$""").find(sample) ?: return null
        val template = sample.substring(0, match.range.first) + "{surah}" + match.groupValues[1]
        val riwayah = riwayahForSlug(editionSlug)
        val style = styleFrom(data.stringOrNull("style") ?: edition.stringOrNull("style"))
        return Recitation(
            id = qariId + ":" + editionSlug,
            qariId = qariId,
            title = riwayah.name,
            riwayah = riwayah,
            style = style,
            availability = SurahAvailability(surahs),
            audioUrlTemplate = template,
            editionSlug = editionSlug,
            provenance = provenance
        )
    }
}

/**
 * Loads the curated catalog with a bundled fallback and a 24 hour disk cache.
 * Remote failure is non-fatal: Home keeps working with the verified snapshot.
 */
class QariCatalogRepository internal constructor(context: Context) {
    private val cacheFile = File(context.filesDir, "qari_catalog_way2quran_v3.json")
    private val directoryCacheFile = File(context.filesDir, "qari_directory_way2quran_v1.json")
    private val directoryMutex = Mutex()

    @Volatile
    private var directoryCache: List<QariSummary>? = null
    private val way2quran = Way2QuranQariProvider()
    private val mp3quran = Mp3QuranQariProvider()
    private val bundled = BundledQariProvider
    private val quranify by lazy { readQuranifyCatalog(context.assets) }
    private val quranifyDirectory by lazy { quranify.map { it.toSummary() } }

    // Merge after reading the Way2Quran cache so upgrades always use the packaged recording IDs.
    private fun QariCatalogResult.withQuranify() = copy(
        featured = featured + quranify.filter { it.qari.isNew },
        all = all + quranify
    )

    suspend fun load(forceRefresh: Boolean = false, english: Boolean = false): QariCatalogResult = withContext(Dispatchers.IO) {
        loadWay2Quran(forceRefresh, english).withQuranify().also(QariCatalogStore::publish)
    }

    private suspend fun loadWay2Quran(forceRefresh: Boolean, english: Boolean): QariCatalogResult {
        val fallback = bundled.snapshot()
        val cacheFresh = cacheFile.exists() &&
            System.currentTimeMillis() - cacheFile.lastModified() < CACHE_MAX_AGE_MS

        if (!forceRefresh && cacheFresh) {
            decodeCatalog(readCache())?.let { cached ->
                val merged = mergeWithFallback(cached.all, fallback.qaris)
                return cached.copy(
                    featured = merged,
                    all = merged,
                    stale = false,
                    errorMessage = null
                )
            }
        }

        var error: String? = null
        try {
            val live = way2quran.fetch()
            if (live.qaris.isNotEmpty()) {
                val merged = mergeWithFallback(live.qaris, fallback.qaris)
                val result = QariCatalogResult(
                    featured = merged,
                    all = merged,
                    provenance = live.provenance,
                    remoteAvailable = true,
                    stale = false
                )
                writeCache(encodeCatalog(result))
                return result
            }
            error = if (english) "Way2Quran did not return any reciter data." else "Way2Quran belum mengembalikan data qari."
        } catch (t: Throwable) {
            error = friendlyError(t, english)
        }

        decodeCatalog(readCache())?.let { cached ->
            val merged = mergeWithFallback(cached.all, fallback.qaris)
            return cached.copy(
                featured = merged,
                all = merged,
                stale = true,
                errorMessage = error
            )
        }

        return QariCatalogResult(
            featured = fallback.qaris,
            all = fallback.qaris,
            provenance = fallback.provenance,
            remoteAvailable = false,
            stale = true,
            errorMessage = error
        )
    }

    fun bundled(): QariCatalogResult {
        val snapshot = bundled.snapshot()
        return QariCatalogResult(
            featured = snapshot.qaris,
            all = snapshot.qaris,
            provenance = snapshot.provenance,
            remoteAvailable = false,
            stale = true
        ).withQuranify()
    }

    suspend fun loadDetail(qariId: String): QariCollection? = withContext(Dispatchers.IO) {
        QariCatalogStore.findById(qariId)?.takeIf { it.isPlayable }?.let { return@withContext it }
        if (qariId.startsWith("way2quran:")) {
            way2quran.fetchDetail(qariId)?.let { return@withContext it }
        }
        if (qariId.startsWith("quranify:")) {
            return@withContext quranify.firstOrNull { it.qari.id == qariId }
        }
        if (qariId.startsWith("mp3quran:")) {
            val id = qariId.removePrefix("mp3quran:").toIntOrNull()
            if (id != null) {
                runCatching {
                    mp3quran.fetch().qaris.firstOrNull { it.qari.providerId == id }
                }.getOrNull()?.let { return@withContext it }
            }
        }
        QariCatalogStore.findById(qariId)
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun searchDirectory(
        query: String,
        page: Int,
        pageSize: Int = 30
    ): QariDirectoryPage = withContext(Dispatchers.IO) {
        val directory = loadDirectory()
        val profiles = quranifyDirectory + directory.items
        val needle = query.trim()
        val items = if (needle.isEmpty()) {
            profiles
        } else {
            profiles.filter { entry ->
                entry.name.contains(needle, ignoreCase = true) ||
                    entry.arabicName?.contains(needle) == true ||
                    entry.slug.contains(needle, ignoreCase = true) ||
                    entry.provenance.providerName.contains(needle, ignoreCase = true) ||
                    entry.aliases.any { it.contains(needle, ignoreCase = true) }
            }
        }
        QariDirectoryPage(
            items = items,
            page = 1,
            totalPages = 1,
            totalItems = items.size,
            fromFallback = directory.fromFallback
        )
    }

    private data class DirectorySnapshot(
        val items: List<QariSummary>,
        val fromFallback: Boolean
    )

    /**
     * Returns the photo-bearing directory once per process. A fresh disk cache
     * avoids network work; a stale cache is still used when the provider is
     * offline so the screen never silently loses qaris.
     */
    private suspend fun loadDirectory(): DirectorySnapshot = directoryMutex.withLock {
        directoryCache?.let { return@withLock DirectorySnapshot(it, false) }
        readDirectoryCache(CACHE_MAX_AGE_MS)?.let { cached ->
            directoryCache = cached
            return@withLock DirectorySnapshot(cached, false)
        }
        val remote = runCatching { way2quran.fetchFullDirectory() }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            val ordered = prioritizeCurated(remote)
            directoryCache = ordered
            writeDirectoryCache(ordered)
            return@withLock DirectorySnapshot(ordered, false)
        }
        readDirectoryCache(Long.MAX_VALUE)?.let { stale ->
            directoryCache = stale
            return@withLock DirectorySnapshot(stale, false)
        }
        val fallback = bundled.snapshot().qaris
            .map { it.toSummary() }
            .filter { isUsableQariPhoto(it.portraitUrl) }
        DirectorySnapshot(fallback, true)
    }

    /** Keeps the curated Way2Quran profiles first within their directory. */
    private fun prioritizeCurated(items: List<QariSummary>): List<QariSummary> {
        val curatedSlugs = CURATED_WAY2QURAN.map { it.slug }.toSet()
        val (known, rest) = items.partition { it.slug in curatedSlugs }
        return known + rest
    }

    private fun readDirectoryCache(maxAgeMs: Long): List<QariSummary>? {
        return try {
            if (!directoryCacheFile.exists()) return null
            val age = System.currentTimeMillis() - directoryCacheFile.lastModified()
            if (age > maxAgeMs) return null
            val root = JSONObject(directoryCacheFile.readText())
            if (root.optInt("version", 0) != 1) return null
            val retrievedAt = root.optLong("retrievedAtMs", directoryCacheFile.lastModified())
            val provenance = way2QuranProvenance(retrievedAt)
            val array = root.optJSONArray("items") ?: return null
            val items = ArrayList<QariSummary>(array.length())
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val slug = item.stringOrNull("slug") ?: continue
                val name = item.stringOrNull("name") ?: continue
                val portrait = item.stringOrNull("portraitUrl")
                if (!isUsableQariPhoto(portrait)) continue
                items += QariSummary(
                    id = item.stringOrNull("id") ?: ("way2quran:" + slug),
                    slug = slug,
                    name = name,
                    arabicName = item.stringOrNull("arabicName"),
                    portraitUrl = portrait,
                    countryCode = item.stringOrNull("countryCode"),
                    providerProfileUrl = item.stringOrNull("providerProfileUrl"),
                    provenance = provenance
                )
            }
            items.ifEmpty { null }
        } catch (t: Throwable) {
            null
        }
    }

    private fun writeDirectoryCache(items: List<QariSummary>) {
        runCatching {
            val root = JSONObject()
            root.put("version", 1)
            root.put("retrievedAtMs", System.currentTimeMillis())
            val array = JSONArray()
            items.forEach { entry ->
                val item = JSONObject()
                item.put("id", entry.id)
                item.put("slug", entry.slug)
                item.put("name", entry.name)
                entry.arabicName?.let { item.put("arabicName", it) }
                entry.portraitUrl?.let { item.put("portraitUrl", it) }
                entry.countryCode?.let { item.put("countryCode", it) }
                entry.providerProfileUrl?.let { item.put("providerProfileUrl", it) }
                array.put(item)
            }
            root.put("items", array)
            directoryCacheFile.writeText(root.toString())
        }
    }

    private fun mergeWithFallback(
        live: List<QariCollection>,
        fallback: List<QariCollection>
    ): List<QariCollection> {
        val byId = live.associateBy { it.qari.id }
        val merged = fallback.map { seed ->
            val current = byId[seed.qari.id] ?: return@map seed
            val recitations = current.recitations.ifEmpty { seed.recitations }
            current.copy(
                qari = current.qari.copy(
                    name = current.qari.name.ifBlank { seed.qari.name },
                    arabicName = current.qari.arabicName ?: seed.qari.arabicName,
                    legacyReciterId = current.qari.legacyReciterId ?: seed.qari.legacyReciterId,
                    portraitUrl = current.qari.portraitUrl ?: seed.qari.portraitUrl,
                    countryCode = current.qari.countryCode ?: seed.qari.countryCode,
                    providerProfileUrl = current.qari.providerProfileUrl ?: seed.qari.providerProfileUrl
                ),
                recitations = recitations,
                preferredRecitationId = current.preferredRecitationId
                    ?: preferredRecitationId(recitations)
            )
        }
        val known = merged.map { it.qari.id }.toSet()
        return merged + live.filter { it.qari.id !in known }
    }

    private fun readCache(): String? = runCatching {
        cacheFile.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun writeCache(raw: String) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            cacheFile.writeText(raw)
        }
    }

    private fun friendlyError(t: Throwable, english: Boolean): String = when (t) {
        is java.net.UnknownHostException ->
            if (english) "No connection to update the reciter catalog." else "Tidak ada koneksi untuk memperbarui katalog qari."
        is java.net.SocketTimeoutException ->
            if (english) "Updating the reciter catalog timed out." else "Pembaruan katalog qari melewati batas waktu."
        else -> t.message?.takeIf { it.isNotBlank() }
            ?: if (english) "The reciter catalog could not be updated." else "Katalog qari belum dapat diperbarui."
    }

    companion object {
        @Volatile
        private var instance: QariCatalogRepository? = null

        fun get(context: Context): QariCatalogRepository =
            instance ?: synchronized(this) {
                instance ?: QariCatalogRepository(context.applicationContext).also { instance = it }
            }
    }
}

private fun encodeCatalog(result: QariCatalogResult): String {
    val root = JSONObject()
    root.put("version", 2)
    root.put("retrievedAtMs", System.currentTimeMillis())
    val qaris = JSONArray()
    result.featured.forEach { qaris.put(it.toJson()) }
    root.put("qaris", qaris)
    return root.toString()
}

private fun decodeCatalog(raw: String?): QariCatalogResult? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val root = JSONObject(raw)
        if (root.optInt("version", 0) < 2) return null
        val array = root.optJSONArray("qaris") ?: return null
        val qaris = ArrayList<QariCollection>(array.length())
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.toCollection()?.let(qaris::add)
        }
        if (qaris.isEmpty()) return null
        val provenance = qaris.first().qari.provenance
        QariCatalogResult(
            featured = qaris,
            all = qaris,
            provenance = provenance,
            remoteAvailable = true,
            stale = false
        )
    }.getOrNull()
}

private fun QariCollection.toJson(): JSONObject = JSONObject().apply {
    put("qari", qari.toJson())
    put("preferredRecitationId", preferredRecitationId ?: JSONObject.NULL)
    val recs = JSONArray()
    recitations.forEach { recs.put(it.toJson()) }
    put("recitations", recs)
}

private fun Qari.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("providerId", providerId)
    put("name", name)
    put("arabicName", arabicName ?: JSONObject.NULL)
    put("legacyReciterId", legacyReciterId ?: JSONObject.NULL)
    put("providerSlug", providerSlug ?: JSONObject.NULL)
    put("portraitUrl", portraitUrl ?: JSONObject.NULL)
    put("countryCode", countryCode ?: JSONObject.NULL)
    put("providerProfileUrl", providerProfileUrl ?: JSONObject.NULL)
    put("aliases", JSONArray(aliases))
    put("provenance", provenance.toJson())
}

private fun Recitation.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("qariId", qariId)
    put("title", title)
    put("riwayah", JSONObject().apply {
        put("id", riwayah.id)
        put("name", riwayah.name)
        put("arabicName", riwayah.arabicName ?: JSONObject.NULL)
    })
    put("style", style.name)
    put("availability", JSONArray(availability.surahNumbers.sorted()))
    put("baseUrl", baseUrl)
    put("audioUrlTemplate", audioUrlTemplate ?: JSONObject.NULL)
    put("editionSlug", editionSlug ?: JSONObject.NULL)
    put("provenance", provenance.toJson())
}

private fun ContentProvenance.toJson(): JSONObject = JSONObject().apply {
    put("providerId", providerId)
    put("providerName", providerName)
    put("sourceUrl", sourceUrl)
    put("retrievedAtMs", retrievedAtMs)
    put("verification", verification.name)
    put("usageNote", usageNote)
}

private fun JSONObject.toCollection(): QariCollection? = runCatching {
    val qari = getJSONObject("qari").toQari() ?: return null
    val recs = optJSONArray("recitations") ?: JSONArray()
    val recitations = ArrayList<Recitation>(recs.length())
    for (i in 0 until recs.length()) {
        recs.optJSONObject(i)?.toRecitation()?.let(recitations::add)
    }
    QariCollection(
        qari = qari,
        recitations = recitations,
        preferredRecitationId = stringOrNull("preferredRecitationId")
    )
}.getOrNull()

private fun JSONObject.toQari(): Qari? = runCatching {
    val id = stringOrNull("id") ?: return null
    val name = stringOrNull("name") ?: return null
    val provenance = getJSONObject("provenance").toProvenance() ?: return null
    val aliasesJson = optJSONArray("aliases") ?: JSONArray()
    val aliases = ArrayList<String>(aliasesJson.length())
    for (i in 0 until aliasesJson.length()) {
        aliasesJson.optString(i).takeIf { it.isNotBlank() }?.let(aliases::add)
    }
    Qari(
        id = id,
        providerId = optInt("providerId", 0),
        name = name,
        arabicName = stringOrNull("arabicName"),
        legacyReciterId = intOrNull("legacyReciterId"),
        providerSlug = stringOrNull("providerSlug"),
        portraitUrl = stringOrNull("portraitUrl"),
        countryCode = stringOrNull("countryCode"),
        providerProfileUrl = stringOrNull("providerProfileUrl"),
        aliases = aliases,
        provenance = provenance
    )
}.getOrNull()

private fun JSONObject.toRecitation(): Recitation? = runCatching {
    val id = stringOrNull("id") ?: return null
    val qariId = stringOrNull("qariId") ?: return null
    val riwayahJson = getJSONObject("riwayah")
    val riwayah = Riwayah(
        id = riwayahJson.stringOrNull("id") ?: "riwayah",
        name = riwayahJson.stringOrNull("name") ?: "Riwayat",
        arabicName = riwayahJson.stringOrNull("arabicName")
    )
    val availability = optJSONArray("availability")?.toSurahSet() ?: emptySet()
    val provenance = getJSONObject("provenance").toProvenance() ?: return null
    Recitation(
        id = id,
        qariId = qariId,
        title = stringOrNull("title") ?: riwayah.name,
        riwayah = riwayah,
        style = runCatching { RecitationStyle.valueOf(optString("style")) }
            .getOrDefault(RecitationStyle.OTHER),
        availability = SurahAvailability(availability),
        baseUrl = optString("baseUrl"),
        audioUrlTemplate = stringOrNull("audioUrlTemplate"),
        editionSlug = stringOrNull("editionSlug"),
        provenance = provenance
    )
}.getOrNull()

private fun JSONObject.toProvenance(): ContentProvenance? = runCatching {
    ContentProvenance(
        providerId = stringOrNull("providerId") ?: return null,
        providerName = stringOrNull("providerName") ?: return null,
        sourceUrl = stringOrNull("sourceUrl") ?: return null,
        retrievedAtMs = optLong("retrievedAtMs", 0L),
        verification = runCatching { VerificationStatus.valueOf(optString("verification")) }
            .getOrDefault(VerificationStatus.UNVERIFIED),
        usageNote = optString("usageNote")
    )
}.getOrNull()

private fun getText(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12_000
        readTimeout = 25_000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "Quriva/2.8 (Android; Qari catalog)")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("Provider merespons HTTP " + code)
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

private val RIWAYAH_BY_PROVIDER_ID: Map<Int, Riwayah> = mapOf(
    1 to RIWAYAH_HAFS,
    2 to Riwayah("warsh-an-nafi", "Warsh 'an Nafi'", "ورش عن نافع"),
    3 to Riwayah("khalaf-an-hamzah", "Khalaf 'an Hamzah", "خلف عن حمزة"),
    4 to Riwayah("al-bizzi-an-ibn-kathir", "Al-Bizzi 'an Ibn Kathir", "البزي عن ابن كثير"),
    5 to Riwayah("qalun-an-nafi", "Qalun 'an Nafi'", "قالون عن نافع"),
    6 to Riwayah("qunbul-an-ibn-kathir", "Qunbul 'an Ibn Kathir", "قنبل عن ابن كثير"),
    7 to Riwayah("as-susi-an-abi-amr", "As-Susi 'an Abi Amr", "السوسي عن أبي عمرو"),
    9 to Riwayah("ruways-an-yaqub", "Ruways & Rawh 'an Ya'qub", "رويس وروح عن يعقوب"),
    10 to Riwayah("warsh-an-nafi-abi-bakr", "Warsh 'an Nafi' (Abi Bakr)", "ورش عن نافع"),
    11 to Riwayah("al-bizzi-qunbul", "Al-Bizzi & Qunbul", "البزي وقنبل"),
    12 to Riwayah("ad-duri-an-al-kisai", "Ad-Duri 'an Al-Kisa'i", "الدوري عن الكسائي"),
    13 to Riwayah("ad-duri-an-abi-amr", "Ad-Duri 'an Abi Amr", "الدوري عن أبي عمرو"),
    15 to Riwayah("shubah-an-asim", "Syu'bah 'an Ashim", "شعبة عن عاصم"),
    16 to Riwayah("ibn-dhakwan-an-ibn-amir", "Ibn Dhakwan 'an Ibn Amir", "ابن ذكوان عن ابن عامر"),
    18 to Riwayah("warsh-an-nafi-al-azraq", "Warsh 'an Nafi' (Al-Azraq)", "ورش عن نافع"),
    19 to Riwayah("hisham-an-abi-amir", "Hisham 'an Abi Amir", "هشام عن أبي عامر"),
    20 to Riwayah("ibn-jammaz-an-abi-jafar", "Ibn Jammaz 'an Abi Ja'far", "ابن جماز عن أبي جعفر")
)
