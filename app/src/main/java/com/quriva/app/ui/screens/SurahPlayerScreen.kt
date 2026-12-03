package com.quriva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.data.RepeatMode
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.data.isUsableQariPhoto
import com.quriva.app.data.formatDuration
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.fade
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Spotify-style now-playing screen. The qari is the artist, the surah is the
 * track. Playback state comes from the shared [SurahAudioPlayer], so the mini
 * player and this screen never drift apart.
 */
@Composable
fun SurahPlayerScreen(
    audioPlayer: SurahAudioPlayer,
    onBack: () -> Unit,
    onOpenQari: (String) -> Unit,
    onOpenReader: (surah: Int, ayah: Int) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val catalog by QariCatalogStore.state.collectAsStateWithLifecycle()
    val collection = catalog?.findByPlaybackId(audioPlayer.activeReciterId)
        ?: catalog?.findByLegacyReciterId(audioPlayer.activeReciterId)
    val recitation = remember(collection, audioPlayer.activeEditionId, audioPlayer.activeSurahNumber) {
        collection?.recitations?.firstOrNull { it.id == audioPlayer.activeEditionId }
            ?: collection?.recitations?.firstOrNull {
                it.availability.contains(audioPlayer.activeSurahNumber)
            }
            ?: collection?.preferredRecitation
    }
    val surahs = remember { com.quriva.app.data.QuranRepository.getSurahs(context) }
    val surah = surahs.firstOrNull { it.number == audioPlayer.activeSurahNumber }
    val qariName = collection?.qari?.name
        ?: audioPlayer.activeReciterName
        ?: "Quriva"

    var scrubFraction by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(audioPlayer.isPlaying, audioPlayer.activeSurahNumber, audioPlayer.activeAyahNumber) {
        while (audioPlayer.isPlaying) {
            audioPlayer.syncPosition()
            delay(500)
        }
    }

    if (audioPlayer.activeSurahNumber !in 1..114) {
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
                    text = "Belum ada tilawah yang diputar.",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Pilih surah dari halaman qari untuk mulai mendengarkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Surface(onClick = onBack, shape = CircleShape, color = colors.onBackground) {
                    Text(
                        text = "Kembali",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.background
                    )
                }
            }
        }
        return
    }

    val duration = audioPlayer.durationMs
    val position = audioPlayer.positionMs
    val fraction = scrubFraction
        ?: if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val chapterMode = audioPlayer.activeAyahNumber <= 0
    val availableNumbers = remember(recitation) {
        recitation?.availability?.surahNumbers?.sorted().orEmpty()
    }
    val currentIndex = availableNumbers.indexOf(audioPlayer.activeSurahNumber)
    val previousNumber = availableNumbers.getOrNull(currentIndex - 1)
    val nextNumber = availableNumbers.getOrNull(currentIndex + 1)
    val previousEnabled = if (chapterMode) previousNumber != null else audioPlayer.playlistSize > 1
    val nextEnabled = if (chapterMode) nextNumber != null else audioPlayer.playlistSize > 1
    val repeatOn = audioPlayer.repeatMode == RepeatMode.SURAH
    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
    val speedIndex = speeds.indexOfFirst { abs(it - audioPlayer.playbackSpeed) < 0.01f }
        .coerceAtLeast(0)

    fun playSurahNumber(number: Int) {
        val meta = surahs.firstOrNull { it.number == number } ?: return
        val edition = recitation ?: return
        val asset = edition.audioAsset(number) ?: return
        audioPlayer.playChapterUrl(
            surahNumber = number,
            surahName = meta.latinName,
            reciterId = collection?.playbackReciterId ?: audioPlayer.activeReciterId,
            reciterName = collection?.qari?.name ?: qariName,
            url = asset.url,
            source = edition.provenance.providerId,
            editionId = edition.id
        )
        scrubFraction = null
    }

    fun playPrevious() {
        if (chapterMode) {
            previousNumber?.let(::playSurahNumber)
        } else {
            audioPlayer.previous()
        }
    }

    fun playNext() {
        if (chapterMode) {
            nextNumber?.let(::playSurahNumber)
        } else {
            audioPlayer.next()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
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
                            contentDescription = "Tutup pemutar",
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
                        text = "SEDANG DIPUTAR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = if (chapterMode) "Murottal" else "Ayat " + audioPlayer.activeAyahNumber,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.fade(0.7f)
                    )
                }
                Surface(
                    onClick = {
                        onOpenReader(
                            audioPlayer.activeSurahNumber,
                            audioPlayer.activeAyahNumber.coerceAtLeast(1)
                        )
                    },
                    shape = CircleShape,
                    color = colors.surfaceVariant
                ) {
                    Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_book_open),
                            contentDescription = "Buka bacaan",
                            tint = colors.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val artSize = minOf(maxWidth - 40.dp, 340.dp)
                QariPortrait(
                    name = qariName,
                    portraitUrl = collection?.qari?.portraitUrl,
                    size = artSize,
                    shape = RoundedCornerShape(30.dp),
                    contentDescription = "Foto " + qariName
                )
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = surah?.latinName ?: audioPlayer.activeSurahName ?: "Tilawah",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            surah?.let {
                Text(
                    text = it.nameArabic,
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
                    val edition = recitation?.riwayah?.name
                    if (!edition.isNullOrBlank()) append(edition)
                    val country = countryLabel(collection?.qari?.countryCode)
                    if (!country.isNullOrBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(countryFlag(collection?.qari?.countryCode) ?: "")
                        append(country)
                    }
                    if (isNotEmpty()) append(" · ")
                    append(if (chapterMode) "Tilawah penuh" else "Ayat " + audioPlayer.activeAyahNumber)
                },
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(22.dp))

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
                    text = if (audioPlayer.isBuffering) "Memuat…" else formatDuration(duration),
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
                        audioPlayer.setRepeat(if (repeatOn) RepeatMode.OFF else RepeatMode.SURAH)
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_repeat),
                        contentDescription = if (repeatOn) "Matikan ulang surah" else "Ulangi surah",
                        tint = if (repeatOn) colors.onBackground else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = ::playPrevious,
                    enabled = previousEnabled,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_previous),
                        contentDescription = "Sebelumnya",
                        tint = if (previousEnabled) colors.onBackground else colors.onSurfaceVariant.fade(0.35f),
                        modifier = Modifier.size(26.dp)
                    )
                }
                Surface(
                    onClick = { audioPlayer.toggle() },
                    shape = CircleShape,
                    color = colors.onBackground,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (audioPlayer.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                            ),
                            contentDescription = if (audioPlayer.isPlaying) "Jeda" else "Putar",
                            tint = colors.background,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                IconButton(
                    onClick = ::playNext,
                    enabled = nextEnabled,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = "Berikutnya",
                        tint = if (nextEnabled) colors.onBackground else colors.onSurfaceVariant.fade(0.35f),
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

            Spacer(Modifier.height(22.dp))

            if (collection != null) {
                Surface(
                    onClick = { onOpenQari(collection.qari.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QariPortrait(
                            name = collection.qari.name,
                            portraitUrl = collection.qari.portraitUrl,
                            size = 54.dp,
                            shape = RoundedCornerShape(17.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TENTANG QARI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = collection.qari.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    val country = countryLabel(collection.qari.countryCode)
                                    if (!country.isNullOrBlank()) {
                                        append(countryFlag(collection.qari.countryCode) ?: "")
                                        append(country)
                                        append(" · ")
                                    }
                                    append(collection.recitations.size)
                                    append(" edisi")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_forward),
                            contentDescription = "Buka halaman qari",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            if (chapterMode && nextNumber != null) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "BERIKUTNYA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val nextMeta = surahs.firstOrNull { it.number == nextNumber }
                if (nextMeta != null) {
                    Surface(
                        onClick = { playSurahNumber(nextNumber) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = nextNumber.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onBackground
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nextMeta.latinName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onBackground,
                                    maxLines = 1
                                )
                                Text(
                                    text = nextMeta.translation + " · " + nextMeta.ayahCount + " ayat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_play),
                                contentDescription = "Putar " + nextMeta.latinName,
                                tint = colors.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            val providerName = recitation?.provenance?.providerName ?: "Way2Quran"
            val photoCredit = if (isUsableQariPhoto(collection?.qari?.portraitUrl)) {
                " Foto: Way2Quran."
            } else {
                ""
            }
            Text(
                text = "Audio: " + providerName + "." + photoCredit,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 18.dp)
            )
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
