package com.quriva.app.ui.island

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.quriva.app.R
import com.quriva.app.data.AudioDownloadWorker
import com.quriva.app.data.QuranRepository
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.data.formatDuration
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.LocalReduceMotion
import kotlin.math.roundToInt

/**
 * In-app "dynamic island": a floating capsule below the status bar that morphs
 * between a glanceable compact view and an expanded control card for the
 * current live activity (audio playback or an audio download).
 *
 * This is deliberately an in-app overlay. Android has no API to draw over the
 * camera cutout or other apps' status bars, so it cannot behave like the iOS
 * system island outside Quriva.
 */
@Composable
fun DynamicIsland(
    audioPlayer: SurahAudioPlayer,
    onOpenAudio: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val text = LocalAppText.current
    val reduceMotion = LocalReduceMotion.current
    val colors = MaterialTheme.colorScheme

    val workManager = remember(context) { WorkManager.getInstance(context) }
    val workInfos by remember(workManager) {
        workManager.getWorkInfosForUniqueWorkFlow(AudioDownloadWorker.WORK_NAME)
    }.collectAsState(initial = emptyList())
    val surahNames = remember(context) {
        QuranRepository.getSurahs(context).associate { it.number to it.latinName }
    }

    val download = remember(workInfos, surahNames) {
        workInfos.firstOrNull {
            it.state == WorkInfo.State.RUNNING ||
                it.state == WorkInfo.State.ENQUEUED ||
                it.state == WorkInfo.State.BLOCKED
        }?.let { info ->
            val surah = AudioDownloadWorker.surahFromTags(info.tags)
            if (surah in 1..114) {
                IslandActivity.Downloading(
                    surahNumber = surah,
                    surahName = surahNames[surah] ?: "Surah $surah",
                    progress = info.progress.getInt("progress", 0)
                )
            } else {
                null
            }
        }
    }

    val activity: IslandActivity? = when {
        audioPlayer.activeSurahNumber in 1..114 && audioPlayer.activeReciterId > 0 ->
            IslandActivity.NowPlaying(
                surahName = audioPlayer.activeSurahName ?: text.s("Tilawah", "Recitation"),
                reciterName = audioPlayer.activeReciterName ?: "Quriva",
                playing = audioPlayer.isPlaying,
                buffering = audioPlayer.isBuffering,
                positionMs = audioPlayer.positionMs,
                durationMs = audioPlayer.durationMs,
                ayahNumber = audioPlayer.activeAyahNumber,
                ayahCount = audioPlayer.playlistSize
            )
        download != null -> download
        else -> null
    }

    // Collapse whenever the surfaced activity changes.
    var expanded by remember(activity?.id) { mutableStateOf(false) }
    val radius by animateDpAsState(
        targetValue = if (expanded) 28.dp else 20.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.75f, stiffness = 500f),
        label = "islandRadius"
    )

    Box(modifier.fillMaxSize()) {
        val current = activity
        if (current != null) {
            if (expanded) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { expanded = false }
                )
            }
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(radius),
                color = colors.onBackground,
                contentColor = colors.background,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 6.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = 420.dp)
                    .animateContentSize(
                        animationSpec = if (reduceMotion) snap()
                        else spring(dampingRatio = 0.75f, stiffness = 500f)
                    )
            ) {
                if (expanded) {
                    ExpandedIsland(
                        activity = current,
                        audioPlayer = audioPlayer,
                        onOpenAudio = { expanded = false; onOpenAudio() },
                        onOpenDownloads = { expanded = false; onOpenDownloads() },
                        onCancelDownloads = { AudioDownloadWorker.cancelAll(context) }
                    )
                } else {
                    CompactIsland(activity = current)
                }
            }
        }
    }
}

@Composable
private fun CompactIsland(activity: IslandActivity) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    when (activity) {
        is IslandActivity.NowPlaying -> Column {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play),
                    contentDescription = text.s("Sedang diputar", "Now playing"),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    activity.surahName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp)
                )
                Spacer(Modifier.width(10.dp))
                if (activity.buffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = colors.background
                    )
                } else {
                    Text(
                        formatDuration(activity.positionMs),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            IslandProgress(activity.progress)
        }
        is IslandActivity.Downloading -> Column {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_headphones),
                    contentDescription = text.s("Mengunduh audio", "Downloading audio"),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    activity.surahName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text("${activity.progress}%", style = MaterialTheme.typography.labelSmall)
            }
            IslandProgress(activity.progress / 100f)
        }
    }
}

@Composable
private fun IslandProgress(progress: Float) {
    val colors = MaterialTheme.colorScheme
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        color = colors.background,
        trackColor = colors.background.copy(alpha = 0.2f)
    )
}

@Composable
private fun ExpandedIsland(
    activity: IslandActivity,
    audioPlayer: SurahAudioPlayer,
    onOpenAudio: () -> Unit,
    onOpenDownloads: () -> Unit,
    onCancelDownloads: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    when (activity) {
        is IslandActivity.NowPlaying -> Column(
            Modifier
                .widthIn(min = 300.dp)
                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(colors.background.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_headphones),
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        activity.surahName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (activity.ayahNumber > 0) {
                            text.s(
                                "Ayat ${activity.ayahNumber} · ${activity.reciterName}",
                                "Verse ${activity.ayahNumber} · ${activity.reciterName}"
                            )
                        } else {
                            activity.reciterName
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.background.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "${(activity.progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { activity.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.background,
                trackColor = colors.background.copy(alpha = 0.2f)
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatDuration(activity.positionMs), style = MaterialTheme.typography.labelSmall, color = colors.background.copy(alpha = 0.7f))
                Spacer(Modifier.weight(1f))
                Text(formatDuration(activity.durationMs), style = MaterialTheme.typography.labelSmall, color = colors.background.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { audioPlayer.previous() },
                    enabled = activity.ayahNumber > 1
                ) {
                    Icon(
                        painterResource(R.drawable.ic_skip_previous),
                        contentDescription = text.s("Sebelumnya", "Previous"),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    onClick = { audioPlayer.toggle() },
                    shape = CircleShape,
                    color = colors.background,
                    contentColor = colors.onBackground,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play),
                            contentDescription = if (activity.playing) text.s("Jeda", "Pause") else text.s("Putar", "Play"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { audioPlayer.next() },
                    enabled = activity.ayahCount > 1 && activity.ayahNumber in 1 until activity.ayahCount
                ) {
                    Icon(
                        painterResource(R.drawable.ic_skip_next),
                        contentDescription = text.s("Berikutnya", "Next"),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onOpenAudio,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.background)
                ) {
                    Text(text.s("Buka", "Open"))
                }
            }
        }
        is IslandActivity.Downloading -> Column(
            Modifier
                .widthIn(min = 300.dp)
                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(colors.background.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_headphones),
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        activity.surahName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text.s("Mengunduh audio…", "Downloading audio…"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.background.copy(alpha = 0.7f)
                    )
                }
                Text(
                    "${activity.progress}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { activity.progress / 100f },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.background,
                trackColor = colors.background.copy(alpha = 0.2f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onCancelDownloads,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.background.copy(alpha = 0.7f))
                ) {
                    Text(text.s("Batalkan", "Cancel"))
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onOpenDownloads,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.background)
                ) {
                    Text(text.s("Lihat unduhan", "View downloads"))
                }
            }
        }
    }
}
