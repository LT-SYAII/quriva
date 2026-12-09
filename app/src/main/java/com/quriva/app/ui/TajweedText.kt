package com.quriva.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/**
 * Parses quran.com uthmani_tajweed markup into a colored [AnnotatedString].
 * Colors are chosen to be readable in both light/dark themes (saturated but not neon).
 */
fun parseTajweed(tagged: String, base: Color): AnnotatedString {
    val text = tagged
        .replace("<span class=end>", "")
        .replace("</span>", "")
    val regex = Regex("<tajweed class=([a-zA-Z0-9_\\-]+)>(.*?)</tajweed>", RegexOption.DOT_MATCHES_ALL)

    return buildAnnotatedString {
        var last = 0
        for (m in regex.findAll(text)) {
            if (m.range.first > last) {
                withStyle(SpanStyle(color = base)) { append(stripTags(text.substring(last, m.range.first))) }
            }
            val cls = m.groupValues[1]
            val inner = stripTags(m.groupValues[2])
            val color = tajweedColor(cls, base)
            val start = length
            withStyle(SpanStyle(color = color)) { append(inner) }
            addStringAnnotation("TAJWEED", cls, start, length)
            last = m.range.last + 1
        }
        if (last < text.length) {
            withStyle(SpanStyle(color = base)) { append(stripTags(text.substring(last))) }
        }
    }
}

data class TajweedRuleInfo(
    val name: String,
    val explanation: String,
    val nameEn: String = name,
    val explanationEn: String = explanation
) {
    fun displayName(english: Boolean): String = if (english) nameEn else name
    fun displayExplanation(english: Boolean): String = if (english) explanationEn else explanation
}

object TajweedRules {
    private val rules = mapOf(
        "ham_wasl" to TajweedRuleInfo(
            "Hamzah Wasal",
            "Dibaca ketika memulai dan gugur ketika disambung dari kata sebelumnya.",
            nameEn = "Hamzat al-Wasl",
            explanationEn = "Pronounced when starting, dropped when joined to the preceding word."
        ),
        "laam_shamsiyah" to TajweedRuleInfo(
            "Lam Syamsiyah",
            "Lam tidak dibaca dan huruf sesudahnya dibaca tasydid.",
            nameEn = "Lam Shamsiyyah",
            explanationEn = "The lam is silent and the following letter is read with shaddah."
        ),
        "madda_normal" to TajweedRuleInfo(
            "Mad Thabi'i",
            "Dipanjangkan dua harakat.",
            nameEn = "Madd Tabi'i",
            explanationEn = "Elongated for two counts."
        ),
        "madda_permissible" to TajweedRuleInfo(
            "Mad Jaiz",
            "Boleh dipanjangkan sesuai riwayat bacaan.",
            nameEn = "Madd Ja'iz",
            explanationEn = "May be elongated according to the transmitted recitation."
        ),
        "madda_necessary" to TajweedRuleInfo(
            "Mad Lazim",
            "Dibaca panjang enam harakat.",
            nameEn = "Madd Lazim",
            explanationEn = "Elongated for six counts."
        ),
        "madda_obligatory" to TajweedRuleInfo(
            "Mad Wajib",
            "Dibaca lebih panjang karena bertemu hamzah dalam satu kata.",
            nameEn = "Madd Wajib",
            explanationEn = "Elongated further because it meets a hamzah within the same word."
        ),
        "ikhafa" to TajweedRuleInfo(
            "Ikhfa",
            "Nun sukun atau tanwin dibaca samar dengan dengung.",
            explanationEn = "A silent nun or tanwin is read with a nasalized, concealed sound."
        ),
        "ikhafa_shafawi" to TajweedRuleInfo(
            "Ikhfa Syafawi",
            "Mim sukun bertemu ba, dibaca samar dengan dengung.",
            nameEn = "Ikhfa Shafawi",
            explanationEn = "A silent mim followed by ba is read with a concealed nasal sound."
        ),
        "idgham_with_ghunnah" to TajweedRuleInfo(
            "Idgham Bighunnah",
            "Nun sukun atau tanwin melebur dengan dengung.",
            nameEn = "Idgham with Ghunnah",
            explanationEn = "A silent nun or tanwin merges with a nasal sound."
        ),
        "idgham_without_ghunnah" to TajweedRuleInfo(
            "Idgham Bilaghunnah",
            "Nun sukun atau tanwin melebur tanpa dengung.",
            nameEn = "Idgham without Ghunnah",
            explanationEn = "A silent nun or tanwin merges without a nasal sound."
        ),
        "iqlab" to TajweedRuleInfo(
            "Iqlab",
            "Nun sukun atau tanwin berubah menjadi bunyi mim samar.",
            explanationEn = "A silent nun or tanwin changes into a concealed mim sound."
        ),
        "qalqalah" to TajweedRuleInfo(
            "Qalqalah",
            "Huruf qalqalah sukun dibaca memantul.",
            explanationEn = "A silent qalqalah letter is read with an echoing bounce."
        ),
        "ghunnah" to TajweedRuleInfo(
            "Ghunnah",
            "Nun atau mim tasydid dibaca dengung dua harakat.",
            explanationEn = "A doubled nun or mim is read with a nasal sound for two counts."
        )
    )
    fun info(id: String, english: Boolean = false): TajweedRuleInfo {
        val found = rules[id] ?: TajweedRuleInfo(
            id.replace('_', ' ').replaceFirstChar { it.uppercase() },
            "Ikuti warna dan dengarkan bacaan qari untuk contoh pelafalan.",
            id.replace('_', ' ').replaceFirstChar { it.uppercase() },
            "Follow the color and listen to the reciter for pronunciation examples."
        )
        return found
    }
    fun all(): List<Pair<String, TajweedRuleInfo>> = rules.toList()
}

private fun stripTags(s: String): String = s.replace(Regex("<[^>]+>"), "")

private fun tajweedColor(cls: String, base: Color): Color = when {
    cls.contains("ghunnah") || cls.contains("madda") -> base.copy(alpha = 0.92f)
    cls.contains("ikhafa") || cls.contains("iqlab") || cls.contains("idgh") -> base.copy(alpha = 0.72f)
    cls.contains("qalqalah") -> base.copy(alpha = 0.58f)
    cls.contains("ham_wasl") || cls.contains("silent") || cls.contains("laam_shamsiyah") -> base.copy(alpha = 0.55f)
    cls.contains("slnt") -> base.copy(alpha = 0.55f)
    else -> base.copy(alpha = 0.82f)
}
