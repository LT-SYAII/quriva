package com.quriva.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quriva.app.R
import com.quriva.app.data.PlayerScenery
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.pressScale
import com.quriva.app.ui.components.LocalReduceTransparency

@get:DrawableRes
private val PlayerScenery.photo: Int?
    get() = when (this) {
        PlayerScenery.ORIGINAL -> null
        PlayerScenery.DUNES -> R.drawable.player_dunes
        PlayerScenery.LAKE -> R.drawable.player_lake
        PlayerScenery.FOREST -> R.drawable.player_forest
    }

/** The photographs are pre-blurred. Only this decorative layer changes when a scene is selected. */
@Composable
internal fun PlayerSceneryBackdrop(scenery: PlayerScenery, reading: Boolean, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.background
    val dark = base.luminance() < 0.4f
    val veil = when {
        LocalReduceTransparency.current -> 0.94f
        reading -> if (dark) 0.82f else 0.87f
        else -> 0.65f
    }
    Crossfade(
        targetState = scenery,
        modifier = modifier,
        animationSpec = motionTween(260),
        label = "playerScenery"
    ) { scene ->
        scene.photo?.let { photo ->
            Box(Modifier.fillMaxSize()) {
                Image(painterResource(photo), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Spacer(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0f to base.copy(alpha = 0.95f),
                            0.36f to base.copy(alpha = veil),
                            0.72f to base.copy(alpha = maxOf(0.88f, veil)),
                            1f to base.copy(alpha = 0.98f)
                        )
                    )
                )
            }
        }
    }
}

@Composable
internal fun PlayerSceneryPicker(selected: PlayerScenery, onSelect: (PlayerScenery) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Text(text.s("Latar pemutar", "Player background"), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayerScenery.entries.forEach { scene ->
            val checked = scene == selected
            val label = when (scene) {
                PlayerScenery.ORIGINAL -> text.s("Bawaan", "Original")
                PlayerScenery.DUNES -> text.s("Bukit pasir", "Dunes")
                PlayerScenery.LAKE -> text.s("Danau", "Lake")
                PlayerScenery.FOREST -> text.s("Hutan", "Forest")
            }
            val shape = RoundedCornerShape(14.dp)
            val press = remember { MutableInteractionSource() }
            val stroke by animateDpAsState(if (checked) 2.dp else 1.dp, motionTween(160), label = "sceneBorder")
            Column(
                modifier = Modifier.weight(1f).pressScale(press, 0.95f).clip(shape)
                    .selectable(checked, interactionSource = press, indication = LocalIndication.current,
                        role = Role.RadioButton, onClick = { onSelect(scene) }),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.fillMaxWidth().height(56.dp).clip(shape).background(colors.background)
                        .border(stroke, if (checked) colors.onSurface else colors.outlineVariant, shape)
                ) {
                    val photo = scene.photo
                    if (photo != null) {
                        Image(painterResource(photo), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    if (checked) {
                        Icon(
                            painterResource(R.drawable.ic_check), null,
                            Modifier.align(Alignment.BottomEnd).padding(5.dp).size(20.dp)
                                .background(colors.onSurface, CircleShape).padding(4.dp),
                            tint = colors.surface
                        )
                    }
                }
                Text(label, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.labelMedium,
                    color = if (checked) colors.onSurface else colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}
