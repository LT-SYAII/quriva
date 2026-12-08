package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quriva.app.R
import com.quriva.app.data.QariCollection
import com.quriva.app.data.QuranApi
import com.quriva.app.data.Recitation
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.data.isUsableQariPhoto
import com.quriva.app.data.quranComReciterId
import com.quriva.app.model.SurahMeta
import com.quriva.app.ui.QariDetailViewModel
import com.quriva.app.ui.QariDetailViewModelFactory
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.pressScale
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.theme.fade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * One qari, every published edition, and the full 114-surah index. Surah rows
 * resolve the provider audio URL lazily; availability is shown honestly per
 * edition instead of pretending every qari recorded every surah.
 */
@Composable
fun QariDetailScreen(
    qariId: String,
    audioPlayer: SurahAudioPlayer,
    onBack: () -> Unit,
    onOpenPlayer: (surah: Int) -> Unit,
    onOpenSurah: (surah: Int, ayah: Int) -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: QariDetailViewModel = viewModel(
        key = "qari-detail-" + qariId,
        factory = QariDetailViewModelFactory(application, qariId, LocalAppText.current.english)
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val uriHandler = LocalUriHandler.current
    val collection = state.qari

    var selectedEditionId by rememberSaveable(qariId) { mutableStateOf<String?>(null) }
    var startingSurah by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val recitation = remember(collection, selectedEditionId) {
        collection?.recitations?.firstOrNull { it.id == selectedEditionId }
            ?: collection?.preferredRecitation
    }
    val firstPlayableSurah = remember(state.surahs, recitation) {
        state.surahs.firstOrNull { recitation?.availability?.contains(it.number) == true }
    }

    fun playSurah(surah: SurahMeta) {
        if (startingSurah != null) return
        val edition = recitation ?: return
        val qari = collection ?: return
        val asset = edition.audioAsset(surah.number) ?: return
        startingSurah = surah.number
        scope.launch {
            try {
                // Prefer the Quran.com file when it publishes timings for this
                // exact edition, so the player can highlight ayat in sync.
                val quranComId = qari.quranComReciterId(edition)
                val chapter = if (quranComId != null) {
                    try {
                        QuranApi.chapterAudio(quranComId, surah.number)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        null
                    }
                } else {
                    null
                }
                audioPlayer.playChapterUrl(
                    surahNumber = surah.number,
                    surahName = surah.latinName,
                    reciterId = qari.playbackReciterId,
                    reciterName = qari.qari.name,
                    url = chapter?.url ?: asset.url,
                    source = if (chapter != null) "quran.com" else edition.provenance.providerId,
                    editionId = edition.id,
                    timings = chapter?.timings.orEmpty()
                )
                onOpenPlayer(surah.number)
            } finally {
                startingSurah = null
            }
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
                title = collection?.qari?.name ?: text.s("Qari", "Reciter"),
                subtitle = if (isUsableQariPhoto(collection?.qari?.portraitUrl)) {
                    text.s("Foto asli dari Way2Quran", "Original photo from Way2Quran")
                } else {
                    text.s("Profil qari dari Way2Quran", "Reciter profile from Way2Quran")
                },
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = LocalDockPadding.current
                )
            ) {
                item(key = "hero") {
                    if (collection == null) {
                        QariHeroSkeleton(loading = state.loading)
                    } else {
                        QariHero(
                            collection = collection,
                            recitation = recitation,
                            onOpenProfile = {
                                uriHandler.openUri(
                                    collection.qari.providerProfileUrl
                                        ?: "https://way2quran.com"
                                )
                            },
                            onPlay = { firstPlayableSurah?.let(::playSurah) },
                            playEnabled = firstPlayableSurah != null
                        )
                    }
                }

                val error = state.error
                if (error != null && collection == null) {
                    item(key = "error") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surfaceVariant,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = localizeErrorMessage(error, text.english) ?: error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    onClick = { viewModel.loadDetail(force = true) },
                                    shape = CircleShape,
                                    color = colors.onBackground
                                ) {
                                    Text(
                                        text = text.s("Coba lagi", "Try again"),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.background
                                    )
                                }
                            }
                        }
                    }
                }

                if (collection != null && collection.recitations.isNotEmpty()) {
                    item(key = "editions") {
                        EditionSection(
                            collection = collection,
                            selected = recitation,
                            onSelect = { selectedEditionId = it.id }
                        )
                    }
                }

                item(key = "surah-header") {
                    SurahHeader(
                        recitation = recitation,
                        loading = state.loading
                    )
                }

                if (state.surahs.isEmpty()) {
                    item(key = "surah-empty") {
                        Text(
                            text = if (state.loading) text.s("Memuat indeks surah…", "Loading surah index…") else text.s("Indeks surah belum termuat.", "The surah index is not loaded."),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                        if (!state.loading) {
                            Surface(
                                onClick = { viewModel.loadSurahs() },
                                shape = CircleShape,
                                color = colors.surfaceVariant,
                                border = BorderStroke(1.dp, colors.outlineVariant)
                            ) {
                                Text(
                                    text = text.s("Muat ulang surah", "Reload surahs"),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onBackground
                                )
                            }
                        }
                    }
                } else {
                    items(items = state.surahs, key = { it.number }) { surah ->
                        val available = recitation?.availability?.contains(surah.number) == true
                        val isCurrent = collection != null &&
                            audioPlayer.activeReciterId == collection.playbackReciterId &&
                            audioPlayer.activeSurahNumber == surah.number
                        SurahPlayRow(
                            surah = surah,
                            available = available,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && audioPlayer.isPlaying,
                            onPlay = {
                                if (isCurrent) {
                                    if (!audioPlayer.isPlaying) audioPlayer.toggle()
                                    onOpenPlayer(surah.number)
                                } else {
                                    playSurah(surah)
                                }
                            },
                            onToggle = {
                                if (isCurrent) audioPlayer.toggle() else playSurah(surah)
                            },
                            onOpenText = { onOpenSurah(surah.number, 1) }
                        )
                    }
                }

                item(key = "credit") {
                    val providerName = recitation?.provenance?.providerName ?: "Way2Quran"
                    val photoCredit = if (isUsableQariPhoto(collection?.qari?.portraitUrl)) {
                        text.s("Foto & metadata qari: Way2Quran.", "Reciter photo & metadata: Way2Quran.")
                    } else {
                        text.s("Metadata qari: Way2Quran.", "Reciter metadata: Way2Quran.")
                    }
                    Text(
                        text = photoCredit + text.s(" Audio: ", " Audio: ") + providerName + ".",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
                    )
                    Text(
                        text = text.s("Ketuk untuk membuka Way2Quran", "Tap to open Way2Quran"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                uriHandler.openUri(
                                    collection?.qari?.providerProfileUrl ?: "https://way2quran.com"
                                )
                            }
                            .padding(vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QariHero(
    collection: QariCollection,
    recitation: Recitation?,
    onOpenProfile: () -> Unit,
    onPlay: () -> Unit,
    playEnabled: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val flag = countryFlag(collection.qari.countryCode)
    val country = countryLabel(collection.qari.countryCode, text.english)
    val coverage = recitation?.surahCount ?: 0
    val hasPhoto = isUsableQariPhoto(collection.qari.portraitUrl)

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            QariPortrait(
                name = collection.qari.name,
                portraitUrl = collection.qari.portraitUrl,
                modifier = Modifier.background(colors.surfaceVariant, RoundedCornerShape(32.dp)).padding(8.dp),
                size = 88.dp,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = collection.qari.name,
                    style = DisplaySerifStyle.copy(fontSize = 26.sp, lineHeight = 32.sp),
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                collection.qari.arabicName?.let { arabic ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = arabic,
                        fontFamily = ArabicFontFamily,
                        fontSize = 20.sp,
                        lineHeight = 30.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                val meta = buildList {
                    if (flag != null) add(flag)
                    if (country != null) add(country)
                    add(
                        text.s(
                            "${collection.recitations.size} edisi",
                            "${collection.recitations.size} editions"
                        )
                    )
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                if (!hasPhoto) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = text.s("Belum ada foto asli di Way2Quran.", "No original photo on Way2Quran yet."),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Surface(
            onClick = onOpenProfile,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = text.s("Profil di Way2Quran", "Profile on Way2Quran"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                    Text(
                        text = if (hasPhoto) {
                            text.s("Sumber foto dan data qari ini", "Source of this reciter's photo and data")
                        } else {
                            text.s("Sumber data qari ini", "Source of this reciter's data")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        val playPress = remember { MutableInteractionSource() }
        Surface(
            onClick = onPlay,
            enabled = playEnabled,
            interactionSource = playPress,
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = if (playEnabled) colors.onBackground else colors.surfaceVariant,
            contentColor = if (playEnabled) colors.background else colors.onSurfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    tint = if (playEnabled) colors.background else colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp).pressScale(playPress, 0.84f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text.s("Putar tilawah", "Play recitation"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (playEnabled) colors.background else colors.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = if (coverage > 0) {
                text.s(
                    "Edisi terpilih menyediakan $coverage dari 114 surah.",
                    "The selected edition covers $coverage of 114 surahs."
                )
            } else {
                text.s("Belum ada edisi audio yang dapat diputar.", "No playable audio edition yet.")
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun QariHeroSkeleton(loading: Boolean) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(colors.surfaceVariant)
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (loading) text.s("Memuat profil qari…", "Loading reciter profile…") else text.s("Profil qari tidak ditemukan.", "Reciter profile not found."),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditionSection(
    collection: QariCollection,
    selected: Recitation?,
    onSelect: (Recitation) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Text(
            text = text.s("EDISI TILAWAH", "RECITATION EDITIONS"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            collection.recitations.forEach { recitation ->
                val isSelected = recitation.id == selected?.id
                Surface(
                    onClick = { onSelect(recitation) },
                    shape = CircleShape,
                    color = if (isSelected) colors.onBackground else colors.surfaceVariant,
                    contentColor = if (isSelected) colors.background else colors.onSurfaceVariant,
                    border = if (isSelected) null else BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)) {
                        Text(
                            text = recitation.riwayah.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = recitation.style.displayLabel(text.english) + " · " + recitation.surahCount + "/114",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) colors.background.copy(alpha = 0.72f) else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahHeader(recitation: Recitation?, loading: Boolean) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(modifier = Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text.s("114 Surah", "114 Surahs"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground
                )
                Text(
                    text = if (loading) text.s("Memuat edisi audio…", "Loading audio editions…") else text.s("Ketuk surah untuk membuka pemutar.", "Tap a surah to open the player."),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            val coverage = recitation?.surahCount ?: 0
            Surface(
                shape = CircleShape,
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Text(
                    text = coverage.toString() + " / 114",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        if (recitation != null && recitation.surahCount in 1 until 114) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { (recitation.surahCount / 114f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = colors.onBackground,
                trackColor = colors.onBackground.fade(0.12f)
            )
        }
    }
}

@Composable
private fun SurahPlayRow(
    surah: SurahMeta,
    available: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggle: () -> Unit,
    onOpenText: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Surface(
        onClick = { if (available) onPlay() },
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (isCurrent) colors.surfaceVariant else colors.surface,
        border = BorderStroke(
            1.dp,
            if (isCurrent) colors.onBackground.fade(0.28f) else colors.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent) colors.onBackground else colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = surah.number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isCurrent -> colors.background
                        available -> colors.onBackground
                        else -> colors.onSurfaceVariant.fade(0.5f)
                    }
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = surah.latinName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (available) colors.onBackground else colors.onSurfaceVariant.fade(0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isCurrent) {
                        if (isPlaying) text.s("Sedang diputar", "Now playing") else text.s("Dijeda", "Paused")
                    } else {
                        surah.translation + " · " + text.s("${surah.ayahCount} ayat", "${surah.ayahCount} verses") +
                            if (available) "" else text.s(" · belum tersedia", " · unavailable")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCurrent) colors.onBackground else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            if (available) {
                Surface(
                    onClick = onToggle,
                    shape = CircleShape,
                    color = colors.onBackground
                ) {
                    Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                            ),
                            contentDescription = if (isPlaying) {
                                text.s("Jeda ${surah.latinName}", "Pause ${surah.latinName}")
                            } else {
                                text.s("Putar ${surah.latinName}", "Play ${surah.latinName}")
                            },
                            tint = colors.background,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.width(2.dp))
            }
            Surface(
                onClick = onOpenText,
                shape = CircleShape,
                color = Color.Transparent
            ) {
                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_book_open),
                        contentDescription = text.s("Buka bacaan ${surah.latinName}", "Open reading for ${surah.latinName}"),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
