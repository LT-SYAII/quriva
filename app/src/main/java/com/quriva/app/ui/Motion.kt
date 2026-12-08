package com.quriva.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

val LocalReduceMotion = staticCompositionLocalOf { false }

internal val PageEasing = CubicBezierEasing(0.22f, 0.82f, 0.24f, 1f)

@Composable
internal fun <T> motionTween(millis: Int): FiniteAnimationSpec<T> =
    if (LocalReduceMotion.current) snap() else tween(millis, easing = PageEasing)

@Composable
internal fun Modifier.animateSectionSize(): Modifier =
    if (LocalReduceMotion.current) this else animateContentSize(tween(220, easing = PageEasing))

@Composable
internal fun SectionVisibility(visible: Boolean, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (reduce) EnterTransition.None else fadeIn(tween(180)),
        exit = if (reduce) ExitTransition.None else fadeOut(tween(110))
    ) { content() }
}

/** Share the button's existing interaction source, including keyboard and cancelled presses. */
@Composable
internal fun Modifier.pressScale(interaction: InteractionSource, pressedScale: Float = 0.975f): Modifier {
    if (LocalReduceMotion.current) return this
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) tween(85, easing = PageEasing) else spring(dampingRatio = 0.74f, stiffness = 540f),
        label = "pressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun Modifier.interactiveClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    this
        .pressScale(interaction, pressedScale)
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Reveal the first few rows together. Rows encountered during a long scroll
 * should already be readable when they reach the viewport.
 */
@Composable
fun AnimatedListItem(
    modifier: Modifier = Modifier,
    index: Int = 0,
    content: @Composable () -> Unit
) {
    val reveal = !LocalReduceMotion.current && index in 0..4
    val entrance = if (reveal) {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(progress) {
            progress.animateTo(1f, tween(200, delayMillis = index * 12, easing = PageEasing))
        }
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = 6.dp.toPx() * (1f - progress.value)
        }
    } else {
        Modifier
    }
    Box(modifier.then(entrance)) { content() }
}
