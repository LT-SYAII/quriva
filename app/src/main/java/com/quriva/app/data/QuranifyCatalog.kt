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
        val qari = Qari(
            id = "quranify:$providerId",
            providerId = providerId,
            name = name,
            arabicName = aliases.firstOrNull { alias -> alias.any { it in '\u0600'..'\u06ff' } },
            providerSlug = profile.substringAfterLast('/'),
            portraitUrl = row.getString("photo_url"),
            countryCode = row.getString("country_code"),
            providerProfileUrl = profile,
            aliases = aliases.filter { it != name },
            provenance = provenance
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
    return Recitation(
        id = "${qari.id}:$id",
        qariId = qari.id,
        title = title,
        riwayah = if (title == "Rewayat Hafs A'n Assem") {
            RIWAYAH_HAFS.copy(name = title)
        } else {
            Riwayah("quranify:$id", title)
        },
        style = RecitationStyle.OTHER,
        availability = SurahAvailability(ids.keys),
        baseUrl = moshaf.getString("server"),
        recordingIds = ids,
        editionSlug = id,
        provenance = qari.provenance
    )
}
