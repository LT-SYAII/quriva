package com.quriva.app.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

val LocalReduceMotion = staticCompositionLocalOf { false }

internal val PageEasing = CubicBezierEasing(0.22f, 0.82f, 0.24f, 1f)

@Composable
internal fun <T> motionTween(millis: Int): FiniteAnimationSpec<T> =
    if (LocalReduceMotion.current) snap() else tween(millis, easing = PageEasing)

@Composable
internal fun Modifier.animateSectionSize(): Modifier =
    if (LocalReduceMotion.current) this else animateContentSize(tween(220, easing = PageEasing))

/** Replace one pane after its text clears, keeping surrounding controls in place. */
@Composable
internal fun <T> PaneSwitch(target: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val reduce = LocalReduceMotion.current
    val lift = with(LocalDensity.current) { 10.dp.roundToPx() }
    AnimatedContent(targetState = target, modifier = modifier, transitionSpec = {
        if (reduce) {
            (EnterTransition.None togetherWith ExitTransition.None).using(null)
        } else {
            val arrival = fadeIn(tween(160, delayMillis = 80)) +
                slideInVertically(tween(220, delayMillis = 80, easing = PageEasing)) { lift }
            (arrival togetherWith fadeOut(tween(80))).using(null)
        }
    }, label = "pane") { pane -> content(pane) }
}

@Composable
internal fun SectionVisibility(visible: Boolean, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (reduce) EnterTransition.None else
            expandVertically(tween(220, easing = PageEasing), expandFrom = Alignment.Top) + fadeIn(tween(160)),
        exit = if (reduce) ExitTransition.None else
            shrinkVertically(tween(170, easing = PageEasing), shrinkTowards = Alignment.Top) + fadeOut(tween(100))
    ) { content() }
}

/** Animate keyed inserts, removals and moves when a directory or library is filtered. */
@Composable
internal fun LazyItemScope.listChangeMotion(): Modifier =
    if (LocalReduceMotion.current) Modifier else Modifier.animateItem(
        fadeInSpec = tween(150), placementSpec = tween(230, easing = PageEasing), fadeOutSpec = tween(100)
    )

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
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    this
        .pressScale(interaction, pressedScale)
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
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
    var entrance: Modifier = Modifier
    if (!LocalReduceMotion.current && index in 0..4) {
        var revealed by rememberSaveable { mutableStateOf(false) }
        if (!revealed) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(progress) {
                progress.animateTo(1f, tween(200, delayMillis = index * 12, easing = PageEasing))
                revealed = true
            }
            entrance = Modifier.graphicsLayer {
                alpha = progress.value
                translationY = 6.dp.toPx() * (1f - progress.value)
            }
        }
    }
    Box(modifier.then(entrance)) { content() }
}
