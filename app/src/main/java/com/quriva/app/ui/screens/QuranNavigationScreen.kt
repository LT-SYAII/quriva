package com.quriva.app.ui.screens

import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quriva.app.R
import com.quriva.app.data.QuranNavigationRepository
import com.quriva.app.data.QuranRepository
import com.quriva.app.model.QuranNavPoint
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class NavKind(val label: String, val descriptionId: String, val descriptionEn: String, val number: (QuranNavPoint) -> Int) {
    HIZB("Hizb", "60 bagian bacaan", "60 reading sections", QuranNavPoint::hizb),
    RUB("Rub", "240 seperempat hizb", "240 quarter-hizb", QuranNavPoint::rub),
    MANZIL("Manzil", "7 bagian pekanan", "7 weekly sections", QuranNavPoint::manzil),
    RUKU("Ruku", "Pembagian tema ayat", "Thematic verse sections", QuranNavPoint::ruku),
    SAJDAH("Sajdah", "Ayat-ayat sajdah", "Prostration verses", QuranNavPoint::sajdah);

    fun description(english: Boolean): String = if (english) descriptionEn else descriptionId
}

@Composable
fun QuranNavigationScreen(
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onOpenPages: () -> Unit
) {
    val context = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(NavKind.HIZB) }
    var query by rememberSaveable { mutableStateOf("") }
    val names = remember { QuranRepository.getSurahs(context).associate { it.number to it.latinName } }
    val divisions by produceState<Map<NavKind, List<Pair<Int, QuranNavPoint>>>>(emptyMap(), context) {
        value = withContext(Dispatchers.IO) {
            NavKind.entries.associateWith { QuranNavigationRepository.starts(context, it.number) }
        }
    }
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current

    Surface(Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Top +
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                    )
                )
        ) {
            FeatureTopBar(
                FeatureArea.QURAN,
                text.s("Navigasi Al-Qur'an", "Qur'an navigation"),
                text.s("6.236 ayat · seluruh data offline", "6,236 verses · fully offline"),
                onBack
            ) {
                IconButton(onClick = onOpenPages) {
                    Icon(painterResource(R.drawable.ic_layers), text.s("Buka halaman mushaf", "Open mushaf pages"))
                }
            }
            SectionedList(
                tabs = NavKind.entries.map { it to it.label }, selected = kind,
                onSelect = { if (kind != it) { kind = it; query = "" } }
            ) { section ->
                val normalized = query.trim()
                val visible = divisions[section].orEmpty().filter { (number, point) ->
                    normalized.isBlank() || number.toString() == normalized ||
                        names[point.surah].orEmpty().contains(normalized, true) || "${point.surah}:${point.ayah}".contains(normalized)
                }
                item(key = "navigation-controls") {
                    EditorialSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = text.s("Cari nomor, surah, atau ayat awal", "Search by number, surah, or starting verse")
                    )
                    Spacer(Modifier.height(20.dp))
                    EditorialHeading(
                        title = section.label,
                        subtitle = section.description(text.english),
                        trailing = { EditorialPill(text = visible.size.toString()) }
                    )
                    Spacer(Modifier.height(11.dp))
                }

                if (divisions.isEmpty()) {
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                } else if (visible.isEmpty()) {
                    item(key = "navigation-empty") {
                        EmptyStatePanel(
                            icon = R.drawable.ic_search,
                            title = text.s("Titik bacaan tidak ditemukan", "Reading point not found"),
                            message = text.s("Coba nomor atau nama surah lain.", "Try another number or surah name.")
                        )
                    }
                } else {
                    items(visible, key = { it.first }) { (number, point) ->
                        NavCard(
                            kind = section,
                            number = number,
                            point = point,
                            surahName = names[point.surah] ?: text.s("Surah ${point.surah}", "Surah ${point.surah}"),
                            onClick = { onOpenAyah(point.surah, point.ayah) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun NavCard(
    kind: NavKind,
    number: Int,
    point: QuranNavPoint,
    surahName: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        onClick = onClick,
        radius = 20.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.onBackground.fade(.08f),
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.size(45.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${kind.label} $number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                Text("$surahName · ${point.surah}:${point.ayah}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text.s("Halaman ${point.page} · Juz ${point.juz}", "Page ${point.page} · Juz ${point.juz}"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.width(7.dp))
            Icon(painterResource(R.drawable.ic_arrow_forward), text.s("Buka ayat", "Open verse"), tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}
