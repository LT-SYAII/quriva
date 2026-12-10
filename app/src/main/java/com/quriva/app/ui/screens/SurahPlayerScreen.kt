package com.quriva.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.ChapterAudio
import com.quriva.app.data.PlayerScenery
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.data.QariCollection
import com.quriva.app.data.QuranApi
import com.quriva.app.data.QuranRepository
import com.quriva.app.data.Recitation
import com.quriva.app.data.Reciters
import com.quriva.app.data.RepeatMode
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.data.Translations
import com.quriva.app.data.formatDuration
import com.quriva.app.data.isUsableQariPhoto
import com.quriva.app.data.quranComReciterId
import com.quriva.app.model.Ayah
import com.quriva.app.model.SurahDetail
import com.quriva.app.ui.AppText
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.LocalReduceMotion
import com.quriva.app.ui.PaneSwitch
import com.quriva.app.ui.SectionVisibility
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.pressScale
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.parseTajweed
import com.quriva.app.ui.resolveEnglishUi
import com.quriva.app.ui.components.ActionIcon
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.LocalReduceTransparency
import com.quriva.app.ui.components.PageIconButton
import com.quriva.app.ui.components.PlaybackBars
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.DisplayFontFamily
import com.quriva.app.ui.theme.fade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * One screen for listening and reading. The qari is the artist, the surah is
 * the track, and the ayat are the lyrics. When the provider publishes verse
 * timings, the active ayah follows the audio position; otherwise the lyrics
 * stay readable without pretending to know the exact verse.
 */
@Composable
fun SurahPlayerScreen(
    requestedSurah: Int,
    requestedAyah: Int,
    prefs: AppPreferences,
    audioPlayer: SurahAudioPlayer,
    onBack: () -> Unit,
    onOpenQari: (String) -> Unit
) {
    val appText = remember(prefs.uiLanguage) {
        AppText(resolveEnglishUi(prefs.uiLanguage))
    }
    val colors = MaterialTheme.colorScheme
    val onPhoto = prefs.playerScenery != PlayerScenery.ORIGINAL && !LocalReduceTransparency.current
    // Keep small captions readable even when they scroll across the brightest part of a photo.
    val playerColors = remember(colors, onPhoto) {
        if (onPhoto) colors.copy(onSurfaceVariant = lerp(colors.onSurfaceVariant, colors.onSurface, 0.65f)) else colors
    }
    CompositionLocalProvider(LocalAppText provides appText) {
        MaterialTheme(colorScheme = playerColors) {
            SurahPlayerContent(
                requestedSurah = requestedSurah,
                requestedAyah = requestedAyah,
                prefs = prefs,
                audioPlayer = audioPlayer,
                onBack = onBack,
                onOpenQari = onOpenQari
            )
        }
    }
}

@Composable
private fun SurahPlayerContent(
    requestedSurah: Int,
    requestedAyah: Int,
    prefs: AppPreferences,
    audioPlayer: SurahAudioPlayer,
    onBack: () -> Unit,
    onOpenQari: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val catalog by QariCatalogStore.state.collectAsStateWithLifecycle()

    val requested = requestedSurah.takeIf { it in 1..114 }
    val activeSurah = audioPlayer.activeSurahNumber.takeIf { it in 1..114 }
    var viewSurah by rememberSaveable(requested) { mutableIntStateOf(requested ?: activeSurah ?: 0) }
    val displayNumber = viewSurah.takeIf { it in 1..114 } ?: activeSurah ?: 0
    val listState = key(displayNumber) { rememberLazyListState() }
    val surahs = remember { QuranRepository.getSurahs(context) }
    val surahMeta = remember(displayNumber, surahs) {
        surahs.firstOrNull { it.number == displayNumber }
    }

    // A bookmark opens its own surah; an open player follows the queue when a recording ends.
    var lastActiveSurah by remember(requested) { mutableStateOf<Int?>(null) }
    LaunchedEffect(requested, activeSurah) {
        if (activeSurah == null) return@LaunchedEffect
        if (viewSurah == lastActiveSurah || viewSurah == 0) {
            viewSurah = activeSurah
        } else if (lastActiveSurah == null && viewSurah != activeSurah && audioPlayer.isPlaying) {
            audioPlayer.pause()
        }
        lastActiveSurah = activeSurah
    }

    var detail by remember(displayNumber) { mutableStateOf<SurahDetail?>(null) }
    var detailLoading by remember(displayNumber) { mutableStateOf(false) }
    LaunchedEffect(displayNumber) {
        detail = null
        if (displayNumber in 1..114) {
            detailLoading = true
            detail = withContext(Dispatchers.IO) {
                runCatching { QuranRepository.getSurah(context, displayNumber) }.getOrNull()
            }
            detailLoading = false
        }
    }

    var translationMap by remember(displayNumber) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var translationLoading by remember(displayNumber) { mutableStateOf(false) }
    var translationError by remember(displayNumber) { mutableStateOf<String?>(null) }
    LaunchedEffect(displayNumber, prefs.translationId) {
        translationMap = emptyMap()
        translationError = null
        if (displayNumber !in 1..114 || prefs.translationId == 33) return@LaunchedEffect
        translationLoading = true
        try {
            val fetched = QuranApi.translationForSurah(prefs.translationId, displayNumber)
            translationMap = fetched.associate { it.verseKey to it.text }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            translationError = QuranApi.friendlyNetworkError(t, text.english)
        } finally {
            translationLoading = false
        }
    }

    var tajweedMap by remember(displayNumber) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(displayNumber, prefs.showTajweed) {
        tajweedMap = emptyMap()
        if (!prefs.showTajweed || displayNumber !in 1..114) return@LaunchedEffect
        try {
            tajweedMap = QuranApi.tajweedForSurah(displayNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            tajweedMap = emptyMap()
        }
    }

    val collection = catalog?.findByPlaybackId(audioPlayer.activeReciterId)
        ?: catalog?.findByLegacyReciterId(audioPlayer.activeReciterId)
    // Pick the edition that can actually play this surah. Mapped Hafs qaris
    // fall back to the Quran.com chapter file, which carries timings.
    val catalogRecitation = remember(collection, displayNumber, audioPlayer.activeEditionId) {
        val current = collection ?: return@remember null
        current.recitations.firstOrNull {
            it.id == audioPlayer.activeEditionId &&
                (current.quranComReciterId(it) != null || it.audioAsset(displayNumber) != null)
        } ?: current.recitations.firstOrNull {
            it.availability.contains(displayNumber) &&
                (current.quranComReciterId(it) != null || it.audioAsset(displayNumber) != null)
        } ?: current.preferredRecitation?.takeIf { current.quranComReciterId(it) != null }
    }
    val playbackCollection = if (catalogRecitation != null) collection else null
    val fallbackReciter = Reciters.byId(prefs.reciterId)
    val qariName = if (playbackCollection != null) {
        playbackCollection.qari.name
    } else {
        audioPlayer.activeReciterName?.takeIf { activeSurah == displayNumber }
            ?: fallbackReciter.name
    }
    val qariCollection = playbackCollection

    val isPlayingThisSurah = activeSurah == displayNumber
    val playedAyah = if (isPlayingThisSurah && audioPlayer.activeAyahNumber > 0) {
        audioPlayer.activeAyahNumber
    } else {
        0
    }
    // Tapping a verse should show it immediately, even before the seek lands.
    var selectedAyah by remember(displayNumber) { mutableIntStateOf(0) }
    LaunchedEffect(playedAyah) {
        if (playedAyah > 0) selectedAyah = 0
    }
    val activeAyah = when {
        selectedAyah > 0 -> selectedAyah
        playedAyah > 0 -> playedAyah
        requested != null && requested == displayNumber && requestedAyah > 0 -> requestedAyah
        else -> 0
    }
    val canPlayAnySurah = catalogRecitation != null &&
        collection?.quranComReciterId(catalogRecitation) != null
    val availableNumbers = remember(catalogRecitation, canPlayAnySurah) {
        if (canPlayAnySurah) (1..114).toList()
        else catalogRecitation?.availability?.surahNumbers?.sorted().orEmpty()
    }
    val currentIndex = availableNumbers.indexOf(displayNumber)
    val previousNumber = when {
        currentIndex > 0 -> availableNumbers[currentIndex - 1]
        availableNumbers.isEmpty() && displayNumber > 1 -> displayNumber - 1
        else -> null
    }
    val nextNumber = when {
        currentIndex >= 0 && currentIndex < availableNumbers.lastIndex ->
            availableNumbers[currentIndex + 1]
        availableNumbers.isEmpty() && displayNumber in 1..113 -> displayNumber + 1
        else -> null
    }
    val repeatOn = audioPlayer.repeatMode == RepeatMode.SURAH
    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
    val speedIndex = speeds.indexOfFirst { abs(it - audioPlayer.playbackSpeed) < 0.01f }
        .coerceAtLeast(0)

    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var followLyrics by rememberSaveable { mutableStateOf(true) }
    var showOptions by rememberSaveable { mutableStateOf(false) }
    var noteAyah by rememberSaveable(displayNumber) { mutableStateOf<Int?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var section by rememberSaveable(displayNumber) {
        mutableIntStateOf(
            if (requestedAyah > 0 ||
                (activeSurah == displayNumber && audioPlayer.isPlaying)
            ) {
                1
            } else {
                0
            }
        )
    }
    var sectionPicked by rememberSaveable(displayNumber) { mutableStateOf(false) }
    var lyricsPositioned by remember(displayNumber) { mutableStateOf(false) }

    LaunchedEffect(requested, requestedAyah, displayNumber) {
        if (requested != null && requested == displayNumber && requestedAyah > 0) {
            section = 1
            selectedAyah = requestedAyah
        }
    }
    LaunchedEffect(isPlayingThisSurah, audioPlayer.isPlaying) {
        if (isPlayingThisSurah && audioPlayer.isPlaying && !sectionPicked) {
            section = 1
        }
    }

    LaunchedEffect(audioPlayer.isPlaying, displayNumber) {
        while (audioPlayer.isPlaying && audioPlayer.activeSurahNumber == displayNumber) {
            audioPlayer.syncPosition()
            delay(300)
        }
    }

    LaunchedEffect(activeAyah, followLyrics, detail?.ayahs?.size, section, reduceMotion) {
        val index = detail?.ayahs?.indexOfFirst { it.numberInSurah == activeAyah } ?: -1
        if (section == 1 && index >= 0 && followLyrics) {
            // Wait for the lyrics viewport to be measured so the active ayah
            // can be placed around the middle instead of at the very top.
            snapshotFlow { listState.layoutInfo.viewportSize.height }
                .first { it > 0 }
            val viewport = listState.layoutInfo.viewportSize.height
            if (lyricsPositioned && !reduceMotion) {
                listState.animateScrollToItem(index, scrollOffset = -(viewport / 3))
            } else {
                // Deep links and bookmarks can land hundreds of ayat away.
                // Jump once, then animate for normal playback movement.
                listState.scrollToItem(index, scrollOffset = -(viewport / 3))
                lyricsPositioned = true
            }
        }
    }

    // Save from a settled verses viewport, after the initial jump to a bookmark or deep link.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, section, detail, activeAyah, followLyrics) {
        val chapter = detail ?: return@LaunchedEffect
        if (section != 1) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                val layout = listState.layoutInfo
                val items = layout.visibleItemsInfo
                if (listState.isScrollInProgress || layout.totalItemsCount != chapter.ayahs.size ||
                    (followLyrics && activeAyah > 0 && !lyricsPositioned)) return@snapshotFlow null
                val focus = layout.viewportStartOffset + layout.viewportSize.height / 3
                if (followLyrics && items.any { it.key == activeAyah }) activeAyah
                else items.firstOrNull { it.offset + it.size > focus }?.key as? Int
            }.filterNotNull().collect { ayah ->
                prefs.saveLastRead(displayNumber, chapter.meta.latinName, ayah, chapter.ayahs.size)
            }
        }
    }

    fun startChapter(
        number: Int,
        startAyah: Int,
        url: String,
        reciterId: Int,
        reciterName: String,
        source: String,
        editionId: String?,
        timings: List<com.quriva.app.data.AyahTiming>
    ) {
        val meta = surahs.firstOrNull { it.number == number } ?: return
        val startMs = timings.firstOrNull { it.ayahNumber == startAyah }?.startMs ?: 0L
        audioPlayer.playChapterUrl(
            surahNumber = number,
            surahName = meta.latinName,
            reciterId = reciterId,
            reciterName = reciterName,
            url = url,
            startPositionMs = startMs,
            source = source,
            editionId = editionId,
            timings = timings
        )
    }

    fun play(number: Int, startAyah: Int) {
        if (number !in 1..114) return
        val meta = surahs.firstOrNull { it.number == number } ?: return
        viewSurah = number
        playbackError = null
        scope.launch {
            try {
                val chapter: ChapterAudio?
                val assetUrl: String?
                val source: String
                val editionId: String?
                val reciterId: Int
                val reciterName: String
                if (playbackCollection != null && catalogRecitation != null) {
                    val asset = catalogRecitation.audioAsset(number)
                    val quranComId = playbackCollection.quranComReciterId(catalogRecitation)
                    chapter = if (quranComId != null) {
                        try {
                            QuranApi.chapterAudio(quranComId, number)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            null
                        }
                    } else {
                        null
                    }
                    assetUrl = asset?.url
                    source = if (chapter != null) {
                        "quran.com"
                    } else {
                        catalogRecitation.provenance.providerId
                    }
                    editionId = catalogRecitation.id
                    reciterId = playbackCollection.playbackReciterId
                    reciterName = playbackCollection.qari.name
                } else {
                    chapter = null
                    assetUrl = null
                    source = "quran.com"
                    editionId = null
                    reciterId = prefs.reciterId
                    reciterName = fallbackReciter.name
                }

                if (chapter != null) {
                    startChapter(
                        number = number,
                        startAyah = startAyah,
                        url = chapter.url,
                        reciterId = reciterId,
                        reciterName = reciterName,
                        source = source,
                        editionId = editionId,
                        timings = chapter.timings
                    )
                } else if (assetUrl != null) {
                    startChapter(
                        number = number,
                        startAyah = 1,
                        url = assetUrl,
                        reciterId = reciterId,
                        reciterName = reciterName,
                        source = source,
                        editionId = editionId,
                        timings = emptyList()
                    )
                } else if (playbackCollection != null && catalogRecitation != null) {
                    // Never swap to another voice while the header still names
                    // this qari; say the surah is unavailable instead.
                    playbackError = text.s(
                        "Audio surah ini belum tersedia untuk qari ini.",
                        "This surah is not available for this reciter yet."
                    )
                } else {
                    // No catalog edition for this surah: play the default
                    // Quran.com reciter and let the player show that name, so
                    // the audio is never credited to the wrong qari.
                    val quranComChapter = try {
                        QuranApi.chapterAudio(prefs.reciterId, number)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        null
                    }
                    if (quranComChapter != null) {
                        startChapter(
                            number = number,
                            startAyah = startAyah,
                            url = quranComChapter.url,
                            reciterId = prefs.reciterId,
                            reciterName = fallbackReciter.name,
                            source = "quran.com",
                            editionId = null,
                            timings = quranComChapter.timings
                        )
                    } else {
                        val ayahs = QuranApi.ayahAudioList(prefs.reciterId, number)
                        audioPlayer.playSurah(
                            surahNumber = number,
                            surahName = meta.latinName,
                            reciterId = prefs.reciterId,
                            reciterName = fallbackReciter.name,
                            ayahs = ayahs,
                            startAyah = startAyah,
                            source = "quran.com"
                        )
                    }
                }
                scrubFraction = null
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                playbackError = QuranApi.friendlyNetworkError(t, text.english)
            }
        }
    }

    fun togglePlayback() {
        if (isPlayingThisSurah) {
            audioPlayer.toggle()
        } else {
            play(displayNumber, activeAyah.coerceAtLeast(1))
        }
    }

    if (displayNumber !in 1..114) {
        Box(Modifier.fillMaxSize()) {
            PlayerSceneryBackdrop(prefs.playerScenery, reading = false, modifier = Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = text.s("Belum ada surah yang dipilih.", "No surah selected yet."),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = text.s(
                        "Pilih surah dari halaman qari atau indeks Baca.",
                        "Pick a surah from a reciter page or the Quran index."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Surface(onClick = onBack, shape = CircleShape, color = colors.onBackground) {
                    Text(
                        text = text.s("Kembali", "Back"),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.background
                    )
                }
            }
        }
        return
    }

    val duration = if (isPlayingThisSurah) audioPlayer.durationMs else 0L
    val position = if (isPlayingThisSurah) audioPlayer.positionMs else 0L
    val fraction = scrubFraction
        ?: if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val ayahs = detail?.ayahs.orEmpty()
    val translationName = Translations.byId(prefs.translationId).name
    val hasTimings = isPlayingThisSurah &&
        (audioPlayer.ayahTimings.isNotEmpty() || audioPlayer.playlistSize > 1)

    val qariMeta = buildString {
        val riwayah = catalogRecitation?.riwayah?.name
        if (!riwayah.isNullOrBlank()) append(riwayah)
        val country = countryLabel(qariCollection?.qari?.countryCode, text.english)
        if (!country.isNullOrBlank()) {
            if (isNotEmpty()) append(" · ")
            append(countryFlag(qariCollection?.qari?.countryCode) ?: "")
            append(country)
        }
        if (isNotEmpty()) append(" · ")
        append(
            if (activeAyah > 0) {
                text.s("Ayat ", "Verse ") + activeAyah
            } else {
                text.s("Tilawah penuh", "Full recitation")
            }
        )
    }
    val audioProvider = when {
        isPlayingThisSurah && audioPlayer.activeSource == "quran.com" -> "Quran.com"
        catalogRecitation != null -> catalogRecitation.provenance.providerName
        else -> "Quran.com"
    }
    val photoCredit = if (qariCollection != null &&
        isUsableQariPhoto(qariCollection.qari.portraitUrl)
    ) {
        val provider = qariCollection.qari.provenance.providerName
        text.s(" Foto: $provider.", " Photo: $provider.")
    } else {
        ""
    }
    val credit = text.s("Audio: ", "Audio: ") + audioProvider + "." + photoCredit

    Box(Modifier.fillMaxSize()) {
        PlayerSceneryBackdrop(prefs.playerScenery, reading = section == 1, modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            PlayerTopBar(
                surahName = surahMeta?.latinName.orEmpty(),
                isPlaying = isPlayingThisSurah && audioPlayer.isPlaying,
                onBack = onBack,
                onOptions = { showOptions = true }
            )
            PlayerSectionSwitch(
                lyrics = section == 1,
                onSelect = { lyrics ->
                    sectionPicked = true
                    section = if (lyrics) 1 else 0
                },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(8.dp))

            PlayerPaneLayout(section = section, controls = {
                PlayerBottomBar(
                    surahName = surahMeta?.latinName.orEmpty(),
                    qariName = qariName,
                    isPlaying = isPlayingThisSurah && audioPlayer.isPlaying,
                    isBuffering = isPlayingThisSurah && audioPlayer.isBuffering,
                    duration = duration,
                    fraction = fraction,
                    activeAyah = activeAyah,
                    repeatOn = repeatOn,
                    previousNumber = previousNumber,
                    nextNumber = nextNumber,
                    speed = audioPlayer.playbackSpeed,
                    playbackError = playbackError,
                    onScrub = { scrubFraction = it },
                    onScrubFinished = {
                        scrubFraction?.let(audioPlayer::seekToFraction)
                        scrubFraction = null
                    },
                    onTogglePlayback = ::togglePlayback,
                    onPrevious = { previousNumber?.let { play(it, 1) } },
                    onNext = { nextNumber?.let { play(it, 1) } },
                    onToggleRepeat = { audioPlayer.setRepeat(if (repeatOn) RepeatMode.OFF else RepeatMode.SURAH) },
                    onCycleSpeed = { audioPlayer.setSpeed(speeds[(speedIndex + 1) % speeds.size]) }
                )
            }) { visibleSection ->
                if (visibleSection == 0) {
                    PlayerCoverPane(
                        displayNumber = displayNumber,
                        playing = isPlayingThisSurah && audioPlayer.isPlaying,
                        surahName = surahMeta?.latinName.orEmpty(),
                        surahArabic = surahMeta?.nameArabic.orEmpty(),
                        qariName = qariName,
                        qariCollection = qariCollection,
                        qariMeta = qariMeta,
                        credit = credit,
                        onOpenQari = onOpenQari,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    !prefs.showTranslation ->
                                        text.s("Terjemahan disembunyikan", "Translation hidden")
                                    translationLoading ->
                                        text.s("Memuat terjemahan…", "Loading translation…")
                                    else -> text.s("Terjemahan: ", "Translation: ") + translationName
                                },
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                onClick = { followLyrics = !followLyrics },
                                shape = CircleShape,
                                color = if (followLyrics) {
                                    colors.onBackground
                                } else {
                                    colors.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = if (followLyrics) {
                                        text.s("Ikuti", "Following")
                                    } else {
                                        text.s("Bebas", "Free scroll")
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (followLyrics) {
                                        colors.background
                                    } else {
                                        colors.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        val lyricHint = when {
                            translationError != null -> localizeErrorMessage(translationError, text.english)
                            isPlayingThisSurah && !hasTimings -> text.s(
                                "Highlight belum tersedia untuk qari ini.",
                                "Highlight is not available for this reciter yet."
                            )
                            !isPlayingThisSurah -> text.s(
                                "Ketuk ayat untuk memutar dari ayat itu.",
                                "Tap a verse to start from it."
                            )
                            else -> null
                        }
                        if (lyricHint != null) {
                            Text(
                                text = lyricHint,
                                modifier = Modifier.padding(horizontal = 24.dp).padding(top = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (translationError != null) {
                                    colors.error
                                } else {
                                    colors.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (detailLoading) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                                    .height(2.dp),
                                color = colors.onBackground,
                                trackColor = colors.onBackground.fade(0.12f)
                            )
                        }

                        if (ayahs.isEmpty()) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (detailLoading) {
                                        text.s("Menyiapkan ayat…", "Preparing the verses…")
                                    } else {
                                        text.s(
                                            "Ayat belum tersedia untuk surah ini.",
                                            "Verses are not available for this surah yet."
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                val bottomPadding = maxHeight * 0.45f
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = bottomPadding)
                                ) {
                                    items(items = ayahs, key = { it.numberInSurah }) { ayah ->
                                        val translation = if (prefs.showTranslation) {
                                            if (prefs.translationId == 33) {
                                                ayah.translation
                                            } else {
                                                translationMap[
                                                    displayNumber.toString() + ":" +
                                                        ayah.numberInSurah
                                                ]
                                            }
                                        } else {
                                            null
                                        }
                                        val bookmarked = prefs.bookmarks.any {
                                            it.surahNumber == displayNumber &&
                                                it.ayahNumber == ayah.numberInSurah
                                        }
                                        LyricRow(
                                            ayah = ayah,
                                            translation = translation,
                                            active = activeAyah == ayah.numberInSurah,
                                            dimmed = activeAyah > 0,
                                            playing = isPlayingThisSurah &&
                                                audioPlayer.isPlaying &&
                                                playedAyah == ayah.numberInSurah,
                                            showTranslation = prefs.showTranslation,
                                            tajweedMarkup = if (prefs.showTajweed) {
                                                tajweedMap["$displayNumber:${ayah.numberInSurah}"]
                                            } else null,
                                            arabicSize = prefs.arabicSize,
                                            translationSize = prefs.translationSize,
                                            lineSpacing = prefs.arabicLineSpacing,
                                            bookmarked = bookmarked,
                                            onNote = { noteAyah = ayah.numberInSurah },
                                            onBookmark = {
                                                prefs.toggleBookmark(
                                                    surahNumber = displayNumber,
                                                    surahName = surahMeta?.latinName ?: "",
                                                    ayahNumber = ayah.numberInSurah,
                                                    arabic = ayah.arabic,
                                                    translation = translation ?: ayah.translation
                                                )
                                            },
                                            onClick = {
                                                selectedAyah = ayah.numberInSurah
                                                followLyrics = true
                                                if (isPlayingThisSurah) {
                                                    val timing = audioPlayer.ayahTimings
                                                        .firstOrNull {
                                                            it.ayahNumber == ayah.numberInSurah
                                                        }
                                                    if (timing != null) {
                                                        audioPlayer.seekToMs(timing.startMs)
                                                    } else if (audioPlayer.playlistSize > 1) {
                                                        audioPlayer.seekToAyah(ayah.numberInSurah)
                                                    }
                                                } else {
                                                    play(displayNumber, ayah.numberInSurah)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    noteAyah?.let { number ->
        var draft by rememberSaveable(displayNumber, number) { mutableStateOf(prefs.noteFor(displayNumber, number).orEmpty()) }
        AlertDialog(
            onDismissRequest = { noteAyah = null },
            title = { Text(text.s("Catatan · $displayNumber:$number", "Note · $displayNumber:$number")) },
            text = {
                OutlinedTextField(value = draft, onValueChange = { draft = it },
                    label = { Text(text.s("Catatan pribadi", "Personal note")) }, minLines = 2, maxLines = 6)
            },
            confirmButton = {
                TextButton(enabled = draft.isNotBlank(), onClick = {
                    prefs.saveNote(displayNumber, number, surahMeta?.latinName.orEmpty(), draft)
                    noteAyah = null
                }) { Text(text.s("Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { noteAyah = null }) { Text(text.s("Batal", "Cancel")) } }
        )
    }
    if (showOptions) {
        PlayerOptionsSheet(prefs = prefs, onDismiss = { showOptions = false })
    }
}

@Composable
private fun PlayerPaneLayout(section: Int, controls: @Composable () -> Unit, content: @Composable (Int) -> Unit) {
    val pane: @Composable () -> Unit = {
        PaneSwitch(section, Modifier.fillMaxSize(), content)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On a landscape phone the transport would otherwise take up the entire verses viewport.
        if (maxWidth >= 620.dp && maxWidth > maxHeight * 1.6f) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { pane() }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { controls() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) { pane() }
                controls()
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    surahName: String,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onOptions: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageIconButton(R.drawable.ic_chevron_down, text.s("Tutup pemutar", "Close player"), onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isPlaying) {
                    text.s("Sedang diputar", "Now playing")
                } else {
                    text.s("Pemutar surah", "Surah player")
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = surahName,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        PageIconButton(R.drawable.ic_tune, text.s("Pengaturan pemutar", "Player settings"), onOptions)
    }
}

@Composable
private fun PlayerSectionSwitch(
    lyrics: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val labels = listOf(
        false to text.s("Sampul", "Cover"),
        true to text.s("Ayat", "Verses")
    )
    val track = RoundedCornerShape(18.dp)
    val thumb = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        modifier = modifier.widthIn(max = 240.dp).fillMaxWidth().clip(track)
            .background(colors.surfaceVariant).border(1.dp, colors.outlineVariant, track).padding(4.dp)
    ) {
        val tabWidth = maxWidth / 2
        val offset by animateDpAsState(
            targetValue = if (lyrics) tabWidth else 0.dp,
            animationSpec = motionTween(220),
            label = "sectionThumb"
        )
        Box(Modifier.matchParentSize()) {
            Spacer(Modifier.offset { IntOffset(offset.roundToPx(), 0) }.width(tabWidth)
                .fillMaxHeight().background(colors.onSurface, thumb))
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEach { (value, label) ->
                val selected = lyrics == value
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(thumb)
                        .selectable(selected, role = Role.Tab, onClick = { onSelect(value) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) colors.surface else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerCoverPane(
    displayNumber: Int,
    playing: Boolean,
    surahName: String,
    surahArabic: String,
    qariName: String,
    qariCollection: QariCollection?,
    qariMeta: String,
    credit: String,
    onOpenQari: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))
        BoxWithConstraints(
            modifier = Modifier.widthIn(max = 352.dp).fillMaxWidth().padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val mat = (maxWidth * 0.105f).coerceIn(20.dp, 34.dp)
            val artSize = (maxWidth - mat * 2).coerceAtLeast(0.dp)
            val artScale = animateFloatAsState(if (playing) 1f else 0.96f, motionTween(320), label = "coverScale")
            Surface(
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    scaleX = artScale.value
                    scaleY = artScale.value
                },
                shape = RoundedCornerShape(30.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Box(Modifier.padding(mat), contentAlignment = Alignment.Center) {
                    val portrait = qariCollection?.qari?.portraitUrl
                    if (isUsableQariPhoto(portrait)) {
                        QariPortrait(
                            name = qariName, portraitUrl = portrait, size = artSize,
                            shape = RoundedCornerShape(20.dp)
                        )
                    } else {
                        val arabicSize = (artSize.value * 0.19f).coerceIn(24f, 50f)
                        Column(
                            modifier = Modifier.size(artSize).background(colors.surface, RoundedCornerShape(20.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = surahArabic.ifBlank { "۞" },
                                fontFamily = ArabicFontFamily, fontSize = arabicSize.sp,
                                lineHeight = (arabicSize * 1.35f).sp, color = colors.onSurface,
                                textAlign = TextAlign.Center, maxLines = 2
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Surah $displayNumber", style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = surahName.ifBlank { text.s("Tilawah", "Recitation") },
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (surahArabic.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = surahArabic,
                fontFamily = ArabicFontFamily,
                fontSize = 28.sp,
                lineHeight = 38.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = qariName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = qariMeta.ifBlank { credit },
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(20.dp))
        Surface(
            onClick = { if (qariCollection != null) onOpenQari(qariCollection.qari.id) },
            enabled = qariCollection != null,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (qariCollection != null) {
                    QariPortrait(
                        name = qariCollection.qari.name,
                        portraitUrl = qariCollection.qari.portraitUrl,
                        size = 44.dp,
                        shape = CircleShape
                    )
                } else {
                    Surface(shape = CircleShape, color = colors.surface) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_headphones),
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (qariCollection != null) {
                            text.s("Qari", "Reciter")
                        } else {
                            text.s("Qari default", "Default reciter")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = qariCollection?.qari?.name ?: qariName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (qariCollection != null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = text.s("Buka halaman qari", "Open reciter page"),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (qariMeta.isNotBlank() && qariMeta != credit) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = credit,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun PlayerBottomBar(
    surahName: String,
    qariName: String,
    isPlaying: Boolean,
    isBuffering: Boolean,
    duration: Long,
    fraction: Float,
    activeAyah: Int,
    repeatOn: Boolean,
    previousNumber: Int?,
    nextNumber: Int?,
    speed: Float,
    playbackError: String?,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = surahName.ifBlank { text.s("Tilawah", "Recitation") },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(qariName)
                        append(" · ")
                        append(
                            if (activeAyah > 0) {
                                text.s("Ayat ", "Verse ") + activeAyah
                            } else {
                                text.s("Tilawah penuh", "Full recitation")
                            }
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SectionVisibility(isBuffering) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Text(
                        text = text.s("Memuat", "Loading"),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Slider(
            value = fraction,
            onValueChange = onScrub,
            onValueChangeFinished = onScrubFinished,
            enabled = duration > 0L,
            colors = SliderDefaults.colors(
                thumbColor = colors.onSurface,
                activeTrackColor = colors.onSurface,
                inactiveTrackColor = colors.outlineVariant
            )
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatDuration((duration * fraction).toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.CenterStart) {
                Surface(
                    onClick = onCycleSpeed,
                    shape = CircleShape,
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Text(
                        text = formatSpeed(speed),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            SkipButton(R.drawable.ic_skip_previous, text.s("Sebelumnya", "Previous"), previousNumber != null, onPrevious)
            Spacer(Modifier.width(4.dp))
            val playPress = remember { MutableInteractionSource() }
            Surface(
                onClick = onTogglePlayback,
                interactionSource = playPress,
                shape = CircleShape,
                color = colors.onSurface,
                modifier = Modifier.size(64.dp).pressScale(playPress, 0.93f)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ActionIcon(
                        icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        description = if (isPlaying) text.s("Jeda", "Pause") else text.s("Putar", "Play"),
                        tint = colors.surface,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            SkipButton(R.drawable.ic_skip_next, text.s("Berikutnya", "Next"), nextNumber != null, onNext)
            Spacer(Modifier.weight(1f))

            Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.CenterEnd) {
                val repeatPress = remember { MutableInteractionSource() }
                Surface(
                    selected = repeatOn,
                    onClick = onToggleRepeat,
                    interactionSource = repeatPress,
                    shape = CircleShape,
                    color = if (repeatOn) colors.onSurface else colors.surfaceVariant,
                    border = if (repeatOn) null else BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_repeat),
                            contentDescription = if (repeatOn) {
                                text.s("Matikan ulang surah", "Turn off surah repeat")
                            } else {
                                text.s("Ulangi surah", "Repeat surah")
                            },
                            tint = if (repeatOn) colors.surface else colors.onSurface,
                            modifier = Modifier.size(20.dp).pressScale(repeatPress, 0.84f)
                        )
                    }
                }
            }
        }
        playbackError?.let { error ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = localizeErrorMessage(error, text.english) ?: error,
                style = MaterialTheme.typography.labelSmall,
                color = colors.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SkipButton(@DrawableRes icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    IconButton(onClick = onClick, enabled = enabled, interactionSource = interaction) {
        Icon(
            painterResource(icon), description, Modifier.size(28.dp).pressScale(interaction, 0.84f),
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.fade(0.35f)
        )
    }
}

@Composable
private fun LyricRow(
    ayah: Ayah,
    translation: String?,
    active: Boolean,
    dimmed: Boolean,
    playing: Boolean,
    showTranslation: Boolean,
    tajweedMarkup: String?,
    arabicSize: Float,
    translationSize: Float,
    lineSpacing: Float,
    bookmarked: Boolean,
    onNote: () -> Unit,
    onBookmark: () -> Unit,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val arabic = remember(ayah.arabic, tajweedMarkup, colors.onBackground) {
        tajweedMarkup?.let { parseTajweed(it, colors.onBackground) } ?: AnnotatedString(ayah.arabic)
    }
    val contentAlpha by animateFloatAsState(
        targetValue = when {
            active -> 1f
            dimmed -> 0.65f
            else -> 0.88f
        },
        animationSpec = motionTween(180),
        label = "ayahAlpha"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .interactiveClickable(pressedScale = 0.99f, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (active) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNote, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_note), text.s("Catatan ayat", "Verse note"), Modifier.size(18.dp), colors.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playing) {
                        PlaybackBars(colors.onBackground, Modifier.size(13.dp))
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        text = if (playing) {
                            text.s("SEDANG DIBACA · ${ayah.numberInSurah}", "NOW RECITING · ${ayah.numberInSurah}")
                        } else {
                            text.s("AYAT ", "VERSE ") + ayah.numberInSurah
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = colors.onBackground
                    )
                }
                IconButton(
                    onClick = onBookmark,
                    modifier = Modifier.size(48.dp)
                ) {
                    ActionIcon(
                        icon = if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                        description = if (bookmarked) {
                            text.s("Hapus bookmark", "Remove bookmark")
                        } else {
                            text.s("Tandai ayat", "Bookmark verse")
                        },
                        tint = if (bookmarked) colors.onBackground else colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            Spacer(Modifier.height(12.dp))
        }
        Text(
            text = arabic,
            modifier = Modifier.fillMaxWidth(),
            fontFamily = ArabicFontFamily,
            fontSize = arabicSize.sp,
            lineHeight = (arabicSize * lineSpacing).sp,
            textAlign = TextAlign.Center,
            color = colors.onBackground.copy(alpha = contentAlpha)
        )
        SectionVisibility(active && showTranslation && !translation.isNullOrBlank()) {
            Text(
                text = translation.orEmpty(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = translationSize.sp,
                lineHeight = (translationSize * 1.55f).sp,
                textAlign = TextAlign.Center,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerOptionsSheet(
    prefs: AppPreferences,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp)
        ) {
            Text(
                text = text.s("Pengaturan pemutar", "Player settings"),
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = DisplayFontFamily,
                color = colors.onSurface
            )
            Spacer(Modifier.height(16.dp))

            PlayerSceneryPicker(selected = prefs.playerScenery, onSelect = prefs::updatePlayerScenery)
            Spacer(Modifier.height(20.dp))

            Text(
                text = text.s("Bahasa antarmuka", "Interface language"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorialPill(
                    text = "English",
                    selected = prefs.uiLanguage == "en",
                    onClick = { prefs.updateUiLanguage("en") }
                )
                EditorialPill(
                    text = "Indonesia",
                    selected = prefs.uiLanguage == "id",
                    onClick = { prefs.updateUiLanguage("id") }
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = text.s("Terjemahan", "Translation"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Translations.all.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { option ->
                        val selected = prefs.translationId == option.id
                        Surface(
                            onClick = { prefs.updateTranslation(option.id) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) colors.onSurface else colors.surfaceVariant,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = option.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) colors.surface else colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when (option.language) {
                                        "Inggris" -> text.s("Inggris", "English")
                                        "Indonesia (offline)" ->
                                            text.s("Indonesia (offline)", "Indonesian (offline)")
                                        else -> option.language
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        colors.surface.copy(alpha = 0.72f)
                                    } else {
                                        colors.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = text.s("Tampilkan terjemahan", "Show translation"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = text.s(
                            "Sembunyikan untuk mode fokus teks Arab.",
                            "Hide it for an Arabic-only reading mode."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Switch(
                    checked = prefs.showTranslation,
                    onCheckedChange = prefs::updateShowTranslation
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = text.s("Ukuran teks Arab", "Arabic text size"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = prefs.arabicSize.toInt().toString() + " sp",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            Slider(
                value = prefs.arabicSize,
                onValueChange = prefs::updateArabicSize,
                valueRange = 20f..44f,
                steps = 11,
                colors = SliderDefaults.colors(
                    thumbColor = colors.onSurface,
                    activeTrackColor = colors.onSurface,
                    inactiveTrackColor = colors.onSurfaceVariant.fade(0.2f)
                )
            )

            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colors.onSurface
            ) {
                Text(
                    text = text.s("Tutup", "Close"),
                    modifier = Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.surface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun formatSpeed(speed: Float): String {
    val label = if (speed % 1f == 0f) {
        speed.toInt().toString()
    } else {
        speed.toString().trimEnd('0').trimEnd('.')
    }
    return label + "x"
}
