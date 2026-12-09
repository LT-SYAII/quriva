package com.quriva.app.ui.screens

import com.quriva.app.ui.theme.fade

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.IslamicContentRepository
import com.quriva.app.model.AsmaName
import com.quriva.app.model.HadithItem
import com.quriva.app.model.IslamicContentItem
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.GlassIconButton
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.theme.ArabicFontFamily

private enum class ContentTab(val label: String, val labelEn: String) {
    DUA("Doa & Dzikir", "Du'a & Dhikr"),
    ASMA("Asmaul Husna", "99 Names"),
    HADITH("Arbain", "Arbain");

    fun displayLabel(english: Boolean): String = if (english) labelEn else label
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun IslamicContentScreen(prefs: AppPreferences, onBack: () -> Unit) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(ContentTab.DUA) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var selectedDua by remember { mutableStateOf<IslamicContentItem?>(null) }
    var selectedAsma by remember { mutableStateOf<AsmaName?>(null) }
    var selectedHadith by remember { mutableStateOf<HadithItem?>(null) }
    val duas = remember { IslamicContentRepository.content(context) }
    val asma = remember { IslamicContentRepository.asmaulHusna(context) }
    val hadith = remember { IslamicContentRepository.arbain(context) }
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val q = query.trim()

    val filteredDua = remember(duas, q, favoritesOnly, prefs.contentFavorites, text.english) {
        duas.filter { item ->
            (!favoritesOnly || item.id in prefs.contentFavorites) &&
                (q.isBlank() || item.displayTitle(text.english).contains(q, true) || item.translation.contains(q, true) ||
                    item.source.contains(q, true) || item.displayCategory(text.english).contains(q, true))
        }
    }
    val filteredAsma = remember(asma, q, favoritesOnly, prefs.contentFavorites, text.english) {
        asma.filter { item ->
            (!favoritesOnly || "asma-${item.number}" in prefs.contentFavorites) &&
                (q.isBlank() || item.latin.contains(q, true) || item.displayMeaning(text.english).contains(q, true) || item.number.toString() == q)
        }
    }
    val filteredHadith = remember(hadith, q, favoritesOnly, prefs.contentFavorites, text.english) {
        hadith.filter { item ->
            (!favoritesOnly || "hadith-${item.number}" in prefs.contentFavorites) &&
                (q.isBlank() || item.displayTitle(text.english).contains(q, true) || item.translationEnglish.contains(q, true) || item.number.toString() == q)
        }
    }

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
                FeatureArea.WORSHIP,
                text.s("Koleksi Islami", "Islamic collection"),
                text.s("Bacaan tepercaya · tersedia offline", "Trusted readings · available offline"),
                onBack
            )
            SectionedList(
                tabs = ContentTab.entries.map { it to it.displayLabel(text.english) }, selected = tab, onSelect = { tab = it }
            ) { section ->
                val resultCount = when (section) {
                    ContentTab.DUA -> filteredDua.size
                    ContentTab.ASMA -> filteredAsma.size
                    ContentTab.HADITH -> filteredHadith.size
                }

                item(key = "content-search") {
                    EditorialSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = text.s("Cari judul, arti, atau sumber", "Search title, meaning, or source")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        EditorialPill(text.s("Semua", "All"), selected = !favoritesOnly, onClick = { favoritesOnly = false })
                        EditorialPill(
                            text = text.s("Tersimpan", "Saved"),
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = true }
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                }

                item(key = "result-heading") {
                    EditorialHeading(
                        title = section.displayLabel(text.english),
                        subtitle = if (favoritesOnly) text.s("Koleksi yang kamu simpan", "Your saved collection") else text.s("Ketuk kartu untuk membaca lengkap", "Tap a card to read it in full"),
                        trailing = { EditorialPill(text = resultCount.toString()) }
                    )
                    Spacer(Modifier.height(11.dp))
                }

                when (section) {
                    ContentTab.DUA -> {
                        val grouped = filteredDua.groupBy { it.displayCategory(text.english) }
                        grouped.forEach { (category, entries) ->
                            item(key = "section-$category") {
                                ContentSectionLabel(category, entries.size)
                            }
                            items(entries, key = { it.id }) { item ->
                                ContentCard(
                                    title = item.displayTitle(text.english),
                                    subtitle = text.s(item.translation, "Indonesian: ${item.translation}"),
                                    arabic = item.arabic,
                                    badge = if (item.repeat > 1) "${item.repeat}×" else null,
                                    favorite = item.id in prefs.contentFavorites,
                                    onFavorite = { prefs.toggleContentFavorite(item.id) },
                                    onClick = { selectedDua = item }
                                )
                                Spacer(Modifier.height(9.dp))
                            }
                        }
                    }

                    ContentTab.ASMA -> items(filteredAsma, key = { "asma-${it.number}" }) { item ->
                        ContentCard(
                            title = item.latin,
                            subtitle = item.displayMeaning(text.english),
                            arabic = item.arabic,
                            badge = item.number.toString().padStart(2, '0'),
                            favorite = "asma-${item.number}" in prefs.contentFavorites,
                            onFavorite = { prefs.toggleContentFavorite("asma-${item.number}") },
                            onClick = { selectedAsma = item }
                        )
                        Spacer(Modifier.height(9.dp))
                    }

                    ContentTab.HADITH -> items(filteredHadith, key = { "hadith-${it.number}" }) { item ->
                        ContentCard(
                            title = item.displayTitle(text.english),
                            subtitle = text.s("Terjemahan Inggris · ${item.source}", "English translation · ${item.source}"),
                            arabic = item.arabic,
                            badge = item.number.toString().padStart(2, '0'),
                            favorite = "hadith-${item.number}" in prefs.contentFavorites,
                            onFavorite = { prefs.toggleContentFavorite("hadith-${item.number}") },
                            onClick = { selectedHadith = item }
                        )
                        Spacer(Modifier.height(9.dp))
                    }
                }

                if (resultCount == 0) {
                    item(key = "content-empty") {
                        ContentEmptyState(favoritesOnly = favoritesOnly, query = query)
                    }
                }
            }
        }
    }

    selectedDua?.let { item ->
        DuaSheet(
            item = item,
            favorite = item.id in prefs.contentFavorites,
            onFavorite = { prefs.toggleContentFavorite(item.id) },
            onDismiss = { selectedDua = null }
        )
    }
    selectedAsma?.let { item ->
        AsmaSheet(
            item = item,
            favorite = "asma-${item.number}" in prefs.contentFavorites,
            onFavorite = { prefs.toggleContentFavorite("asma-${item.number}") },
            onDismiss = { selectedAsma = null }
        )
    }
    selectedHadith?.let { item ->
        HadithSheet(
            item = item,
            favorite = "hadith-${item.number}" in prefs.contentFavorites,
            onFavorite = { prefs.toggleContentFavorite("hadith-${item.number}") },
            onDismiss = { selectedHadith = null }
        )
    }
}

@Composable
private fun ContentCard(
    title: String,
    subtitle: String,
    arabic: String,
    badge: String?,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(
        onClick = onClick,
        radius = 21.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 15.dp, end = 6.dp, top = 13.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                Surface(
                    modifier = Modifier.size(39.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.onBackground)
                    }
                }
                Spacer(Modifier.width(11.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (arabic.isNotBlank()) {
                    Text(
                        arabic,
                        fontFamily = ArabicFontFamily,
                        fontSize = 21.sp,
                        lineHeight = 31.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onFavorite, modifier = Modifier.size(48.dp)) {
                Icon(
                    painterResource(if (favorite) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark),
                    if (favorite) LocalAppText.current.s("Hapus dari tersimpan", "Remove from saved") else LocalAppText.current.s("Simpan bacaan", "Save reading"),
                    Modifier.size(19.dp),
                    tint = colors.onBackground
                )
            }
        }
    }
}

@Composable
private fun ContentSectionLabel(text: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 13.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        Text("$count " + LocalAppText.current.s("bacaan", "readings"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ContentEmptyState(favoritesOnly: Boolean, query: String) {
    val text = LocalAppText.current
    EmptyStatePanel(
        icon = R.drawable.ic_book_open,
        title = if (favoritesOnly) text.s("Belum ada bacaan tersimpan", "No saved readings yet") else text.s("Bacaan tidak ditemukan", "Reading not found"),
        message = if (query.isNotBlank()) text.s("Coba gunakan kata kunci lain.", "Try another keyword.") else text.s("Simpan bacaan agar mudah dibuka kembali.", "Save readings to open them again easily."),
        modifier = Modifier.padding(top = 8.dp)
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DuaSheet(
    item: IslamicContentItem,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit
) {
    var count by remember(item.id) { mutableIntStateOf(0) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 700.dp).verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 34.dp)
        ) {
            DetailHeader(item.displayTitle(text.english), item.displayCategory(text.english), favorite, onFavorite)
            Spacer(Modifier.height(18.dp))
            EditorialCard(radius = 23.dp, tint = 0.06f, modifier = Modifier.fillMaxWidth()) {
                Text(
                    item.arabic,
                    fontFamily = ArabicFontFamily,
                    fontSize = 29.sp,
                    lineHeight = 52.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(18.dp).fillMaxWidth()
                )
            }
            if (item.latin.isNotBlank()) {
                Spacer(Modifier.height(15.dp))
                DetailLabel(text.s("LATIN", "TRANSLITERATION"))
                Text(item.latin, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(15.dp))
            DetailLabel(text.s("ARTI", "INDONESIAN TRANSLATION"))
            Text(item.translation, style = MaterialTheme.typography.bodyLarge)
            if (item.benefit.isNotBlank()) {
                Spacer(Modifier.height(17.dp))
                EditorialCard(radius = 18.dp, tint = 0.06f, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp)) {
                        DetailLabel(text.s("FAEDAH", "BENEFIT · INDONESIAN"))
                        Text(item.benefit, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(text.s("Penghitung bacaan", "Reading counter"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(text.s("Target ${item.repeat}×", "Target ${item.repeat}×"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Text("$count/${item.repeat}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(9.dp))
            LinearProgressIndicator(
                progress = { count.toFloat() / item.repeat.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = colors.onBackground,
                trackColor = colors.outlineVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { count = (count + 1).coerceAtMost(item.repeat) },
                enabled = count < item.repeat,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = CircleShape
            ) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (count >= item.repeat) text.s("Target selesai", "Target complete") else text.s("Hitung satu bacaan", "Count one reading"))
            }
            if (count > 0) {
                TextButton(onClick = { count = 0 }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(text.s("Ulangi hitungan", "Reset count")) }
            }
            if (item.source.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = colors.outlineVariant)
                Spacer(Modifier.height(11.dp))
                Text(text.s("Sumber · ${item.source}", "Source · ${item.source}"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AsmaSheet(
    item: AsmaName,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 38.dp)) {
            DetailHeader(item.latin, text.s("Asmaul Husna · ${item.number} dari 99", "99 Names · ${item.number} of 99"), favorite, onFavorite)
            Spacer(Modifier.height(22.dp))
            EditorialCard(radius = 26.dp, tint = 0.18f, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(27.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(item.arabic, fontFamily = ArabicFontFamily, fontSize = 52.sp, lineHeight = 72.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(9.dp))
                    Text(item.latin, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(item.displayMeaning(text.english), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(17.dp))
            Text(text.s("Sumber data · Asmaul Husna API (ekel.dev)", "Data source · Asmaul Husna API (ekel.dev)"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HadithSheet(
    item: HadithItem,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = colors.surface) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 700.dp).verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 38.dp)
        ) {
            DetailHeader(item.displayTitle(text.english), text.s("Arbain Nawawi · Hadis ${item.number}", "Arbain Nawawi · Hadith ${item.number}"), favorite, onFavorite)
            Spacer(Modifier.height(18.dp))
            EditorialCard(radius = 23.dp, tint = 0.06f, modifier = Modifier.fillMaxWidth()) {
                Text(
                    item.arabic,
                    fontFamily = ArabicFontFamily,
                    fontSize = 26.sp,
                    lineHeight = 48.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(18.dp).fillMaxWidth()
                )
            }
            Spacer(Modifier.height(18.dp))
            DetailLabel(text.s("TERJEMAHAN INGGRIS", "ENGLISH TRANSLATION"))
            Text(item.translationEnglish, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(11.dp))
            Text(text.s("Sumber · Hadith API · Unlicense", "Source · Hadith API · Unlicense"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailHeader(title: String, subtitle: String, favorite: Boolean, onFavorite: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = DisplaySerifStyle.copy(fontSize = 24.sp, lineHeight = 30.sp), color = MaterialTheme.colorScheme.onBackground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        GlassIconButton(
            icon = if (favorite) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            contentDescription = if (favorite) LocalAppText.current.s("Hapus dari tersimpan", "Remove from saved") else LocalAppText.current.s("Simpan bacaan", "Save reading"),
            onClick = onFavorite,
            iconSize = 19.dp
        )
    }
}

@Composable
private fun DetailLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(5.dp))
}
