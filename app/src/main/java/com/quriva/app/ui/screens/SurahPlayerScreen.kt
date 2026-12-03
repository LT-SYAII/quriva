package com.quriva.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.ChapterAudio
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
import com.quriva.app.ui.resolveEnglishUi
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.fade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    CompositionLocalProvider(LocalAppText provides appText) {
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
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val catalog by QariCatalogStore.state.collectAsStateWithLifecycle()

    val requested = requestedSurah.takeIf { it in 1..114 }
    val activeSurah = audioPlayer.activeSurahNumber.takeIf { it in 1..114 }
    var viewSurah by rememberSaveable { mutableIntStateOf(requested ?: activeSurah ?: 0) }
    LaunchedEffect(requested) {
        if (requested != null && requested != viewSurah) viewSurah = requested
    }
    val displayNumber = viewSurah.takeIf { it in 1..114 } ?: activeSurah ?: 0
    val surahs = remember { QuranRepository.getSurahs(context) }
    val surahMeta = remember(displayNumber, surahs) {
        surahs.firstOrNull { it.number == displayNumber }
    }

    // Opening a bookmark or search result should focus that surah instead of
    // silently keeping a different surah playing underneath.
    LaunchedEffect(requested, activeSurah) {
        if (requested != null && activeSurah != null &&
            requested != activeSurah && audioPlayer.isPlaying
        ) {
            audioPlayer.pause()
        }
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
            translationError = QuranApi.friendlyNetworkError(t)
        } finally {
            translationLoading = false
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
    val activeAyah = when {
        isPlayingThisSurah && audioPlayer.activeAyahNumber > 0 -> audioPlayer.activeAyahNumber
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
    var playbackError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(audioPlayer.isPlaying, displayNumber) {
        while (audioPlayer.isPlaying && audioPlayer.activeSurahNumber == displayNumber) {
            audioPlayer.syncPosition()
            delay(300)
        }
    }

    LaunchedEffect(activeAyah, followLyrics, detail?.ayahs?.size) {
        val count = detail?.ayahs?.size ?: 0
        if (activeAyah in 1..count && followLyrics && !listState.isScrollInProgress) {
            listState.animateScrollToItem(activeAyah, scrollOffset = -72)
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
                playbackError = QuranApi.friendlyNetworkError(t)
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
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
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

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "header") {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = colors.surfaceVariant
                        ) {
                            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_down),
                                    contentDescription = text.s("Tutup pemutar", "Close player"),
                                    tint = colors.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isPlayingThisSurah && audioPlayer.isPlaying) {
                                    text.s("SEDANG DIPUTAR", "NOW PLAYING")
                                } else {
                                    text.s("LIRIK", "LYRICS")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = surahMeta?.latinName ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant.fade(0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { showOptions = true },
                            shape = CircleShape,
                            color = colors.surfaceVariant
                        ) {
                            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_tune),
                                    contentDescription = text.s("Opsi lirik", "Lyrics options"),
                                    tint = colors.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (qariCollection != null &&
                            isUsableQariPhoto(qariCollection.qari.portraitUrl)
                        ) {
                            QariPortrait(
                                name = qariName,
                                portraitUrl = qariCollection.qari.portraitUrl,
                                size = 230.dp,
                                shape = RoundedCornerShape(30.dp),
                                contentDescription = text.s(
                                    "Foto " + qariName,
                                    "Photo of " + qariName
                                )
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(230.dp),
                                shape = RoundedCornerShape(30.dp),
                                color = colors.surfaceVariant,
                                border = BorderStroke(1.dp, colors.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(18.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = surahMeta?.nameArabic.orEmpty(),
                                        fontFamily = ArabicFontFamily,
                                        fontSize = 48.sp,
                                        lineHeight = 62.sp,
                                        color = colors.onBackground,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = surahMeta?.latinName.orEmpty(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground
                                    )
                                    Text(
                                        text = text.s("Surah ", "Surah ") + displayNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = surahMeta?.latinName ?: text.s("Tilawah", "Recitation"),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!surahMeta?.nameArabic.isNullOrBlank()) {
                        Text(
                            text = surahMeta.nameArabic,
                            fontFamily = ArabicFontFamily,
                            fontSize = 22.sp,
                            lineHeight = 32.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = qariName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            val riwayah = catalogRecitation?.riwayah?.name
                            if (!riwayah.isNullOrBlank()) append(riwayah)
                            val country = countryLabel(qariCollection?.qari?.countryCode)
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
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(20.dp))

                    Slider(
                        value = fraction,
                        onValueChange = { scrubFraction = it },
                        onValueChangeFinished = {
                            scrubFraction?.let(audioPlayer::seekToFraction)
                            scrubFraction = null
                        },
                        enabled = duration > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.onBackground,
                            activeTrackColor = colors.onBackground,
                            inactiveTrackColor = colors.onBackground.fade(0.18f)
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
                            text = if (isPlayingThisSurah && audioPlayer.isBuffering) {
                                text.s("Memuat…", "Loading…")
                            } else {
                                formatDuration(duration)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                audioPlayer.setRepeat(
                                    if (repeatOn) RepeatMode.OFF else RepeatMode.SURAH
                                )
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_repeat),
                                contentDescription = if (repeatOn) {
                                    text.s("Matikan ulang surah", "Turn off surah repeat")
                                } else {
                                    text.s("Ulangi surah", "Repeat surah")
                                },
                                tint = if (repeatOn) colors.onBackground else colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { previousNumber?.let { play(it, 1) } },
                            enabled = previousNumber != null,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_skip_previous),
                                contentDescription = text.s("Sebelumnya", "Previous"),
                                tint = if (previousNumber != null) {
                                    colors.onBackground
                                } else {
                                    colors.onSurfaceVariant.fade(0.35f)
                                },
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Surface(
                            onClick = ::togglePlayback,
                            shape = CircleShape,
                            color = colors.onBackground,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(
                                        if (isPlayingThisSurah && audioPlayer.isPlaying) {
                                            R.drawable.ic_pause
                                        } else {
                                            R.drawable.ic_play
                                        }
                                    ),
                                    contentDescription = if (isPlayingThisSurah && audioPlayer.isPlaying) {
                                        text.s("Jeda", "Pause")
                                    } else {
                                        text.s("Putar", "Play")
                                    },
                                    tint = colors.background,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { nextNumber?.let { play(it, 1) } },
                            enabled = nextNumber != null,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_skip_next),
                                contentDescription = text.s("Berikutnya", "Next"),
                                tint = if (nextNumber != null) {
                                    colors.onBackground
                                } else {
                                    colors.onSurfaceVariant.fade(0.35f)
                                },
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                audioPlayer.setSpeed(speeds[(speedIndex + 1) % speeds.size])
                            },
                            shape = CircleShape,
                            color = colors.surfaceVariant
                        ) {
                            Text(
                                text = formatSpeed(audioPlayer.playbackSpeed),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onBackground
                            )
                        }
                    }

                    playbackError?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.error
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    if (qariCollection != null) {
                        Surface(
                            onClick = { onOpenQari(qariCollection.qari.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QariPortrait(
                                    name = qariCollection.qari.name,
                                    portraitUrl = qariCollection.qari.portraitUrl,
                                    size = 48.dp,
                                    shape = RoundedCornerShape(15.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = text.s("TENTANG QARI", "ABOUT THE RECITER"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.1.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    Text(
                                        text = qariCollection.qari.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            val country = countryLabel(qariCollection.qari.countryCode)
                                            if (!country.isNullOrBlank()) {
                                                append(countryFlag(qariCollection.qari.countryCode) ?: "")
                                                append(country)
                                                append(" · ")
                                            }
                                            append(qariCollection.recitations.size)
                                            append(text.s(" edisi", " editions"))
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_forward),
                                    contentDescription = text.s("Buka halaman qari", "Open reciter page"),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = CircleShape, color = colors.surfaceVariant) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_headphones),
                                        contentDescription = null,
                                        tint = colors.onBackground,
                                        modifier = Modifier.padding(10.dp).size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = text.s("QARI DEFAULT", "DEFAULT RECITER"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.1.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    Text(
                                        text = fallbackReciter.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = text.s(
                                            "Pilih qari dari direktori untuk mengganti.",
                                            "Pick a reciter from the directory to change."
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = text.s("Lirik ayat", "Verses"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = { followLyrics = !followLyrics },
                            shape = CircleShape,
                            color = if (followLyrics) colors.onBackground else colors.surfaceVariant
                        ) {
                            Text(
                                text = if (followLyrics) {
                                    text.s("Ikuti lirik", "Following")
                                } else {
                                    text.s("Lirik bebas", "Free scroll")
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (followLyrics) colors.background else colors.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = text.s(
                            "Ketuk ayat untuk melompat. Terjemahan: ",
                            "Tap a verse to jump. Translation: "
                        ) + translationName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    if (translationLoading) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            color = colors.onBackground,
                            trackColor = colors.onBackground.fade(0.12f)
                        )
                    }
                    translationError?.let { error ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.error
                        )
                    }
                    if (isPlayingThisSurah && !hasTimings) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = text.s(
                                "Highlight belum tersedia untuk qari ini.",
                                "Highlight is not available for this reciter yet."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    } else if (!isPlayingThisSurah) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = text.s(
                                "Tekan putar untuk mengikuti highlight ayat.",
                                "Press play to follow the verse highlight."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (detailLoading) {
                item(key = "loading") {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                            .height(2.dp),
                        color = colors.onBackground,
                        trackColor = colors.onBackground.fade(0.12f)
                    )
                }
            }

            items(items = ayahs, key = { it.numberInSurah }) { ayah ->
                val translation = if (prefs.showTranslation) {
                    if (prefs.translationId == 33) {
                        ayah.translation
                    } else {
                        translationMap[displayNumber.toString() + ":" + ayah.numberInSurah]
                    }
                } else {
                    null
                }
                val bookmarked = prefs.bookmarks.any {
                    it.surahNumber == displayNumber && it.ayahNumber == ayah.numberInSurah
                }
                LyricRow(
                    ayah = ayah,
                    translation = translation,
                    active = activeAyah == ayah.numberInSurah,
                    playing = isPlayingThisSurah && audioPlayer.isPlaying,
                    showTranslation = prefs.showTranslation,
                    arabicSize = prefs.arabicSize,
                    translationSize = prefs.translationSize,
                    lineSpacing = prefs.arabicLineSpacing,
                    bookmarked = bookmarked,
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
                        if (isPlayingThisSurah) {
                            val timing = audioPlayer.ayahTimings
                                .firstOrNull { it.ayahNumber == ayah.numberInSurah }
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

            item(key = "footer") {
                val provider = when {
                    isPlayingThisSurah && audioPlayer.ayahTimings.isNotEmpty() -> "Quran.com"
                    isPlayingThisSurah && catalogRecitation != null ->
                        catalogRecitation.provenance.providerName
                    else -> "Quran.com"
                }
                val photoCredit = if (qariCollection != null &&
                    isUsableQariPhoto(qariCollection.qari.portraitUrl)
                ) {
                    text.s(" Foto: Way2Quran.", " Photo: Way2Quran.")
                } else {
                    ""
                }
                Text(
                    text = text.s("Audio: ", "Audio: ") + provider + "." + photoCredit,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)
                )
            }
        }
    }

    if (showOptions) {
        PlayerOptionsSheet(prefs = prefs, onDismiss = { showOptions = false })
    }
}

@Composable
private fun LyricRow(
    ayah: Ayah,
    translation: String?,
    active: Boolean,
    playing: Boolean,
    showTranslation: Boolean,
    arabicSize: Float,
    translationSize: Float,
    lineSpacing: Float,
    bookmarked: Boolean,
    onBookmark: () -> Unit,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (active) colors.surfaceVariant else Color.Transparent,
        border = if (active) BorderStroke(1.dp, colors.onBackground.fade(0.24f)) else null
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (active) colors.onBackground else colors.surfaceVariant
                ) {
                    Text(
                        text = ayah.numberInSurah.toString(),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) colors.background else colors.onBackground
                    )
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = if (active && playing) {
                        text.s("Sedang dibaca", "Now reciting")
                    } else {
                        text.s("Ayat ", "Verse ") + ayah.numberInSurah
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) colors.onBackground else colors.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onBookmark, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(
                            if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
                        ),
                        contentDescription = if (bookmarked) {
                            text.s("Hapus bookmark", "Remove bookmark")
                        } else {
                            text.s("Tandai ayat", "Bookmark verse")
                        },
                        tint = if (bookmarked) colors.onBackground else colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = ayah.arabic,
                modifier = Modifier.fillMaxWidth(),
                fontFamily = ArabicFontFamily,
                fontSize = arabicSize.sp,
                lineHeight = (arabicSize * lineSpacing).sp,
                textAlign = TextAlign.End,
                color = colors.onBackground
            )
            if (showTranslation && !translation.isNullOrBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    text = translation,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = translationSize.sp,
                    lineHeight = (translationSize * 1.55f).sp,
                    color = colors.onSurfaceVariant
                )
            }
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
                text = text.s("Opsi lirik", "Lyrics options"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(16.dp))

            Text(
                text = text.s("Bahasa antarmuka", "Interface language"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguagePill(
                    label = text.s("Sistem", "System"),
                    selected = prefs.uiLanguage == "system",
                    onClick = { prefs.updateUiLanguage("system") }
                )
                LanguagePill(
                    label = "English",
                    selected = prefs.uiLanguage == "en",
                    onClick = { prefs.updateUiLanguage("en") }
                )
                LanguagePill(
                    label = "Indonesia",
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

@Composable
private fun LanguagePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) colors.onSurface else colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.surface else colors.onSurface
        )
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