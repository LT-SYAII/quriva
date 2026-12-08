package com.quriva.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quriva.app.R
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.pressScale
import com.quriva.app.ui.theme.fade
import com.kyant.backdrop.backdrops.LayerBackdrop

/**
 * Floating now-playing bar. It is a sibling of the recorded content layer, so
 * it can sample the backdrop like the dock; it never lives inside content.
 */
@Composable
fun MiniAudioPlayer(
    audioPlayer: SurahAudioPlayer,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit = {},
    onStop: () -> Unit = { audioPlayer.stop() }
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val catalog by QariCatalogStore.state.collectAsStateWithLifecycle()
    val collection = catalog?.findByPlaybackId(audioPlayer.activeReciterId)
        ?: catalog?.findByLegacyReciterId(audioPlayer.activeReciterId)
    val title = audioPlayer.activeSurahName ?: text.s("Tilawah", "Recitation")
    val subtitle = audioPlayer.activeReciterName
        ?: collection?.qari?.name
        ?: "Quriva"
    val duration = audioPlayer.durationMs
    val fraction = if (duration > 0L) {
        (audioPlayer.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress = key(audioPlayer.activeSurahNumber, audioPlayer.activeReciterId, audioPlayer.activeEditionId) {
        animateFloatAsState(fraction, motionTween(240), label = "miniProgress")
    }

    GlassSurface(
        backdrop = backdrop,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        blurRadius = 14.dp,
        lensHeight = 14.dp,
        lensAmount = 18.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .interactiveClickable(pressedScale = 0.99f, onClick = onOpen)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 9.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QariPortrait(
                    name = collection?.qari?.name ?: subtitle,
                    portraitUrl = collection?.qari?.portraitUrl,
                    size = 44.dp,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle + if (audioPlayer.isBuffering) text.s(" · memuat…", " · loading…") else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val playPress = remember { MutableInteractionSource() }
                Surface(
                    onClick = { audioPlayer.toggle() },
                    interactionSource = playPress,
                    modifier = Modifier.pressScale(playPress, 0.92f),
                    shape = CircleShape,
                    color = colors.onBackground
                ) {
                    Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        ActionIcon(
                            icon = if (audioPlayer.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                            description = if (audioPlayer.isPlaying) text.s("Jeda", "Pause") else text.s("Putar", "Play"),
                            tint = colors.background,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Surface(
                    onClick = onStop,
                    shape = CircleShape,
                    color = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = text.s("Tutup pemutar", "Close player"),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp),
                color = colors.onBackground.fade(0.55f),
                trackColor = colors.onBackground.fade(0.10f),
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
    }
}
