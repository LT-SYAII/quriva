package com.quriva.app.data

import android.content.res.AssetManager
import org.json.JSONObject

internal const val QURANIFY_ID = "quranify"

/** Catalog extracted by tools/scrape_quranify.py. Only metadata is bundled. */
internal fun readQuranifyCatalog(assets: AssetManager): List<QariCollection> {
    val root = assets.open("quranify_reciters.json").bufferedReader().use { JSONObject(it.readText()) }
    val rows = root.getJSONArray("reciters")
    return List(rows.length()) { index ->
        val row = rows.getJSONObject(index)
        val providerId = row.getString("id").toInt()
        require(providerId in 1..(Int.MAX_VALUE - QariCollection.QURANIFY_RECITER_OFFSET))
        val profile = row.getString("profile")
        val provenance = ContentProvenance(
            providerId = QURANIFY_ID,
            providerName = "Quranify",
            sourceUrl = profile,
            retrievedAtMs = row.getLong("retrievedAtMs"),
            verification = VerificationStatus.SOURCE_VERIFIED,
            usageNote = "Profil, foto, dan rekaman digunakan dengan izin Quranify. https://quranify.pro/en/terms"
        )
        val names = row.getJSONArray("name_other_languages")
        val aliases = List(names.length()) { names.getString(it) }
        val name = row.getString("name")
        val links = row.getJSONArray("social_links")
        val biographies = buildMap {
            row.stringOrNull("bio")?.let { put("en", it) }
            val translations = row.getJSONObject("translations")
            for (locale in translations.keys()) {
                translations.getJSONObject(locale).stringOrNull("bio")?.let { put(locale, it) }
            }
        }
        val qari = Qari(
            id = "quranify:$providerId",
            providerId = providerId,
            name = name,
            arabicName = aliases.firstOrNull { alias -> alias.any { it in '\u0600'..'\u06ff' } },
            providerSlug = profile.substringAfterLast('/'),
            portraitUrl = row.stringOrNull("photo_url"),
            countryCode = row.stringOrNull("country_code"),
            providerProfileUrl = profile,
            aliases = aliases.filter { it != name },
            provenance = provenance,
            biographies = biographies,
            socialLinks = List(links.length()) { index ->
                val link = links.getJSONObject(index)
                QariSocialLink(link.getString("platform"), link.getString("label"), link.getString("url"))
            },
            isNew = row.getBoolean("is_new")
        )
        val moshafs = row.getJSONArray("moshaf")
        val editions = List(moshafs.length()) { edition -> readMoshaf(moshafs.getJSONObject(edition), qari) }
        QariCollection(qari, editions, preferredRecitationId(editions))
    }
}

private fun readMoshaf(moshaf: JSONObject, qari: Qari): Recitation {
    val id = moshaf.getString("id")
    val title = moshaf.getString("name")
    val recordings = moshaf.getJSONObject("recordings")
    val ids = recordings.keys().asSequence().associate { it.toInt() to recordings.getString(it) }
    val riwayah = when (moshaf.getInt("moshaf_type")) {
        11 -> RIWAYAH_HAFS
        21 -> riwayahForSlug("warsh-an-nafi")
        131 -> riwayahForSlug("ad-duri-an-abu-amr")
        else -> Riwayah("quranify:$id", title)
    }
    return Recitation(
        id = "${qari.id}:$id",
        qariId = qari.id,
        title = title,
        riwayah = riwayah.copy(name = title),
        style = RecitationStyle.OTHER,
        availability = SurahAvailability(ids.keys),
        baseUrl = moshaf.getString("server"),
        recordingIds = ids,
        editionSlug = id,
        provenance = qari.provenance
    )
}
