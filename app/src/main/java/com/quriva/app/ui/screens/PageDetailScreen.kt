package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.PageAyah
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.QuranApi
import com.quriva.app.data.QuranNavigationRepository
import com.quriva.app.data.QuranRepository
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.AnimatedListItem
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.theme.ArabicFontFamily
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@Composable
fun PageDetailScreen(
    page: Int,
    prefs: AppPreferences,
    onChangePage: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var verses by remember { mutableStateOf<List<PageAyah>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(page, reloadKey) {
        loading = true
        error = null
        try {
            verses = withContext(Dispatchers.IO) {
                QuranNavigationRepository.page(context, page).map { point ->
                    val ayah = QuranRepository.getSurah(context, point.surah).ayahs.first { it.numberInSurah == point.ayah }
                    PageAyah(point.surah, point.ayah, "${point.surah}:${point.ayah}", ayah.arabic,
                        point.page, point.juz, point.hizb, point.rub, point.manzil)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            error = QuranApi.friendlyNetworkError(t, text.english)
        } finally {
            loading = false
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, verses) {
        if (verses.isEmpty()) return@LaunchedEffect
        val byKey = verses.associateBy { it.verseKey }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                val layout = listState.layoutInfo
                val readingAreaEnd = layout.viewportEndOffset - layout.afterContentPadding
                if (listState.isScrollInProgress) emptyList() else layout.visibleItemsInfo
                    .filter { it.offset < readingAreaEnd && it.offset + it.size > layout.viewportStartOffset }
                    .mapNotNull { byKey[it.key] }
            }.filter { it.isNotEmpty() }.distinctUntilChanged().collect { visible ->
                val first = visible.first()
                visible.groupBy({ it.surah }, { it.ayah }).forEach { (surah, ayahs) ->
                    if (surah == first.surah) {
                        val meta = QuranRepository.getSurah(context, surah).meta
                        prefs.saveLastRead(surah, meta.latinName, first.ayah, meta.ayahCount, ayahs)
                    } else prefs.recordReadingProgress(surah, ayahs)
                }
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Top +
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                    )
                )
        ) {
            val pageMeta = verses.firstOrNull()
            FeatureTopBar(
                FeatureArea.QURAN,
                title = text.s("Halaman $page", "Page $page"),
                subtitle = if (pageMeta != null) "Juz ${pageMeta.juz} · Hizb ${pageMeta.hizb} · Manzil ${pageMeta.manzil}" else text.s("Mushaf Madinah", "Madinah mushaf"),
                onBack = onBack
            )

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(text.s("Memuat halaman...", "Loading page..."), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Text(text.s("Gagal memuat halaman", "Failed to load page"), style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                        Spacer(Modifier.height(8.dp))
                        Text(localizeErrorMessage(error, text.english) ?: "", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { reloadKey++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.onBackground,
                                contentColor = colors.background
                            )
                        ) { Text(text.s("Muat ulang", "Reload")) }
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = LocalDockPadding.current)
                ) {
                    item(key = "page-meta") {
                        EditorialCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 8.dp, bottom = 10.dp),
                            radius = 22.dp,
                            tint = 0.12f
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text.s("HALAMAN $page", "PAGE $page"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.3.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        if (pageMeta != null) "${pageMeta.verseKey} – ${verses.last().verseKey}" else text.s("Mushaf Madinah", "Madinah mushaf"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface
                                    )
                                }
                                if (pageMeta != null) {
                                    Text(
                                        text.s("${verses.size} ayat", "${verses.size} verses"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    itemsIndexed(verses, key = { _, v -> v.verseKey }) { index, v ->
                        AnimatedListItem(index = index) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .interactiveClickable { onOpenAyah(v.surah, v.ayah) }
                                    .padding(horizontal = 24.dp, vertical = 14.dp)
                            ) {
                                Text("${v.verseKey} · Juz ${v.juz}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Text(v.text, fontFamily = ArabicFontFamily, fontSize = prefs.arabicSize.sp,
                                    lineHeight = (prefs.arabicSize * prefs.arabicLineSpacing).sp, color = colors.onBackground,
                                    textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp), color = colors.outlineVariant)
                    }
                    if (verses.isEmpty()) {
                        item { Text(text.s("Tidak ada ayat pada halaman ini.", "No verses on this page."), modifier = Modifier.padding(24.dp), color = colors.onSurfaceVariant) }
                    }
                    item(key = "page-turn") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(enabled = page > 1, onClick = { onChangePage(page - 1) }) {
                                Icon(painterResource(R.drawable.ic_skip_previous), text.s("Halaman sebelumnya", "Previous page"))
                            }
                            Text("$page / 604", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                            IconButton(enabled = page < 604, onClick = { onChangePage(page + 1) }) {
                                Icon(painterResource(R.drawable.ic_skip_next), text.s("Halaman berikutnya", "Next page"))
                            }
                        }
                    }
                }
            }
        }
    }
}
