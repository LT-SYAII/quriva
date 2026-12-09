package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.DailyContent
import com.quriva.app.model.LastRead
import com.quriva.app.model.SearchResult
import com.quriva.app.model.SurahMeta
import com.quriva.app.ui.BacaViewModel
import com.quriva.app.ui.BacaViewModelFactory
import com.quriva.app.ui.SurahIndexUiState
import com.quriva.app.ui.animateSectionSize
import com.quriva.app.ui.listChangeMotion
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.pressScale
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.DisplayFontFamily
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.theme.fade
import kotlin.math.roundToInt

private enum class SurahFilter(val label: String, val labelEn: String) {
    ALL("Semua", "All"),
    MAKKIYAH("Makkiyah", "Meccan"),
    MADANIYAH("Madaniyah", "Medinan");

    fun displayLabel(english: Boolean): String = if (english) labelEn else label
}

@Composable
fun BacaScreen(
    prefs: AppPreferences,
    onOpenSurah: (surah: Int, ayah: Int) -> Unit,
    onOpenJuz: () -> Unit,
    onOpenPages: () -> Unit,
    onOpenDivisions: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: BacaViewModel = viewModel(factory = BacaViewModelFactory(application, LocalAppText.current.english))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val reduceMotion = com.quriva.app.ui.LocalReduceMotion.current

    var query by rememberSaveable { mutableStateOf("") }
    var filterKey by rememberSaveable { mutableStateOf(SurahFilter.ALL.name) }
    val filter = SurahFilter.valueOf(filterKey)
    var ayahOfDay by remember { mutableStateOf<SearchResult?>(null) }

    val success = state as? SurahIndexUiState.Success
    val allSurahs = success?.surahs.orEmpty()
    val visibleSurahs = remember(allSurahs, query, filter) {
        val q = query.trim()
        allSurahs.filter { surah ->
            val matchesFilter = when (filter) {
                SurahFilter.ALL -> true
                SurahFilter.MAKKIYAH -> surah.place == "Makkiyah"
                SurahFilter.MADANIYAH -> surah.place == "Madaniyah"
            }
            val matchesQuery = q.isEmpty() ||
                surah.latinName.contains(q, ignoreCase = true) ||
                surah.translation.contains(q, ignoreCase = true) ||
                surah.translationEn.contains(q, ignoreCase = true) ||
                surah.nameArabic.contains(q) ||
                surah.number.toString() == q
            matchesFilter && matchesQuery
        }
    }

    val resumeSurah = prefs.lastRead?.surahNumber ?: 1
    val resumeArabicName = allSurahs.firstOrNull { it.number == resumeSurah }?.nameArabic.orEmpty()
    val skipMessage = if (prefs.skipMessageDate.isNotBlank()) prefs.skipMessageText else ""

    LaunchedEffect(prefs.uiLanguage) {
        prefs.evaluateSkipMessage()
    }
    LaunchedEffect(success) {
        if (success != null) {
            ayahOfDay = runCatching { DailyContent.ayahOfTheDay(application) }.getOrNull()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            FeatureTopBar(
                FeatureArea.QURAN,
                title = text.s("Baca Al-Qur'an", "Read the Qur'an"),
                subtitle = text.s("114 surah · lanjutkan tilawah", "114 surahs · continue reciting"),
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LocalDockPadding.current)
            ) {
                item(key = "continue") {
                    ContinueReadingCard(
                        lastRead = prefs.lastRead,
                        arabicName = resumeArabicName,
                        onOpen = onOpenSurah
                    )
                }

                item(key = "skip") {
                    AnimatedVisibility(
                        visible = skipMessage.isNotBlank(),
                        enter = if (reduceMotion) {
                            EnterTransition.None
                        } else {
                            fadeIn(tween(220)) + expandVertically()
                        },
                        exit = if (reduceMotion) {
                            ExitTransition.None
                        } else {
                            fadeOut(tween(180)) + shrinkVertically()
                        }
                    ) {
                        SkipMessageCard(
                            message = skipMessage,
                            onDismiss = { prefs.dismissSkipMessage() }
                        )
                    }
                }

                item(key = "reading-indexes") {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                        TextButton(onClick = onOpenJuz) { Text("Juz") }
                        TextButton(onClick = onOpenPages) { Text(text.s("Halaman mushaf", "Mushaf pages")) }
                        TextButton(onClick = onOpenDivisions) { Text(text.s("Pembagian ayat", "Verse divisions")) }
                    }
                }

                val ayat = ayahOfDay
                if (ayat != null) {
                    item(key = "ayah") {
                        AyatOfDayCard(
                            item = ayat,
                            onOpen = { onOpenSurah(ayat.surahNumber, ayat.ayahNumber) }
                        )
                    }
                }

                item(key = "search") {
                    SearchAndFilters(
                        query = query,
                        onQueryChange = { query = it },
                        filter = filter,
                        onFilterChange = { filterKey = it.name }
                    )
                }

                when (val uiState = state) {
                    is SurahIndexUiState.Loading -> {
                        items(count = 8, key = { "sk_" + it }) { SkeletonSurahRow() }
                    }

                    is SurahIndexUiState.Error -> {
                        item(key = "error") {
                            ErrorState(
                                message = uiState.message,
                                onRetry = viewModel::load
                            )
                        }
                    }

                    is SurahIndexUiState.Success -> {
                        item(key = "header") {
                            SectionHeader(count = visibleSurahs.size)
                        }
                        items(items = visibleSurahs, key = { it.number }, contentType = { "surah" }) { surah ->
                            SurahRow(
                                surah = surah,
                                modifier = listChangeMotion(),
                                onClick = { onOpenSurah(surah.number, 1) }
                            )
                        }
                        if (visibleSurahs.isEmpty()) {
                            item(key = "empty") { EmptyState(query) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ContinueReadingCard(
    lastRead: LastRead?,
    arabicName: String = "",
    onOpen: (Int, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val surahNumber = lastRead?.surahNumber ?: 1
    val ayah = lastRead?.ayah ?: 1
    val name = lastRead?.surahName ?: "Al-Fatihah"
    val total = lastRead?.totalAyah ?: 7
    val targetProgress = if (lastRead == null) 0f else (ayah.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = motionTween(380),
        label = "continueProgress"
    )

    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = { onOpen(surahNumber, ayah) },
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp)
            .pressScale(interaction),
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFDEBE80).copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
            Text(
                text = arabicName.ifBlank { surahNumber.toString().padStart(3, '0') },
                fontFamily = if (arabicName.isBlank()) DisplayFontFamily else ArabicFontFamily,
                color = colors.onBackground.fade(0.045f),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 92.sp),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clearAndSetSemantics { }
                    .padding(end = 8.dp, bottom = 2.dp)
            )
            Column(modifier = Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (lastRead == null) text.s("MULAI MEMBACA", "START READING") else text.s("TERAKHIR DIBACA", "LAST READ"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Surface(shape = CircleShape, color = colors.onBackground.fade(0.08f)) {
                        Text(
                            text = "QS " + surahNumber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onBackground
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = name,
                    style = DisplaySerifStyle.copy(fontSize = 30.sp, lineHeight = 38.sp),
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (lastRead == null) {
                        text.s("$total ayat · mulai dari awal", "$total verses · start from the beginning")
                    } else {
                        text.s("Ayat $ayah dari $total", "Verse $ayah of $total")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(20.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = colors.onBackground,
                    trackColor = colors.onBackground.fade(0.14f)
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.onBackground) {
                        Row(
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (lastRead == null) text.s("Bismillah, mulai", "Bismillah, start") else text.s("Lanjutkan tilawah", "Continue reciting"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.background
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_forward),
                                contentDescription = null,
                                tint = colors.background,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = (targetProgress * 100).roundToInt().toString() + "%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SkipMessageCard(message: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Surface(
        onClick = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_book_open),
                contentDescription = null,
                tint = colors.onBackground,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = text.s("Tutup", "Close"),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun AyatOfDayCard(item: SearchResult, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Surface(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colors.onBackground, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text.s("AYAT HARI INI", "VERSE OF THE DAY"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "QS. " + item.surahName + " : " + item.ayahNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(15.dp))
            Text(
                text = item.arabic,
                fontFamily = ArabicFontFamily,
                fontSize = 24.sp,
                lineHeight = 44.sp,
                color = colors.onBackground,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(11.dp))
            Text(
                text = item.translation,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = text.s("Buka ayat", "Open verse"),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onBackground
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchAndFilters(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: SurahFilter,
    onFilterChange: (SurahFilter) -> Unit
) {
    val text = LocalAppText.current
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp)
            .animateSectionSize()
    ) {
        EditorialSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = text.s("Cari surah, arti, atau nomor", "Search surah, meaning, or number"),
            onSearch = { focusManager.clearFocus() }
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SurahFilter.entries.forEach { item ->
                EditorialPill(
                    text = item.displayLabel(text.english),
                    selected = filter == item,
                    onClick = { onFilterChange(item) }
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(count: Int) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 26.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(text.s("Surah", "Surah"), style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        Spacer(Modifier.weight(1f))
        Surface(
            shape = CircleShape,
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Text(
                text = count.toString() + " / 114",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SurahRow(surah: SurahMeta, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .pressScale(interaction),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = surah.number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = surah.latinName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = surah.translatedName(text.english) + " · " + text.s("${surah.ayahCount} ayat", "${surah.ayahCount} verses"),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = surah.nameArabic,
                    fontFamily = ArabicFontFamily,
                    fontSize = 23.sp,
                    lineHeight = 31.sp,
                    color = colors.onBackground,
                    textAlign = TextAlign.End
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = surah.revelationPlace(text.english),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SkeletonSurahRow() {
    val colors = MaterialTheme.colorScheme
    val placeholder = colors.surfaceVariant
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(placeholder)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(placeholder)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.onBackground.fade(0.05f))
                )
            }
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(placeholder)
            )
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text.s("Konten gagal dimuat", "Failed to load content"),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = localizeErrorMessage(message, text.english) ?: message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.onBackground,
                contentColor = colors.background
            )
        ) {
            Text(text.s("Coba lagi", "Try again"), modifier = Modifier.padding(horizontal = 10.dp))
        }
    }
}

@Composable
private fun EmptyState(query: String) {
    val text = LocalAppText.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text.s("Surah tidak ditemukan", "Surah not found"),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (query.isBlank()) text.s("Coba ubah filter.", "Try changing the filter.")
            else text.s("Tidak ada hasil untuk \"$query\".", "No results for \"$query\"."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
