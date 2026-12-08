package com.quriva.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.quriva.app.ui.LocalReduceMotion
import com.quriva.app.ui.PageEasing
import com.quriva.app.ui.pressScale

/** Animate the glyph, keeping the hit target and its accessibility label stable. */
@Composable
internal fun ActionIcon(@DrawableRes icon: Int, description: String, tint: Color, modifier: Modifier) {
    if (LocalReduceMotion.current) {
        Icon(painterResource(icon), description, modifier, tint)
        return
    }
    AnimatedContent(
        targetState = icon,
        modifier = modifier.semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
        transitionSpec = {
            (fadeIn(tween(140)) + scaleIn(tween(195, easing = PageEasing), initialScale = 0.72f)) togetherWith
                (fadeOut(tween(85)) + scaleOut(tween(100), targetScale = 0.84f))
        },
        label = "actionGlyph"
    ) { drawable ->
        Icon(painterResource(drawable), null, Modifier.fillMaxSize(), tint)
    }
}

@Composable
internal fun PageIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        interactionSource = interaction,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = colors.surface, contentColor = colors.onSurface
        )
    ) {
        Icon(painterResource(icon), description, Modifier.size(21.dp).pressScale(interaction, 0.84f))
    }
}
