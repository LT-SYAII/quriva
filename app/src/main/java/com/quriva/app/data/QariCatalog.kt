package com.quriva.app.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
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
    val provenance: ContentProvenance
)

@Immutable
data class Riwayah(
    val id: String,
    val name: String,
    val arabicName: String? = null
)

enum class RecitationStyle(val label: String) {
    MURATTAL("Murattal"),
    MUJAWWAD("Mujawwad"),
    MUALLIM("Muallim"),
    FEATURED("Pilihan"),
    OTHER("Tilawah")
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
    val baseUrl: String,
    val provenance: ContentProvenance
) {
    val surahCount: Int get() = availability.count

    /** Resolves the provider asset lazily instead of storing 114 URLs per edition. */
    fun audioAsset(surahNumber: Int): AudioAsset? {
        if (!availability.contains(surahNumber)) return null
        val file = surahNumber.toString().padStart(3, '0') + ".mp3"
        return AudioAsset(
            id = "$id:$surahNumber",
            recitationId = id,
            surahNumber = surahNumber,
            url = baseUrl.trimEnd('/') + "/" + file,
            provider = provenance.providerId
        )
    }
}

@Immutable
data class QariCollection(
    val qari: Qari,
    val recitations: List<Recitation>,
    val preferredRecitationId: String
) {
    val preferredRecitation: Recitation
        get() = recitations.firstOrNull { it.id == preferredRecitationId } ?: recitations.first()

    /** Distinct positive id used by the legacy int-based playback service. */
    val playbackReciterId: Int get() = CATALOG_RECITER_OFFSET + qari.providerId

    companion object {
        const val CATALOG_RECITER_OFFSET = 100_000
        fun isCatalogReciterId(id: Int): Boolean = id > CATALOG_RECITER_OFFSET
    }
}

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
 * Bundled, curated snapshot of MP3Quran metadata (retrieved 2 Dec 2026).
 * It is deliberately limited to well-known complete Hafs murattal editions so
 * Home still has honest, playable content before the network responds.
 * No biographies or portraits are bundled.
 */
object BundledQariProvider : QariCatalogProvider {
    override val id = "bundled-mp3quran"
    override val displayName = "MP3Quran (snapshot)"
    override val sourceUrl = "https://mp3quran.net/api/v3/reciters?language=eng"

    private val retrievedAt = 1_796_169_600_000L

    override suspend fun fetch(): QariProviderResult = snapshot()

    fun snapshot(): QariProviderResult {
        val provenance = ContentProvenance(
            providerId = "mp3quran",
            providerName = "MP3Quran",
            sourceUrl = sourceUrl,
            retrievedAtMs = retrievedAt,
            verification = VerificationStatus.SOURCE_VERIFIED,
            usageNote = "Metadata dari MP3Quran API v3. Audio dialirkan dari CDN penyedia; tinjau ketentuan penggunaan sebelum distribusi produksi."
        )
        return QariProviderResult(seed(provenance), provenance)
    }

    private fun seed(provenance: ContentProvenance): List<QariCollection> = listOf(
        seedQari(51, "Abdulbasit Abdulsamad", "عبدالباسط عبدالصمد", "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r3/", 2, provenance),
        seedQari(54, "Abdulrahman Alsudaes", "عبدالرحمن السديس", "https://cdn.mp3quran.net/audio/abdulrahman-sudais/r1/", 3, provenance),
        seedQari(31, "Saud Al-Shuraim", "سعود الشريم", "https://cdn.mp3quran.net/audio/saud-shuraim/r1/", 10, provenance),
        seedQari(4, "Shaik Abu Bakr Al Shatri", "شيخ أبو بكر الشاطري", "https://cdn.mp3quran.net/audio/abubakr-shatri/r1/", 4, provenance),
        seedQari(30, "Saad Al-Ghamdi", "سعد الغامدي", "https://cdn.mp3quran.net/audio/saad-ghamdi/r1/", null, provenance),
        seedQari(92, "Yasser Al-Dosari", "ياسر الدوسري", "https://cdn.mp3quran.net/audio/yasser-dosari/r1/", null, provenance),
        seedQari(102, "Maher Al Meaqli", "ماهر المعيقلي", "https://cdn.mp3quran.net/audio/maher-muaiqly/r1/", null, provenance),
        seedQari(123, "Mishary Alafasi", "مشاري العفاسي", "https://cdn.mp3quran.net/audio/mishary-alafasy/r1/", 7, provenance),
        seedQari(118, "Mahmoud Khalil Al-Hussary", "محمود خليل الحصري", "https://cdn.mp3quran.net/audio/mahmoud-husary/r1/", 6, provenance),
        seedQari(112, "Mohammed Siddiq Al-Minshawi", "محمد صديق المنشاوي", "https://cdn.mp3quran.net/audio/muhammad-minshawi/r1/", 9, provenance),
        seedQari(106, "Mohammad Al-Tablaway", "محمد الطبلاوي", "https://cdn.mp3quran.net/audio/muhammad-tablawi/r1/", 11, provenance),
        seedQari(89, "Hani Arrifai", "هاني الرفاعي", "https://cdn.mp3quran.net/audio/hani-rifai/r1/", 5, provenance)
    )

    private fun seedQari(
        providerId: Int,
        name: String,
        arabicName: String,
        server: String,
        legacyReciterId: Int?,
        provenance: ContentProvenance
    ): QariCollection {
        val qariId = "mp3quran:$providerId"
        val recitationId = "$qariId:1:hafs-murattal"
        val riwayah = RIWAYAH_HAFS
        val availability = SurahAvailability((1..114).toSet())
        val recitation = Recitation(
            id = recitationId,
            qariId = qariId,
            title = "Hafsh 'an Ashim - Murattal",
            riwayah = riwayah,
            style = RecitationStyle.MURATTAL,
            availability = availability,
            baseUrl = server,
            provenance = provenance
        )
        return QariCollection(
            qari = Qari(
                id = qariId,
                providerId = providerId,
                name = name,
                arabicName = arabicName,
                legacyReciterId = legacyReciterId,
                provenance = provenance
            ),
            recitations = listOf(recitation),
            preferredRecitationId = recitationId
        )
    }
}

/**
 * MP3Quran public API v3. No API key is used. The app caches the response for
 * 24 hours and streams one surah at a time; it does not mirror the catalog.
 */
class Mp3QuranQariProvider(
    private val language: String = "eng"
) : QariCatalogProvider {
    override val id = "mp3quran"
    override val displayName = "MP3Quran"
    override val sourceUrl = "https://mp3quran.net/api/v3/reciters?language=$language"

    override suspend fun fetch(): QariProviderResult = withContext(Dispatchers.IO) {
        val connection = (URL(sourceUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Quriva/2.8 (Android; Qari catalog)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Katalog qari merespons HTTP $code")
            val raw = connection.inputStream.bufferedReader().use { it.readText() }
            if (raw.isBlank()) throw IOException("Katalog qari kosong")
            val provenance = ContentProvenance(
                providerId = id,
                providerName = "MP3Quran",
                sourceUrl = sourceUrl,
                retrievedAtMs = System.currentTimeMillis(),
                verification = VerificationStatus.SOURCE_VERIFIED,
                usageNote = "Metadata dari MP3Quran API v3. Audio dialirkan dari CDN penyedia; tinjau ketentuan penggunaan sebelum distribusi produksi."
            )
            QariProviderResult(
                qaris = parse(raw, provenance),
                provenance = provenance,
                rawJson = raw
            )
        } finally {
            connection.disconnect()
        }
    }

    fun parse(raw: String, provenance: ContentProvenance): List<QariCollection> {
        val root = runCatching { JSONObject(raw) }.getOrElse { throw IOException("Format katalog qari tidak dikenali") }
        val reciters = root.optJSONArray("reciters") ?: JSONArray()
        val result = ArrayList<QariCollection>(reciters.length())
        for (i in 0 until reciters.length()) {
            val item = reciters.optJSONObject(i) ?: continue
            val providerId = item.optInt("id", 0)
            val name = item.optString("name").trim()
            if (providerId <= 0 || name.isBlank()) continue
            val qariId = "mp3quran:$providerId"
            val moshafList = item.optJSONArray("moshaf") ?: JSONArray()
            val recitations = ArrayList<Recitation>(moshafList.length())
            for (j in 0 until moshafList.length()) {
                val moshaf = moshafList.optJSONObject(j) ?: continue
                val recitation = parseRecitation(providerId, qariId, moshaf, provenance) ?: continue
                recitations += recitation
            }
            if (recitations.isEmpty()) continue
            val preferred = recitations
                .sortedWith(
                    compareByDescending<Recitation> { it.riwayah.id == RIWAYAH_HAFS.id }
                        .thenByDescending { it.style == RecitationStyle.MURATTAL }
                        .thenByDescending { it.surahCount }
                )
                .first()
            result += QariCollection(
                qari = Qari(
                    id = qariId,
                    providerId = providerId,
                    name = name,
                    arabicName = null,
                    legacyReciterId = null,
                    provenance = provenance
                ),
                recitations = recitations,
                preferredRecitationId = preferred.id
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
            id = "mp3quran:riwayah:$rewayaId",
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
        return Recitation(
            id = "$qariId:$moshafId",
            qariId = qariId,
            title = rawName,
            riwayah = riwayah,
            style = style,
            availability = SurahAvailability(numbers),
            baseUrl = server,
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
 * Loads a provider catalog with a bundled fallback and a 24 hour disk cache.
 * Remote failure is non-fatal: Home keeps working with the curated snapshot.
 */
class QariCatalogRepository private constructor(context: Context) {
    private val cacheFile = File(context.filesDir, "qari_catalog_mp3quran.json")
    private val primary: QariCatalogProvider = Mp3QuranQariProvider()
    private val fallback: QariCatalogProvider = BundledQariProvider

    suspend fun load(forceRefresh: Boolean = false): QariCatalogResult = withContext(Dispatchers.IO) {
        val fallbackResult = fallback.fetch()
        val cachedRaw = readCache()
        val cacheFresh = cachedRaw != null &&
            System.currentTimeMillis() - cacheFile.lastModified() < CACHE_MAX_AGE_MS
        var remote: List<QariCollection> = emptyList()
        var remoteAvailable = false
        var stale = true
        var error: String? = null
        var provenance = fallbackResult.provenance

        val cachedJson = cachedRaw?.takeIf { !forceRefresh && cacheFresh }
        if (cachedJson != null) {
            runCatching {
                val provider = primary as Mp3QuranQariProvider
                provider.parse(cachedJson, provenance.copy(
                    providerId = primary.id,
                    providerName = primary.displayName,
                    sourceUrl = primary.sourceUrl,
                    retrievedAtMs = cacheFile.lastModified(),
                    verification = VerificationStatus.SOURCE_VERIFIED
                ))
            }.onSuccess {
                remote = it
                remoteAvailable = it.isNotEmpty()
                stale = it.isEmpty()
                provenance = it.firstOrNull()?.qari?.provenance ?: provenance
            }
        }

        if (!remoteAvailable) {
            try {
                val fetched = primary.fetch()
                remote = fetched.qaris
                provenance = fetched.provenance
                remoteAvailable = remote.isNotEmpty()
                stale = !remoteAvailable
                fetched.rawJson?.let { writeCache(it) }
            } catch (t: Throwable) {
                error = friendlyError(t)
                if (cachedRaw != null) {
                    runCatching {
                        val provider = primary as Mp3QuranQariProvider
                        provider.parse(cachedRaw, provenance.copy(
                            providerId = primary.id,
                            providerName = primary.displayName,
                            sourceUrl = primary.sourceUrl,
                            retrievedAtMs = cacheFile.lastModified(),
                            verification = VerificationStatus.SOURCE_VERIFIED
                        ))
                    }.onSuccess {
                        remote = it
                        remoteAvailable = it.isNotEmpty()
                        provenance = it.firstOrNull()?.qari?.provenance ?: provenance
                    }
                }
            }
        }

        val featured = mergeFeatured(fallbackResult.qaris, remote)
        val all = mergeAll(remote, fallbackResult.qaris, featured)
        QariCatalogResult(
            featured = featured,
            all = all,
            provenance = provenance,
            remoteAvailable = remoteAvailable,
            stale = stale,
            errorMessage = error
        )
    }

    private fun mergeFeatured(
        seed: List<QariCollection>,
        remote: List<QariCollection>
    ): List<QariCollection> {
        val byId = remote.associateBy { it.qari.id }
        return seed.map { curated ->
            val live = byId[curated.qari.id] ?: return@map curated
            live.copy(
                qari = live.qari.copy(
                    arabicName = curated.qari.arabicName,
                    legacyReciterId = curated.qari.legacyReciterId
                )
            )
        }
    }

    private fun mergeAll(
        remote: List<QariCollection>,
        seed: List<QariCollection>,
        featured: List<QariCollection>
    ): List<QariCollection> {
        val seedById = seed.associateBy { it.qari.id }
        val mergedRemote = remote.map { live ->
            val curated = seedById[live.qari.id] ?: return@map live
            live.copy(
                qari = live.qari.copy(
                    arabicName = curated.qari.arabicName,
                    legacyReciterId = curated.qari.legacyReciterId
                )
            )
        }
        val remoteIds = mergedRemote.map { it.qari.id }.toSet()
        val extras = seed.filter { it.qari.id !in remoteIds }
        val featuredIds = featured.map { it.qari.id }.toSet()
        val rest = (mergedRemote + extras)
            .filter { it.qari.id !in featuredIds }
            .sortedBy { it.qari.name.lowercase(Locale.ROOT) }
        return (featured + rest).distinctBy { it.qari.id }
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

    private fun friendlyError(t: Throwable): String = when (t) {
        is java.net.UnknownHostException -> "Tidak ada koneksi untuk memperbarui katalog qari."
        is java.net.SocketTimeoutException -> "Pembaruan katalog qari melewati batas waktu."
        else -> t.message?.takeIf { it.isNotBlank() } ?: "Katalog qari belum dapat diperbarui."
    }

    companion object {
        private const val CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

        @Volatile
        private var instance: QariCatalogRepository? = null

        fun get(context: Context): QariCatalogRepository =
            instance ?: synchronized(this) {
                instance ?: QariCatalogRepository(context.applicationContext).also { instance = it }
            }
    }
}

private val RIWAYAH_HAFS = Riwayah(
    id = "mp3quran:riwayah:1",
    name = "Hafsh 'an Ashim",
    arabicName = "حفص عن عاصم"
)

private val RIWAYAH_BY_PROVIDER_ID: Map<Int, Riwayah> = mapOf(
    1 to RIWAYAH_HAFS,
    2 to Riwayah("mp3quran:riwayah:2", "Warsh 'an Nafi'", "ورش عن نافع"),
    3 to Riwayah("mp3quran:riwayah:3", "Khalaf 'an Hamzah", "خلف عن حمزة"),
    4 to Riwayah("mp3quran:riwayah:4", "Al-Bizzi 'an Ibn Kathir", "البزي عن ابن كثير"),
    5 to Riwayah("mp3quran:riwayah:5", "Qalun 'an Nafi'", "قالون عن نافع"),
    6 to Riwayah("mp3quran:riwayah:6", "Qunbul 'an Ibn Kathir", "قنبل عن ابن كثير"),
    7 to Riwayah("mp3quran:riwayah:7", "As-Susi 'an Abi Amr", "السوسي عن أبي عمرو"),
    9 to Riwayah("mp3quran:riwayah:9", "Ruways & Rawh 'an Ya'qub", "رويس وروح عن يعقوب"),
    10 to Riwayah("mp3quran:riwayah:10", "Warsh 'an Nafi' (Abi Bakr)", "ورش عن نافع"),
    11 to Riwayah("mp3quran:riwayah:11", "Al-Bizzi & Qunbul", "البزي وقنبل"),
    12 to Riwayah("mp3quran:riwayah:12", "Ad-Duri 'an Al-Kisa'i", "الدوري عن الكسائي"),
    13 to Riwayah("mp3quran:riwayah:13", "Ad-Duri 'an Abi Amr", "الدوري عن أبي عمرو"),
    15 to Riwayah("mp3quran:riwayah:15", "Syu'bah 'an Ashim", "شعبة عن عاصم"),
    16 to Riwayah("mp3quran:riwayah:16", "Ibn Dhakwan 'an Ibn Amir", "ابن ذكوان عن ابن عامر"),
    18 to Riwayah("mp3quran:riwayah:18", "Warsh 'an Nafi' (Al-Azraq)", "ورش عن نافع"),
    19 to Riwayah("mp3quran:riwayah:19", "Hisham 'an Abi Amir", "هشام عن أبي عامر"),
    20 to Riwayah("mp3quran:riwayah:20", "Ibn Jammaz 'an Abi Ja'far", "ابن جماز عن أبي جعفر")
)
