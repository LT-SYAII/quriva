package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.ContentProvenance
import com.quriva.app.data.DailyContent
import com.quriva.app.data.IslamicCalendar
import com.quriva.app.data.KhatamPlanner
import com.quriva.app.data.KhatamStats
import com.quriva.app.data.PrayerCities
import com.quriva.app.data.PrayerMethod
import com.quriva.app.data.PrayerTimes
import com.quriva.app.data.QariCollection
import com.quriva.app.data.RepeatMode
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.data.formatDuration
import com.quriva.app.model.LastRead
import com.quriva.app.model.SearchResult
import com.quriva.app.model.SurahMeta
import com.quriva.app.ui.HomeUiState
import com.quriva.app.ui.HomeViewModel
import com.quriva.app.ui.HomeViewModelFactory
import com.quriva.app.ui.LocalReduceMotion
import com.quriva.app.ui.ProgressViewModel
import com.quriva.app.ui.StreakStats
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.GlassCard
import com.quriva.app.ui.components.GlassIconButton
import com.quriva.app.ui.components.GlassPill
import com.quriva.app.ui.components.LiquidGlass
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.theme.fade
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private enum class SurahFilter(val label: String) {
    ALL("Semua"),
    MAKKIYAH("Makkiyah"),
    MADANIYAH("Madaniyah")
}

private class HomeActions(
    val openSearch: () -> Unit,
    val openBookmarks: () -> Unit,
    val openJuz: () -> Unit,
    val openProgress: () -> Unit,
    val openNotes: () -> Unit,
    val openPages: () -> Unit,
    val openMemorization: () -> Unit,
    val openContent: () -> Unit,
    val openNavigation: () -> Unit,
    val openTajweed: () -> Unit,
    val openAudioDownloads: () -> Unit,
    val openCalendar: () -> Unit,
    val openFriday: () -> Unit,
    val openPrayer: () -> Unit,
    val openKhatam: () -> Unit,
    val openSettings: () -> Unit
)

private data class ListenHeroUi(
    val qari: QariCollection?,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val isActive: Boolean,
    val isPlaying: Boolean,
    val progress: Float?,
    val positionMs: Long,
    val durationMs: Long,
    val sourceLabel: String,
    val riwayahLabel: String?,
    val surahCount: Int?,
    val errorMessage: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    prefs: AppPreferences,
    audioPlayer: SurahAudioPlayer,
    onOpenSurah: (surah: Int, ayah: Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenJuz: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenPages: () -> Unit,
    onOpenMemorization: () -> Unit,
    onOpenContent: () -> Unit,
    onOpenNavigation: () -> Unit,
    onOpenTajweed: () -> Unit,
    onOpenAudioDownloads: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenFriday: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenKhatam: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val application = context.applicationContext as Application
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModelFactory(application))
    val state by viewModel.state.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var filterKey by rememberSaveable { mutableStateOf(SurahFilter.ALL.name) }
    val filter = SurahFilter.valueOf(filterKey)
    val listState = rememberLazyListState()

    val success = state as? HomeUiState.Success
    val allSurahs = success?.surahs.orEmpty()
    var ayahOfDay by remember { mutableStateOf<SearchResult?>(null) }

    val actions = HomeActions(
        openSearch = onOpenSearch,
        openBookmarks = onOpenBookmarks,
        openJuz = onOpenJuz,
        openProgress = onOpenProgress,
        openNotes = onOpenNotes,
        openPages = onOpenPages,
        openMemorization = onOpenMemorization,
        openContent = onOpenContent,
        openNavigation = onOpenNavigation,
        openTajweed = onOpenTajweed,
        openAudioDownloads = onOpenAudioDownloads,
        openCalendar = onOpenCalendar,
        openFriday = onOpenFriday,
        openPrayer = onOpenPrayer,
        openKhatam = onOpenKhatam,
        openSettings = onOpenSettings
    )

    val hijriLabel = remember(prefs.hijriAdjustment) {
        IslamicCalendar.hijriLabel(IslamicCalendar.today(prefs.hijriAdjustment))
    }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }

    LaunchedEffect(Unit) {
        prefs.evaluateSkipMessage()
    }
    LaunchedEffect(success) {
        if (success != null) {
            ayahOfDay = try { DailyContent.ayahOfTheDay(application) } catch (_: Throwable) { null }
        }
    }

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
                surah.nameArabic.contains(q) ||
                surah.number.toString() == q
            matchesFilter && matchesQuery
        }
    }

    val streak = ProgressViewModel.compute(prefs)
    val skipMessage = if (prefs.skipMessageDate.isNotBlank()) prefs.skipMessageText else ""
    val resumeSurah = prefs.lastRead?.surahNumber ?: 1
    val resumeArabicName = allSurahs.firstOrNull { it.number == resumeSurah }?.nameArabic.orEmpty()
    val dueReviews = prefs.memorizationEntries.count { it.reviewAt <= System.currentTimeMillis() }

    val qariState by viewModel.qariState.collectAsStateWithLifecycle()
    var selectedQariId by rememberSaveable { mutableStateOf<String?>(null) }
    var showQariCatalog by rememberSaveable { mutableStateOf(false) }
    val qariChoices = qariState.all.ifEmpty { qariState.featured }
    val selectedQari = qariChoices.firstOrNull { it.qari.id == selectedQariId }
        ?: qariState.featured.firstOrNull()
        ?: qariChoices.firstOrNull()

    val listeningSurahNumber = prefs.lastRead?.surahNumber
        ?: prefs.lastAudioSurah.takeIf { it in 1..114 }
        ?: 1
    val listeningMeta = allSurahs.firstOrNull { it.number == listeningSurahNumber }
    val listeningSurahName = listeningMeta?.latinName
        ?: prefs.lastAudioSurahName.takeIf { prefs.lastAudioSurah == listeningSurahNumber && it.isNotBlank() }
        ?: if (listeningSurahNumber == 1) "Al-Fatihah" else "Surah " + listeningSurahNumber
    val listeningAyahCount = listeningMeta?.ayahCount ?: if (listeningSurahNumber == 1) 7 else 0

    val active = audioPlayer.currentTitle != null
    val activeQari = if (active) {
        qariChoices.firstOrNull { it.playbackReciterId == audioPlayer.activeReciterId }
            ?: qariChoices.firstOrNull { it.qari.legacyReciterId == audioPlayer.activeReciterId }
    } else {
        null
    }
    val activeSurahName = audioPlayer.activeSurahName ?: "Al-Qur'an"
    val activeReciterName = audioPlayer.activeReciterName ?: activeQari?.qari?.name ?: ""
    val activeSourceLabel = when (audioPlayer.activeSource) {
        "mp3quran" -> "MP3Quran"
        "quran.com" -> "Quran.com"
        else -> "Murottal"
    }
    val activeDuration = audioPlayer.durationMs
    val activePosition = audioPlayer.positionMs
    val activeProgress = if (activeDuration > 0L) {
        (activePosition.toFloat() / activeDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val activeSubtitle = buildList {
        if (activeReciterName.isNotBlank()) add(activeReciterName)
        if (audioPlayer.activeAyahNumber > 0) add("Ayat " + audioPlayer.activeAyahNumber)
        add(activeSourceLabel)
    }.joinToString(" · ")

    val resumeQari = qariChoices.firstOrNull { it.playbackReciterId == prefs.lastAudioReciter }
        ?: qariChoices.firstOrNull { it.qari.legacyReciterId == prefs.lastAudioReciter }
    val canResumeChapter = !active &&
        prefs.lastAudioSource == "mp3quran" &&
        prefs.lastAudioSurah in 1..114 &&
        resumeQari != null
    val resumeSurahName = allSurahs.firstOrNull { it.number == prefs.lastAudioSurah }?.latinName
        ?: prefs.lastAudioSurahName.takeIf { it.isNotBlank() }
        ?: if (prefs.lastAudioSurah == 1) "Al-Fatihah" else "Surah " + prefs.lastAudioSurah

    val heroQari = when {
        active -> activeQari
        canResumeChapter -> resumeQari
        else -> selectedQari
    }
    val hero = ListenHeroUi(
        qari = heroQari,
        eyebrow = when {
            active && audioPlayer.isBuffering -> "MEMUAT AUDIO"
            active && audioPlayer.isPlaying -> "SEDANG DIPUTAR"
            active -> "DIJEDA"
            canResumeChapter -> "LANJUTKAN MENDENGARKAN"
            else -> "MULAI MENDENGARKAN"
        },
        title = when {
            active -> activeSurahName
            canResumeChapter -> resumeQari.qari.name
            else -> selectedQari?.qari?.name ?: "Pilih qari"
        },
        subtitle = when {
            active -> activeSubtitle
            canResumeChapter -> "QS " + resumeSurahName + " · " + formatDuration(prefs.lastAudioPositionMs)
            else -> "QS " + listeningSurahName + " · " + listeningAyahCount + " ayat"
        },
        isActive = active,
        isPlaying = active && audioPlayer.isPlaying,
        progress = if (active) activeProgress else null,
        positionMs = when {
            active -> activePosition
            canResumeChapter -> prefs.lastAudioPositionMs
            else -> 0L
        },
        durationMs = if (active) activeDuration else 0L,
        sourceLabel = if (active) activeSourceLabel else "MP3Quran",
        riwayahLabel = (heroQari ?: selectedQari)?.preferredRecitation?.riwayah?.name,
        surahCount = (heroQari ?: selectedQari)?.preferredRecitation?.surahCount,
        errorMessage = audioPlayer.errorMessage
    )

    fun startQariAudio(
        collection: QariCollection,
        requestedSurah: Int,
        requestedName: String,
        startPositionMs: Long = 0L
    ) {
        val recitation = collection.preferredRecitation
        val targetSurah = if (recitation.availability.contains(requestedSurah)) {
            requestedSurah
        } else {
            recitation.availability.surahNumbers.minOrNull() ?: return
        }
        val targetName = if (targetSurah == requestedSurah) requestedName else "Surah " + targetSurah
        val asset = recitation.audioAsset(targetSurah) ?: return
        selectedQariId = collection.qari.id
        audioPlayer.setRepeat(
            runCatching { RepeatMode.valueOf(prefs.repeatMode.ifBlank { "OFF" }) }
                .getOrDefault(RepeatMode.OFF)
        )
        audioPlayer.setSpeed(prefs.playbackSpeed)
        audioPlayer.setSleepTimer(prefs.sleepTimerMinutes)
        audioPlayer.playChapterUrl(
            surahNumber = targetSurah,
            surahName = targetName,
            reciterId = collection.playbackReciterId,
            reciterName = collection.qari.name,
            url = asset.url,
            startPositionMs = startPositionMs,
            source = "mp3quran"
        )
    }

    fun playQari(collection: QariCollection?) {
        val target = collection ?: return
        startQariAudio(target, listeningSurahNumber, listeningSurahName)
    }

    fun resumeChapter() {
        val target = resumeQari ?: return
        startQariAudio(target, prefs.lastAudioSurah, resumeSurahName, prefs.lastAudioPositionMs)
    }

    val onHeroAction: () -> Unit = {
        when {
            active -> audioPlayer.toggle()
            canResumeChapter -> resumeChapter()
            else -> playQari(selectedQari)
        }
    }
    val onQariAction: (QariCollection) -> Unit = { collection ->
        if (active && audioPlayer.activeReciterId == collection.playbackReciterId) {
            audioPlayer.toggle()
        } else {
            startQariAudio(collection, listeningSurahNumber, listeningSurahName)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val safeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                ),
            state = listState,
            // Keep the final card clear of the floating bottom dock and gesture area.
            // Top inset is content padding so the list scrolls under the status bar.
            contentPadding = PaddingValues(top = safeTop, bottom = LocalDockPadding.current)
        ) {
            item(key = "header") {
                HomeHeader(actions = actions)
            }

            item(key = "intro") {
                HomeIntro(greeting = greeting, hijriLabel = hijriLabel)
            }

            item(key = "continue") {
                ContinueReadingCard(
                    lastRead = prefs.lastRead,
                    arabicName = resumeArabicName,
                    onOpen = onOpenSurah
                )
            }

            item(key = "listen") {
                ListenHeroCard(
                    hero = hero,
                    onAction = onHeroAction,
                    onOpenCatalog = { showQariCatalog = true },
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp)
                )
            }

            item(key = "qari") {
                QariDiscoverySection(
                    qaris = qariState.featured.ifEmpty { qariState.all },
                    selectedId = selectedQari?.qari?.id,
                    activeId = activeQari?.qari?.id,
                    isPlaying = audioPlayer.isPlaying,
                    loading = qariState.loading && qariState.all.size <= qariState.featured.size,
                    onSelect = onQariAction,
                    onOpenCatalog = { showQariCatalog = true }
                )
            }

            item(key = "prayer") {
                NextPrayerCard(prefs = prefs, onOpen = onOpenPrayer)
            }

            val ayat = ayahOfDay
            if (ayat != null) {
                item(key = "ayah_of_day") {
                    AyatOfDayCard(ayat, onOpen = { onOpenSurah(ayat.surahNumber, ayat.ayahNumber) })
                }
            }

            item(key = "metrics") {
                HomeMetricsRow(
                    streak = streak,
                    prefs = prefs,
                    dueReviews = dueReviews,
                    onOpenProgress = onOpenProgress,
                    onOpenKhatam = onOpenKhatam,
                    onOpenMemorization = onOpenMemorization
                )
            }

            item(key = "quick_actions") {
                HomeQuickActions(actions = actions)
            }

            when (val uiState = state) {
                is HomeUiState.Loading -> {
                    item(key = "search_skeleton") { SearchSkeleton() }
                    items(count = 8, key = { "sk_$it" }) { SkeletonSurahRow() }
                }

                is HomeUiState.Error -> {
                    item(key = "error") {
                        ErrorState(
                            message = uiState.message,
                            onRetry = viewModel::load
                        )
                    }
                }

                is HomeUiState.Success -> {
                    item(key = "skip") {
                        AnimatedVisibility(
                            visible = skipMessage.isNotBlank(),
                            enter = fadeIn(tween(220)) + expandVertically(),
                            exit = fadeOut(tween(180)) + shrinkVertically()
                        ) {
                            SkipMessageCard(
                                message = skipMessage,
                                onDismiss = { prefs.dismissSkipMessage() }
                            )
                        }
                    }
                    item(key = "rhythm") {
                        TodayRhythmCard(stats = streak, onOpen = onOpenProgress)
                    }
                    item(key = "worship") {
                        WorshipTrackerCard(
                            prefs = prefs,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .padding(top = 14.dp)
                        )
                    }
                    item(key = "khatam") {
                        val khatamStats = remember(
                            prefs.lastRead,
                            prefs.khatamStartDate,
                            prefs.khatamStartVerse,
                            prefs.khatamTargetDays
                        ) {
                            KhatamPlanner.compute(context, prefs)
                        }
                        KhatamHomeCard(
                            stats = khatamStats,
                            onOpen = onOpenKhatam,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .padding(top = 14.dp)
                        )
                    }
                    item(key = "search_filters") {
                        SearchAndFilters(
                            query = query,
                            onQueryChange = { query = it },
                            filter = filter,
                            onFilterChange = { filterKey = it.name }
                        )
                    }
                    item(key = "section_header") {
                        SectionHeader(count = visibleSurahs.size)
                    }
                    items(items = visibleSurahs, key = { it.number }, contentType = { "surah" }) { surah ->
                        Box(modifier = Modifier.animateItem()) {
                            SurahRow(surah = surah, onClick = { onOpenSurah(surah.number, 1) })
                        }
                    }
                    if (visibleSurahs.isEmpty()) {
                        item(key = "empty") { EmptyState(query) }
                    }
                }
            }
        }

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(safeTop + 10.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.background.copy(alpha = 0.88f), Color.Transparent)
                    )
                )
        )
    }

    if (showQariCatalog) {
        QariCatalogSheet(
            qaris = qariState.all,
            targetSurahName = listeningSurahName,
            targetAyahCount = listeningAyahCount,
            loading = qariState.loading,
            remoteAvailable = qariState.remoteAvailable,
            errorMessage = qariState.errorMessage,
            provenance = qariState.provenance,
            onRetry = { viewModel.refreshQariCatalog(force = true) },
            onPlay = { collection ->
                startQariAudio(collection, listeningSurahNumber, listeningSurahName)
                showQariCatalog = false
            },
            onDismiss = { showQariCatalog = false }
        )
    }

}

@Composable
private fun ListenHeroCard(
    hero: ListenHeroUi,
    onAction: () -> Unit,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val heroTint = remember(hero.qari?.qari?.id) {
        qariArtworkPalette(hero.qari?.qari?.id ?: "quriva")[1]
    }
    LiquidGlass(
        modifier = modifier.fillMaxWidth(),
        radius = 30.dp,
        tint = if (hero.isActive) 0.22f else 0.16f
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(listOf(heroTint.copy(alpha = 0.30f), Color.Transparent))
                )
        )
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hero.isActive) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .background(
                                if (hero.isPlaying) colors.onBackground else colors.onSurfaceVariant,
                                CircleShape
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = hero.eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.35.sp,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = colors.onBackground.copy(alpha = 0.07f),
                    contentColor = colors.onSurfaceVariant
                ) {
                    Text(
                        text = hero.sourceLabel,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(
                            onClickLabel = "Buka katalog qari",
                            onClick = onOpenCatalog
                        )
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QariArtwork(
                        qari = hero.qari,
                        modifier = Modifier.size(78.dp),
                        cornerRadius = 22.dp,
                        letterSizeSp = 26f
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = hero.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = hero.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    onClick = onAction,
                    modifier = Modifier.size(54.dp),
                    shape = CircleShape,
                    color = colors.onBackground,
                    contentColor = colors.background
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (hero.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                            ),
                            contentDescription = if (hero.isPlaying) "Jeda audio" else "Putar audio",
                            modifier = Modifier.size(21.dp),
                            tint = colors.background
                        )
                    }
                }
            }

            val progress = hero.progress
            if (hero.isActive && progress != null) {
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = colors.onBackground,
                    trackColor = colors.onBackground.fade(0.16f)
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatDuration(hero.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatDuration(hero.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            } else {
                Spacer(Modifier.height(15.dp))
                HorizontalDivider(color = colors.outlineVariant)
                Spacer(Modifier.height(11.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val detail = listOfNotNull(
                        hero.riwayahLabel,
                        hero.surahCount?.let { it.toString() + " surah" }
                    ).joinToString(" · ")
                    Text(
                        text = detail.ifBlank {
                            if (hero.isActive) "Audio dari sumber" else "Pilih qari"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            hero.isActive && hero.isPlaying -> "Sedang diputar"
                            hero.isActive -> "Menyiapkan audio"
                            else -> "Siap diputar"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (!hero.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = hero.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QariDiscoverySection(
    qaris: List<QariCollection>,
    selectedId: String?,
    activeId: String?,
    isPlaying: Boolean,
    loading: Boolean,
    onSelect: (QariCollection) -> Unit,
    onOpenCatalog: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Qari pilihan",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Suara dari katalog MP3Quran",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Lihat semua",
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Buka katalog qari", onClick = onOpenCatalog)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        if (qaris.isEmpty()) {
            LiquidGlass(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                radius = 22.dp,
                tint = 0.08f
            ) {
                Text(
                    text = "Memuat katalog qari...",
                    modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = qaris, key = { it.qari.id }) { qari ->
                    QariCard(
                        qari = qari,
                        selected = selectedId == qari.qari.id,
                        active = activeId == qari.qari.id,
                        playing = activeId == qari.qari.id && isPlaying,
                        onClick = { onSelect(qari) }
                    )
                }
            }
        }
        if (loading) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(2.dp)
                    .clip(CircleShape),
                color = colors.onBackground.copy(alpha = 0.60f),
                trackColor = colors.onBackground.fade(0.16f)
            )
        }
    }
}

@Composable
private fun QariCard(
    qari: QariCollection,
    selected: Boolean,
    active: Boolean,
    playing: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val recitation = qari.preferredRecitation
    val label = qari.qari.name
    val showPause = active && playing
    Column(
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = if (playing) {
                    "Jeda " + label
                } else {
                    "Putar " + label + ", " + recitation.riwayah.name
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            QariArtwork(
                qari = qari,
                modifier = Modifier
                    .size(128.dp)
                    .then(
                        if (selected) {
                            Modifier.border(2.dp, colors.onBackground.fade(0.9f), CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                cornerRadius = 64.dp,
                letterSizeSp = 40f
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(34.dp),
                shape = CircleShape,
                color = if (showPause) colors.onBackground else colors.surface.copy(alpha = 0.84f),
                contentColor = if (showPause) colors.background else colors.onBackground
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            if (showPause) R.drawable.ic_pause else R.drawable.ic_play
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (showPause) colors.background else colors.onBackground
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = qari.qari.name,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = recitation.surahCount.toString() + " surah",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun QariArtwork(
    qari: QariCollection?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp,
    letterSizeSp: Float
) {
    val id = qari?.qari?.id ?: "quriva"
    val palette = remember(id) { qariArtworkPalette(id) }
    val arabic = qari?.qari?.arabicName?.trim()?.firstOrNull()?.toString()
    val initial = arabic
        ?: qari?.qari?.name?.trim()?.firstOrNull()?.uppercase(Locale.ROOT)
        ?: "ق"
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(palette))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(cornerRadius))
            .drawBehind {
                val min = size.minDimension
                drawCircle(
                    color = Color.White.copy(alpha = 0.09f),
                    radius = min * 0.40f,
                    center = Offset(size.width * 0.82f, size.height * 0.18f),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = min * 0.26f,
                    center = Offset(size.width * 0.82f, size.height * 0.18f),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(0f, size.height * 0.82f),
                    end = Offset(size.width, size.height * 0.56f),
                    strokeWidth = 1.dp.toPx()
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontFamily = if (arabic != null) {
                ArabicFontFamily
            } else {
                androidx.compose.ui.text.font.FontFamily.Serif
            },
            fontSize = letterSizeSp.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFF3E7CE)
        )
    }
}

private fun qariArtworkPalette(id: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF0B3D2E), Color(0xFF17775A)), // zamrud
        listOf(Color(0xFF3B1030), Color(0xFF8A3470)), // plum
        listOf(Color(0xFF0E2A55), Color(0xFF2A62BD)), // biru
        listOf(Color(0xFF4A1D12), Color(0xFFB45A32)), // terakota
        listOf(Color(0xFF3A2A06), Color(0xFFB98A2E)), // emas
        listOf(Color(0xFF1A1F3D), Color(0xFF5B4BD6))  // violet
    )
    val index = (id.hashCode() and Int.MAX_VALUE) % palettes.size
    return palettes[index]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QariCatalogSheet(
    qaris: List<QariCollection>,
    targetSurahName: String,
    targetAyahCount: Int,
    loading: Boolean,
    remoteAvailable: Boolean,
    errorMessage: String?,
    provenance: ContentProvenance?,
    onRetry: () -> Unit,
    onPlay: (QariCollection) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(qaris, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            qaris
        } else {
            qaris.filter { item ->
                item.qari.name.contains(q, ignoreCase = true) ||
                    item.qari.arabicName?.contains(q) == true ||
                    item.preferredRecitation.riwayah.name.contains(q, ignoreCase = true)
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Katalog qari",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onBackground
                    )
                    Text(
                        text = (if (remoteAvailable) "Global" else "Kurasi luring") +
                            " · " + qaris.size + " qari",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Tutup",
                        tint = colors.onBackground
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Putar QS " + targetSurahName + " · " + targetAyahCount + " ayat",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            LiquidGlass(
                modifier = Modifier.fillMaxWidth(),
                radius = 20.dp,
                tint = 0.10f
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            "Cari qari atau riwayat",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Hapus pencarian",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = colors.onSurface
                    )
                )
            }

            if (loading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
                    color = colors.onBackground.copy(alpha = 0.60f),
                    trackColor = colors.onBackground.fade(0.16f)
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.onBackground.copy(alpha = 0.06f),
                    contentColor = colors.onSurface
                ) {
                    Row(
                        Modifier.padding(start = 13.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMessage,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = onRetry,
                            shape = CircleShape,
                            color = colors.onBackground,
                            contentColor = colors.background
                        ) {
                            Text(
                                text = "Coba",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
            ) {
                items(items = filtered, key = { it.qari.id }) { item ->
                    QariCatalogRow(
                        qari = item,
                        onClick = { onPlay(item) }
                    )
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "Qari tidak ditemukan.",
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                item(key = "source") {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = colors.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Sumber metadata: " + (provenance?.providerName ?: "MP3Quran"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = provenance?.usageNote
                            ?: "Audio dialirkan dari CDN penyedia. Quriva tidak memuat biografi atau foto qari.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun QariCatalogRow(
    qari: QariCollection,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val recitation = qari.preferredRecitation
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Putar " + qari.qari.name
            },
        color = Color.Transparent,
        contentColor = colors.onSurface
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QariArtwork(
                    qari = qari,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 14.dp,
                    letterSizeSp = 16f
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = qari.qari.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = recitation.riwayah.name + " · " + recitation.surahCount + " surah",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
private fun HomeHeader(actions: HomeActions) {
    val colors = MaterialTheme.colorScheme
    LiquidGlass(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        radius = 26.dp,
        tint = 0.14f
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.surface.copy(alpha = 0.72f))
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "QURIVA",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.4.sp,
                    color = colors.onBackground
                )
                Text(
                    text = "Al-Qur'an, qari & ibadah harian",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            GlassIconButton(
                icon = R.drawable.ic_tune,
                contentDescription = "Pengaturan",
                onClick = actions.openSettings,
                modifier = Modifier.size(44.dp),
                iconSize = 19.dp
            )
        }
    }
}

@Composable
private fun HomeIntro(greeting: String, hijriLabel: String) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 22.dp, bottom = 2.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = greeting.uppercase(Locale.forLanguageTag("id-ID")),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            GlassPill(hijriLabel)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Baca dengan tenang.",
            style = com.quriva.app.ui.theme.DisplaySerifStyle.copy(
                fontSize = 34.sp,
                lineHeight = 44.sp
            ),
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Satu ayat hari ini, satu langkah lebih dekat.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun HomeQuickActions(actions: HomeActions) {
    val colors = MaterialTheme.colorScheme
    val items = listOf(
        Triple(R.drawable.ic_headphones, "Murottal", actions.openAudioDownloads),
        Triple(R.drawable.ic_layers, "Juz", actions.openJuz),
        Triple(R.drawable.ic_book_open, "Mushaf", actions.openPages),
        Triple(R.drawable.ic_copy, "Catatan", actions.openNotes)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { (icon, label, onClick) ->
            LiquidGlass(
                onClick = onClick,
                modifier = Modifier
                    .weight(1f)
                    .height(70.dp),
                radius = 20.dp,
                tint = 0.10f
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.onBackground.copy(alpha = 0.07f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = null,
                            tint = colors.onBackground,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeMetricsRow(
    streak: StreakStats,
    prefs: AppPreferences,
    dueReviews: Int,
    onOpenProgress: () -> Unit,
    onOpenKhatam: () -> Unit,
    onOpenMemorization: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val khatam = remember(
        prefs.lastRead,
        prefs.khatamStartDate,
        prefs.khatamStartVerse,
        prefs.khatamTargetDays
    ) {
        KhatamPlanner.compute(context, prefs)
    }
    val percent = (khatam.percent * 100).roundToInt()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(
            modifier = Modifier.weight(1f),
            onClick = onOpenProgress,
            contentPadding = PaddingValues(15.dp)
        ) {
            Text(
                text = "STREAK",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = streak.streakDays.toString(),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onBackground
            )
            Text(
                text = "hari berturut",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (streak.streakDays / 30f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = colors.onBackground,
                trackColor = colors.outlineVariant
            )
        }
        GlassCard(
            modifier = Modifier.weight(1f),
            onClick = onOpenKhatam,
            contentPadding = PaddingValues(15.dp)
        ) {
            Text(
                text = "KHATAM",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (khatam.started) "$percent%" else "—",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onBackground
            )
            Text(
                text = if (khatam.started) "perjalanan" else "Buat rencana khatam",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { khatam.percent },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = colors.onBackground,
                trackColor = colors.outlineVariant
            )
        }
    }
    if (dueReviews > 0) {
        Spacer(Modifier.height(10.dp))
        LiquidGlass(
            onClick = onOpenMemorization,
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
            radius = 18.dp,
            tint = 0.10f
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colors.onBackground.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_book_open),
                        contentDescription = null,
                        tint = colors.onBackground,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "$dueReviews hafalan perlu diulang · buka murajaah",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}



@Composable
private fun NextPrayerCard(prefs: AppPreferences, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var now by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val city = remember(prefs.prayerCityId) { PrayerCities.byId(prefs.prayerCityId) }
    val method = remember(prefs.prayerMethod) {
        runCatching { PrayerMethod.valueOf(prefs.prayerMethod) }.getOrDefault(PrayerMethod.KEMENAG)
    }
    val dayKey = remember(now) {
        SimpleDateFormat("yyyyMMdd", Locale.US).format(java.util.Date(now))
    }
    val schedule = remember(city, method, prefs.prayerAsrHanafi, dayKey) {
        PrayerTimes.schedule(city, method, prefs.prayerAsrHanafi, now)
    }
    val next = schedule.next(now)
    val remaining = next?.millis?.minus(now) ?: 0L

    LiquidGlass(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp),
        radius = 22.dp,
        tint = 0.12f
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.onBackground.copy(alpha = 0.08f))
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_schedule),
                    contentDescription = null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "SALAT BERIKUTNYA · ${city.name.uppercase(Locale.forLanguageTag("id-ID"))}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = .7.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        next?.prayer?.label ?: "Jadwal salat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                    if (next != null) {
                        Text(
                            " · ${PrayerTimes.formatClock(next.millis, city.timeZoneId)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    if (next == null) "Atur kota"
                    else if (remaining < 60_000L) "sekarang"
                    else "${PrayerTimes.countdownLabel(remaining)} lagi",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                painterResource(R.drawable.ic_arrow_forward),
                contentDescription = "Buka jadwal salat",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun KhatamHomeCard(
    stats: KhatamStats,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val percent = (stats.percent * 100).roundToInt()
    LiquidGlass(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        radius = 24.dp,
        tint = 0.14f
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.onBackground.copy(alpha = 0.08f))
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_book_open),
                        contentDescription = null,
                        tint = colors.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "RENCANA KHATAM",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        if (stats.started) "$percent% perjalanan khatam" else "Mulai rencana khatam",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colors.onBackground,
                    contentColor = colors.background
                ) {
                    Text(
                        if (stats.started) "$percent%" else "Mulai",
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { stats.percent },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = colors.onBackground,
                trackColor = colors.onBackground.fade(0.16f)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (stats.started) {
                    "Sisa ${stats.remainingVerses} ayat · target ${KhatamPlanner.todayDailyTarget(stats)} per hari"
                } else {
                    "Pilih target 30–365 hari, progres dihitung dari posisi terakhir dibaca."
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
@Composable
private fun SkipMessageCard(message: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        if (!reduceMotion && pressed) 0.985f else 1f,
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "skipScale"
    )
    LiquidGlass(
        onClick = onDismiss,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        radius = 18.dp,
        tint = 0.10f
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = painterResource(R.drawable.ic_book_open), contentDescription = null, tint = colors.onBackground, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.onBackground, modifier = Modifier.weight(1f))
            Icon(painter = painterResource(R.drawable.ic_close), contentDescription = "Tutup", tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}
@Composable
private fun ContinueReadingCard(
    lastRead: LastRead?,
    arabicName: String,
    onOpen: (Int, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val surahNumber = lastRead?.surahNumber ?: 1
    val ayah = lastRead?.ayah ?: 1
    val name = lastRead?.surahName ?: "Al-Fatihah"
    val total = lastRead?.totalAyah ?: 7
    val targetProgress = (ayah.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reduceMotion) tween(1) else tween(700),
        label = "continueProgress"
    )

    LiquidGlass(
        onClick = { onOpen(surahNumber, ayah) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        radius = 28.dp,
        tint = 0.18f
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = arabicName.ifBlank { "بِسْمِ اللهِ" },
                fontFamily = ArabicFontFamily,
                color = colors.onBackground.fade(0.045f),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 96.sp),
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 20.dp)
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.Black.copy(alpha = 0.03f))
                        )
                    )
            )
            Column(modifier = Modifier.padding(23.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (lastRead == null) "MULAI MEMBACA" else "TERAKHIR DIBACA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    GlassPill(text = "QS $surahNumber")
                }
                Spacer(Modifier.height(13.dp))
                Text(
                    text = name,
                    style = DisplaySerifStyle.copy(fontSize = 32.sp, lineHeight = 40.sp),
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (lastRead == null) "$total ayat · mulai dari awal" else "Ayat $ayah dari $total · Juz ${((surahNumber - 1) / 20) + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(22.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = colors.onBackground,
                    trackColor = colors.onBackground.fade(0.16f)
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = colors.onBackground,
                        contentColor = colors.background
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (lastRead == null) "Bismillah, mulai" else "Lanjutkan tilawah",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(9.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_forward),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${(targetProgress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AyatOfDayCard(item: SearchResult, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        if (!reduceMotion && pressed) 0.985f else 1f,
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "ayahScale"
    )

    LiquidGlass(
        onClick = onOpen,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        radius = 26.dp,
        tint = 0.14f
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "”",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontSize = 104.sp,
                lineHeight = 86.sp,
                color = colors.onBackground.fade(0.05f),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 14.dp)
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.05f), Color.Transparent, Color.Black.copy(alpha = 0.02f))
                        )
                    )
            )
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(colors.onBackground, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "AYAT HARI INI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.35.sp,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "QS. ${item.surahName} : ${item.ayahNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = item.arabic,
                    fontFamily = ArabicFontFamily,
                    fontSize = 25.sp,
                    lineHeight = 47.sp,
                    color = colors.onBackground,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(13.dp))
                Text(
                    text = item.translation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(17.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Buka ayat", style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = null,
                        tint = colors.onBackground,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Renungan harian",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayRhythmCard(stats: StreakStats, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        if (!reduceMotion && pressed) 0.985f else 1f,
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "rhythmScale"
    )
    var barsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { barsVisible = true }

    val week = remember(stats.days) { stats.days.takeLast(7) }
    val maxValue = remember(week) {
        week.maxOfOrNull { it.readCount + it.playCount }?.coerceAtLeast(1) ?: 1
    }
    val labels = remember(week) {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val formatter = SimpleDateFormat("EE", Locale.forLanguageTag("id-ID"))
        week.map { day ->
            runCatching { formatter.format(parser.parse(day.date)!!).replace(".", "") }
                .getOrDefault(day.date.takeLast(2))
        }
    }
    val todayTotal = stats.todayRead + stats.todayPlay

    LiquidGlass(
        onClick = onOpen,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        radius = 26.dp,
        tint = 0.12f
    ) {
        Column(modifier = Modifier.padding(19.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RITME TILAWAH",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.35.sp,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (stats.streakDays > 0) "${stats.streakDays} hari berturut-turut" else "Mulai ritme hari ini",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground
                    )
                }
                Surface(shape = CircleShape, color = colors.onBackground) {
                    Text(
                        text = if (stats.streakDays > 0) "${stats.streakDays}🔥" else "0🔥",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.background
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                week.forEachIndexed { index, day ->
                    val total = day.readCount + day.playCount
                    val fraction = (total.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
                    val target = if (barsVisible) 5f + 32f * fraction else 3f
                    val barHeight by animateFloatAsState(
                        targetValue = target,
                        animationSpec = tween(
                            durationMillis = if (reduceMotion) 1 else 520,
                            delayMillis = if (reduceMotion) 0 else index * 35
                        ),
                        label = "rhythmBar$index"
                    )
                    val isToday = index == week.lastIndex
                    val barColor = when {
                        total == 0 -> colors.onBackground.fade(0.12f)
                        isToday -> colors.onBackground
                        else -> colors.onSurfaceVariant.fade(0.55f)
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.height(39.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(barHeight.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(barColor)
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = labels.getOrElse(index) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) colors.onBackground else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(15.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (todayTotal == 0) "Belum ada aktivitas hari ini" else "Hari ini $todayTotal aktivitas",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Rata-rata ${stats.avgDaily7}/hari",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.width(7.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(14.dp)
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
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 26.dp).animateContentSize()) {
        LiquidGlass(
            modifier = Modifier.fillMaxWidth(),
            radius = 20.dp,
            tint = 0.10f
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Cari surah, arti, atau nomor", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) },
                leadingIcon = { Icon(painter = painterResource(R.drawable.ic_search), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    androidx.compose.animation.AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(painter = painterResource(R.drawable.ic_close), contentDescription = "Hapus pencarian", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = colors.onSurface
                )
            )
        }

        Spacer(Modifier.height(13.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SurahFilter.entries.forEach { item ->
                FilterPill(label = item.label, selected = filter == item, onClick = { onFilterChange(item) })
            }
        }
    }
}
@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (!reduceMotion && pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pill"
    )
    val shape = CircleShape
    val bg = if (selected) colors.onBackground else colors.surface.copy(alpha = 0.45f)
    val fg = if (selected) colors.background else colors.onSurfaceVariant
    val border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant)
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape,
        color = bg,
        contentColor = fg,
        border = border
    ) {
        Text(text = label, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), style = MaterialTheme.typography.labelLarge)
    }
}
@Composable
private fun SectionHeader(count: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 28.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text("Surah", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        Spacer(Modifier.weight(1f))
        Surface(
            shape = CircleShape,
            color = colors.surface.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Text(
                text = "$count / 114",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
@Composable
private fun SurahRow(surah: SurahMeta, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (!reduceMotion && pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "row"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .animateContentSize()
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(43.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface.copy(alpha = 0.55f))
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = surah.number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onBackground
                    )
                }
                Spacer(Modifier.width(15.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = surah.latinName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${surah.translation} · ${surah.ayahCount} ayat",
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
                    Text(text = surah.place, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(start = 80.dp, end = 22.dp), color = colors.outlineVariant)
    }
}
@Composable
private fun SearchSkeleton() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp)
            .height(56.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface.copy(alpha = 0.45f))
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
    )
}

@Composable
private fun SkeletonSurahRow() {
    val colors = MaterialTheme.colorScheme
    val placeholder = colors.surface.copy(alpha = 0.50f)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(43.dp).clip(RoundedCornerShape(14.dp)).background(placeholder))
        Spacer(Modifier.width(15.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.width(150.dp).height(14.dp).clip(RoundedCornerShape(6.dp)).background(placeholder))
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.width(100.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(placeholder.copy(alpha = 0.35f)))
        }
        Box(modifier = Modifier.width(64.dp).height(26.dp).clip(RoundedCornerShape(8.dp)).background(placeholder))
    }
}
@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            Surface(modifier = Modifier.fillMaxSize(), shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.dp, colors.outline)) {}
            Text(text = "!", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        }
        Spacer(Modifier.height(20.dp))
        Text(text = "Konten gagal dimuat", style = MaterialTheme.typography.titleLarge, color = colors.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text = message, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Button(onClick = onRetry, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = colors.onBackground, contentColor = colors.background)) {
            Text("Coba lagi", modifier = Modifier.padding(horizontal = 10.dp))
        }
    }
}

@Composable
private fun EmptyState(query: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "Surah tidak ditemukan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (query.isBlank()) "Coba ubah filter." else "Tidak ada hasil untuk \"$query\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
