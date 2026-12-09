package com.quriva.app.data

import android.content.Context
import com.quriva.app.model.AsmaName
import com.quriva.app.model.HadithItem
import com.quriva.app.model.IslamicContentItem
import org.json.JSONArray
import org.json.JSONObject

object IslamicContentRepository {
    @Volatile private var contentCache: List<IslamicContentItem>? = null
    @Volatile private var asmaCache: List<AsmaName>? = null
    @Volatile private var hadithCache: List<HadithItem>? = null

    fun content(context: Context): List<IslamicContentItem> = contentCache ?: synchronized(this) {
        contentCache ?: JSONArray(read(context, "content/dua_dhikr_id.json")).let { arr ->
            val catalog = JSONObject(read(context, "content/catalog_en.json"))
            val titles = catalog.getJSONObject("titles")
            val categories = catalog.getJSONObject("categories")
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.getString("id")
                    val category = o.getString("category")
                    add(
                        IslamicContentItem(
                            id = id,
                            category = category,
                            categoryName = o.optString("categoryName"),
                            title = o.optString("title"),
                            arabic = o.optString("arabic"),
                            latin = o.optString("latin"),
                            translation = o.optString("translation"),
                            notes = o.optString("notes"),
                            benefit = o.optString("fawaid"),
                            source = o.optString("source"),
                            repeat = o.optInt("repeat", 1).coerceAtLeast(1),
                            titleEn = titles.getString(id),
                            categoryNameEn = categories.getString(category)
                        )
                    )
                }
            }.also { contentCache = it }
        }
    }

    fun asmaulHusna(context: Context): List<AsmaName> = asmaCache ?: synchronized(this) {
        asmaCache ?: JSONArray(read(context, "content/asmaul_husna_id.json")).let { arr ->
            val meanings = JSONObject(read(context, "content/catalog_en.json")).getJSONObject("meanings")
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val number = o.getInt("urutan")
                    add(AsmaName(number, o.getString("latin"), o.getString("arab"), o.getString("arti"), meanings.getString(number.toString())))
                }
            }.also { asmaCache = it }
        }
    }

    fun arbain(context: Context): List<HadithItem> = hadithCache ?: synchronized(this) {
        hadithCache ?: JSONArray(read(context, "content/arbain_nawawi.json")).let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        HadithItem(
                            number = o.optInt("number"),
                            title = o.optString("title"),
                            arabic = o.optString("arabic"),
                            translationEnglish = o.optString("translationEnglish"),
                            source = o.optString("source", "Arbain Nawawi")
                        )
                    )
                }
            }.also { hadithCache = it }
        }
    }

    private fun read(context: Context, path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }
}
