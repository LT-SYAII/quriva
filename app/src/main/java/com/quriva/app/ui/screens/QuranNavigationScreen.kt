package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.QuranNavigationRepository
import com.quriva.app.data.QuranRepository
import com.quriva.app.model.QuranNavPoint
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.theme.DisplaySerifStyle

private enum class NavKind(val label: String, val descriptionId: String, val descriptionEn: String) {
    HIZB("Hizb", "60 bagian bacaan", "60 reading sections"),
    RUB("Rub", "240 seperempat hizb", "240 quarter-hizb"),
    MANZIL("Manzil", "7 bagian pekanan", "7 weekly sections"),
    RUKU("Ruku", "Pembagian tema ayat", "Thematic verse sections"),
    SAJDAH("Sajdah", "Ayat-ayat sajdah", "Prostration verses");

    fun description(english: Boolean): String = if (english) descriptionEn else descriptionId
}

@Composable
fun QuranNavigationScreen(
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onOpenPages: () -> Unit
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(NavKind.HIZB) }
    var query by remember { mutableStateOf("") }
    val all = remember { QuranNavigationRepository.all(context) }
    val names = remember { QuranRepository.getSurahs(context).associate { it.number to it.latinName } }
    val rows = remember(kind, all) {
        when (kind) {
            NavKind.HIZB -> all.groupBy { it.hizb }.toSortedMap().map { it.key to it.value.first() }
            NavKind.RUB -> all.groupBy { it.rub }.toSortedMap().map { it.key to it.value.first() }
            NavKind.MANZIL -> all.groupBy { it.manzil }.toSortedMap().map { it.key to it.value.first() }
            NavKind.RUKU -> all.groupBy { it.ruku }.toSortedMap().map { it.key to it.value.first() }
            NavKind.SAJDAH -> all.filter { it.sajdah > 0 }.mapIndexed { index, point -> index + 1 to point }
        }.filter { it.first > 0 }
    }
    val visible = remember(rows, names, query) {
        val normalized = query.trim()
        rows.filter { (number, point) ->
            normalized.isBlank() || number.toString() == normalized ||
                names[point.surah].orEmpty().contains(normalized, true) ||
                "${point.surah}:${point.ayah}".contains(normalized)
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
                text.s("Navigasi Al-Qur'an", "Qur'an navigation"),
                text.s("6.236 ayat · seluruh data offline", "6,236 verses · fully offline"),
                onBack
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = LocalDockPadding.current)
            ) {
                item(key = "navigation-hero") {
                    EditorialCard(
                        radius = 25.dp,
                        tint = 0.18f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(19.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(42.dp).background(colors.onBackground.fade(.12f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.ic_navigation), null, Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text.s("Temukan titik bacaan", "Find a reading point"),
                                        style = DisplaySerifStyle.copy(fontSize = 25.sp, lineHeight = 30.sp),
                                        color = colors.onBackground
                                    )
                                    Text(
                                        text.s("Hizb, rub, manzil, ruku, dan sajdah", "Hizb, rub, manzil, ruku, and sajdah"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(15.dp))
                            Button(
                                onClick = onOpenPages,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = colors.onBackground,
                                    contentColor = colors.background
                                )
                            ) {
                                Icon(painterResource(R.drawable.ic_layers), null, Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(text.s("Buka 604 halaman mushaf", "Open 604 mushaf pages"))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                item(key = "navigation-controls") {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        NavKind.entries.forEach { item ->
                            EditorialPill(
                                text = item.label,
                                selected = kind == item,
                                onClick = { kind = item; query = "" }
                            )
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    EditorialSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = text.s("Cari nomor, surah, atau 2:255", "Search number, surah, or 2:255")
                    )
                    Spacer(Modifier.height(20.dp))
                    EditorialHeading(
                        title = kind.label,
                        subtitle = kind.description(text.english),
                        trailing = { EditorialPill(text = visible.size.toString()) }
                    )
                    Spacer(Modifier.height(11.dp))
                }

                if (visible.isEmpty()) {
                    item(key = "navigation-empty") {
                        EmptyStatePanel(
                            icon = R.drawable.ic_search,
                            title = text.s("Titik bacaan tidak ditemukan", "Reading point not found"),
                            message = text.s("Coba nomor atau nama surah lain.", "Try another number or surah name.")
                        )
                    }
                } else {
                    items(visible, key = { "${kind.name}-${it.first}" }) { (number, point) ->
                        NavCard(
                            kind = kind,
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
