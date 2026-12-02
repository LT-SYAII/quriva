package com.quriva.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import com.quriva.app.ui.theme.fade
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.quriva.app.ui.components.glass.DampedDragAnimation
import com.quriva.app.ui.components.glass.InteractiveHighlight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Shape
import android.os.Build

/**
 * Static, premium glass for content inside the recorded backdrop layer.
 * No backdrop sampling: layered gradients, rim light, specular highlight
 * and soft depth — safe inside [QurivaBackdrop]'s recorded subtree.
 */
@Composable
fun LiquidGlass(
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    bevelDepth: Dp = 14.dp,
    scale: Float = 48f,
    aberration: Float = 4f,
    frost: Float = 0.4f,
    tint: Float = 0.12f,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val reduceTransparency = LocalReduceTransparency.current
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = com.quriva.app.ui.LocalReduceMotion.current
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassPress"
    )
    val shape = RoundedCornerShape(radius)
    val fill = if (reduceTransparency) {
        colors.surfaceVariant.fade(0.98f)
    } else if (dark) {
        Color.White.copy(alpha = (0.065f + tint * 0.24f).coerceIn(0.05f, 0.20f))
    } else {
        Color.White.copy(alpha = (0.56f + tint * 0.22f).coerceIn(0.48f, 0.84f))
    }
    val topHighlight = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.92f)
    val bottomRim = if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
    val borderColor = if (dark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.62f)

    val clickable = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = interaction,
        indication = null,
        onClick = onClick
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .then(clickable)
            .shadow(
                elevation = if (reduceTransparency || dark) 0.dp else 10.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.20f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.08f)
            )
            .clip(shape)
            .then(if (dark && !reduceTransparency) Modifier.background(DarkGlassBase) else Modifier)
            .background(fill)
            .drawBehind {
                if (reduceTransparency) return@drawBehind
                val w = size.width
                val h = size.height
                val stroke = 1.dp.toPx()
                // Top specular band
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (dark) 0.11f else 0.40f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.42f
                    )
                )
                // Soft radial glow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = if (dark) 0.09f else 0.24f), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.10f),
                        radius = w * 0.95f
                    )
                )
                // Inner bottom depth
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.10f else 0.04f)),
                        startY = h * 0.70f,
                        endY = h
                    )
                )
                // Rim
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topHighlight, Color.Transparent, bottomRim)
                    ),
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(w - stroke, h - stroke),
                    cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    style = Stroke(stroke)
                )
            }
            .border(1.dp, if (reduceTransparency) colors.outlineVariant else borderColor, shape)
    ) {
        Box(content = content)
    }
}

/** Opaque base under translucent content glass in dark mode, so the page pattern never shows through text. */
private val DarkGlassBase = Color(0xFF0B0B0C)

val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalReduceTransparency = staticCompositionLocalOf { false }

/**
 * Backdrop currently being recorded by [QurivaBackdrop]. Glass inside that
 * subtree must never sample it: a RenderNode that references itself crashes
 * RenderThread (SIGSEGV). The guard fails fast in debug and falls back to a
 * solid surface in release.
 */
val LocalRecordingBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Bottom padding that keeps scroll content clear of the floating dock. */
val LocalDockPadding = staticCompositionLocalOf { 96.dp }

@Composable
fun GlassSurface(
    backdrop: LayerBackdrop?,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    blurRadius: Dp = 12.dp,
    lensHeight: Dp = 20.dp,
    lensAmount: Dp = 28.dp,
    glassFill: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    val reduceTransparency = LocalReduceTransparency.current
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val solidFill = colors.surface.fade(0.97f)
    val recording = LocalRecordingBackdrop.current
    val selfSampling = backdrop != null && backdrop === recording
    val effectiveBackdrop = if (selfSampling) {
        if (com.quriva.app.BuildConfig.DEBUG) {
            error("GlassSurface cannot sample the backdrop that is recording it")
        }
        null
    } else {
        backdrop
    }
    val fill = when {
        effectiveBackdrop == null || reduceTransparency || !canBlur -> solidFill
        glassFill != null -> glassFill
        else -> if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.34f)
    }
    val rim = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
    val effectModifier = if (effectiveBackdrop != null) {
        modifier.drawBackdrop(
            backdrop = effectiveBackdrop,
            shape = { shape },
            effects = {
                if (!reduceTransparency) {
                    vibrancy()
                    blur(if (canBlur) blurRadius.toPx() else 0f)
                    lens(lensHeight.toPx(), lensAmount.toPx())
                }
            },
            highlight = { Highlight.Default.copy(alpha = if (reduceTransparency) 0f else 0.45f) },
            shadow = { Shadow(alpha = if (reduceTransparency) 0f else 0.18f) },
            innerShadow = { InnerShadow(radius = 8.dp, alpha = if (reduceTransparency) 0f else 0.08f) },
            onDrawSurface = {
                drawRect(fill)
                drawRect(
                    Brush.verticalGradient(
                        listOf(rim, Color.Transparent, Color.White.copy(alpha = if (dark) 0.04f else 0.12f))
                    ),
                    alpha = if (reduceTransparency) 0f else 0.55f
                )
            }
        )
    } else {
        modifier
            .background(fill, shape)
            .border(1.dp, rim.copy(alpha = if (dark) 0.14f else 0.28f), shape)
    }
    Box(effectModifier.then(click), content = content)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Dp = 28.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    tint: Float = 0.10f,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val reduceTransparency = LocalReduceTransparency.current
    val shape = RoundedCornerShape(radius)
    val fill = if (reduceTransparency) {
        colors.surfaceVariant.fade(0.98f)
    } else if (dark) {
        Color.White.copy(alpha = (0.055f + tint * 0.20f).coerceIn(0.05f, 0.18f))
    } else {
        Color.White.copy(alpha = (0.56f + tint * 0.20f).coerceIn(0.48f, 0.80f))
    }
    val borderColor = if (reduceTransparency) colors.outlineVariant
        else if (dark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.58f)
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (reduceTransparency || dark) 0.dp else 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.16f else 0.05f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.18f else 0.06f)
            )
            .then(if (dark && !reduceTransparency) Modifier.background(DarkGlassBase, shape) else Modifier),
        shape = shape,
        color = fill,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (reduceTransparency) return@drawBehind
                    val w = size.width
                    val h = size.height
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (dark) 0.09f else 0.32f), Color.Transparent),
                            startY = 0f, endY = h * 0.40f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.18f), Color.Transparent),
                            center = Offset(w * 0.22f, h * 0.12f), radius = w * 0.9f
                        )
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun GlassIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    iconSize: Dp = 20.dp
) {
    LiquidGlass(
        modifier = modifier.size(46.dp),
        radius = 999.dp,
        tint = 0.035f,
        frost = 0.15f,
        onClick = onClick
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    LiquidGlass(
        modifier = modifier,
        radius = 999.dp,
        tint = if (selected) 0.38f else 0.08f,
        onClick = onClick
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    GlassSurface(
        // Solid in place: the top bar lives inside the recorded content layer,
        // so it must never call drawBackdrop on that same layer.
        backdrop = null,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                GlassIconButton(
                    icon = com.quriva.app.R.drawable.ic_back,
                    contentDescription = "Kembali",
                    onClick = onBack,
                    modifier = Modifier.size(42.dp),
                    iconSize = 18.dp
                )
                Spacer(Modifier.width(11.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing()
        }
    }
}

data class GlassDockItem(
    @DrawableRes val icon: Int,
    val label: String,
    val selected: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun GlassBottomDock(
    items: List<GlassDockItem>,
    backdrop: LayerBackdrop?,
    selectedIndex: Int?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val reduceMotion = com.quriva.app.ui.LocalReduceMotion.current
    val reduceTransparency = LocalReduceTransparency.current
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useGlass = backdrop != null && !reduceTransparency && canBlur && Build.VERSION.SDK_INT >= 31
    val dockFill = if (dark) Color(0xFF121214).copy(alpha = 0.48f) else colors.surface.fade(0.92f)
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val animationScope = rememberCoroutineScope()
    val tabsCount = items.size.coerceAtLeast(1)
    val restingIndex = (selectedIndex ?: 0).coerceIn(0, tabsCount - 1)
    val hiddenByRoute = selectedIndex == null

    BoxWithConstraints(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .systemGestureExclusion()
    ) {
        val totalWidthPx = constraints.maxWidth.toFloat()
        val horizontalPaddingPx = with(density) { 8.dp.toPx() }
        val tabWidthPx = ((totalWidthPx - horizontalPaddingPx * 2f) / tabsCount).coerceAtLeast(1f)
        val indicatorInsetPx = with(density) { 2.dp.toPx() }

        val offsetAnimation = remember { Animatable(0f) }
        val indicatorAlpha = remember { Animatable(if (hiddenByRoute) 0f else 1f) }
        var currentIndex by remember(selectedIndex) { mutableIntStateOf(restingIndex) }
        var dragEngaged by remember { mutableStateOf(false) }

        val dampedDragAnimation = remember(animationScope, tabsCount, reduceMotion) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = restingIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = if (reduceMotion) 1f else 1.25f,
                onDragStarted = { pos ->
                    dragEngaged = true
                    animationScope.launch { indicatorAlpha.animateTo(1f) }
                    val idx = ((pos.x - horizontalPaddingPx) / tabWidthPx).fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    if (hiddenByRoute) {
                        updateValue(idx)
                    }
                },
                onDragStopped = {
                    dragEngaged = false
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                    val isMenu = targetIndex == tabsCount - 1 && tabsCount == 4
                    items.getOrNull(targetIndex)?.onClick?.invoke()
                    if (isMenu) {
                        val back = (selectedIndex ?: 0).coerceIn(0, tabsCount - 1)
                        animationScope.launch {
                            animateToValue(back.toFloat())
                            if (selectedIndex == null) indicatorAlpha.animateTo(0f)
                        }
                    }
                },
                onDrag = { _, dragAmount ->
                    val next = (targetValue + dragAmount.x / tabWidthPx).fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    val prevIndex = targetValue.fastRoundToInt()
                    updateValue(next)
                    val newIndex = next.fastRoundToInt()
                    if (newIndex != prevIndex) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                    if (!reduceMotion) {
                        animationScope.launch {
                            offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                        }
                    }
                },
                onTap = { pos ->
                    val targetIndex = (((pos.x - horizontalPaddingPx) / tabWidthPx).toInt()).coerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch { indicatorAlpha.animateTo(1f) }
                    items.getOrNull(targetIndex)?.onClick?.invoke()
                    if (targetIndex == tabsCount - 1 && tabsCount == 4) {
                        val back = (selectedIndex ?: 0).coerceIn(0, tabsCount - 1)
                        animationScope.launch {
                            animateToValue(back.toFloat())
                            if (selectedIndex == null) indicatorAlpha.animateTo(0f)
                        }
                    }
                }
            )
        }

        LaunchedEffect(selectedIndex) {
            if (selectedIndex != null) {
                dragEngaged = false
                currentIndex = selectedIndex.coerceIn(0, tabsCount - 1)
                dampedDragAnimation.animateToValue(currentIndex.toFloat())
                indicatorAlpha.animateTo(1f)
            } else if (!dragEngaged) {
                indicatorAlpha.animateTo(0f)
            }
        }

        val panelOffset by remember(density) {
            derivedStateOf {
                if (reduceMotion) 0f
                else {
                    val fraction = (offsetAnimation.value / totalWidthPx.coerceAtLeast(1f)).fastCoerceIn(-1f, 1f)
                    with(density) { 4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
                }
            }
        }

        val indicatorIndex by remember(tabsCount) {
            derivedStateOf {
                dampedDragAnimation.value.fastRoundToInt().coerceIn(0, tabsCount - 1)
            }
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { _, _ ->
                    Offset(
                        horizontalPaddingPx + (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset,
                        with(density) { 32.dp.toPx() }
                    )
                }
            )
        }

        val dockShape = RoundedCornerShape(30.dp)

        // (a) Dock background only
        val backgroundModifier = if (useGlass && backdrop != null) {
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { dockShape },
                    effects = {
                        vibrancy()
                        blur(if (canBlur) 16.dp.toPx() else 0f)
                        lens(20.dp.toPx(), 20.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.35f) },
                    shadow = { Shadow(alpha = 0.22f) },
                    layerBlock = {
                        if (!reduceMotion) {
                            val progress = dampedDragAnimation.pressProgress
                            val scale = lerp(1f, 1f + 4.dp.toPx() / size.width.coerceAtLeast(1f), progress)
                            scaleX = scale
                            scaleY = scale
                        }
                    },
                    onDrawSurface = {
                        drawRect(dockFill)
                        drawRect(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.10f else 0.35f),
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (dark) 0.03f else 0.08f)
                                )
                            ),
                            alpha = 0.55f
                        )
                    }
                )
        } else {
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .background(dockFill, dockShape)
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.10f else 0.30f), dockShape)
        }

        Box(
            modifier = backgroundModifier
                .then(interactiveHighlight.modifier)
                .fillMaxWidth()
                .height(64.dp)
        )

        // (c) Indicator - samples root backdrop only (no combined backdrop)
        val indicatorShape = RoundedCornerShape(percent = 50)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (horizontalPaddingPx + dampedDragAnimation.value * tabWidthPx + indicatorInsetPx + panelOffset).roundToInt(),
                        0
                    )
                }
                .height(52.dp)
                .width(with(density) { (tabWidthPx - indicatorInsetPx * 2f).toDp() })
                .graphicsLayer { alpha = indicatorAlpha.value }
                .then(
                    if (useGlass && backdrop != null) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { indicatorShape },
                            effects = {
                                val p = dampedDragAnimation.pressProgress
                                vibrancy()
                                blur(lerp(10.dp.toPx(), 4.dp.toPx(), p))
                                lens(
                                    lerp(8.dp.toPx(), 12.dp.toPx(), p),
                                    lerp(10.dp.toPx(), 16.dp.toPx(), p),
                                    chromaticAberration = p > 0.01f
                                )
                            },
                            highlight = {
                                val p = dampedDragAnimation.pressProgress
                                Highlight.Default.copy(alpha = lerp(0.6f, 1f, p))
                            },
                            shadow = {
                                Shadow(alpha = dampedDragAnimation.pressProgress)
                            },
                            innerShadow = {
                                val p = dampedDragAnimation.pressProgress
                                InnerShadow(radius = 8.dp * p, alpha = p)
                            },
                            layerBlock = {
                                if (!reduceMotion) {
                                    scaleX = dampedDragAnimation.scaleX
                                    scaleY = dampedDragAnimation.scaleY
                                    val velocity = dampedDragAnimation.velocity / 10f
                                    scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                    scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                }
                            },
                            onDrawSurface = {
                                val p = dampedDragAnimation.pressProgress
                                val rest = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.06f)
                                drawRect(rest)
                                drawRect(Color.Black.copy(alpha = 0.03f * p))
                            }
                        )
                    } else {
                        Modifier.background(
                            Color.White.copy(alpha = 0.16f),
                            indicatorShape
                        )
                    }
                )
        )

        // (d) Foreground icons/text row
        Row(
            modifier = Modifier
                .graphicsLayer { translationX = panelOffset }
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isUnderIndicator = indicatorIndex == index && indicatorAlpha.targetValue > 0f
                val foreground = when {
                    dark && isUnderIndicator -> Color.White
                    dark -> Color.White.copy(alpha = 0.75f)
                    isUnderIndicator -> Color(0xFF111111)
                    else -> Color(0xFF111111).copy(alpha = 0.70f)
                }
                DockItemContent(
                    item = item,
                    foreground = foreground,
                    selected = isUnderIndicator,
                    iconScale = {
                        if (!reduceMotion && isUnderIndicator) {
                            lerp(1f, 1.15f, dampedDragAnimation.pressProgress)
                        } else 1f
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            role = Role.Tab
                            selected = selectedIndex == index
                            onClick(label = item.label) { item.onClick(); true }
                        }
                )
            }
        }

        // (e) Full-area gesture layer
        Box(
            Modifier
                .matchParentSize()
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
        )
    }
}

@Composable
private fun DockItemContent(
    item: GlassDockItem,
    foreground: Color,
    selected: Boolean,
    iconScale: () -> Float = { 1f },
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(
            painter = painterResource(item.icon),
            contentDescription = item.label,
            tint = foreground,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    val s = iconScale()
                    scaleX = s
                    scaleY = s
                }
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = foreground,
            maxLines = 1
        )
    }
}

private fun islamicPatternTile(sizePx: Int, strokePx: Float, color: Color): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, sizePx)
    val c = sizePx / 2f
    val r = sizePx * 0.36f
    CanvasDrawScope().draw(
        Density(1f),
        LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(bitmap),
        Size(sizePx.toFloat(), sizePx.toFloat())
    ) {
        val diamond = Path().apply {
            moveTo(c, c - r)
            lineTo(c + r, c)
            lineTo(c, c + r)
            lineTo(c - r, c)
            close()
        }
        drawPath(diamond, color, style = Stroke(strokePx))
        val d = r / 1.4142f
        val square = Path().apply {
            moveTo(c - d, c - d)
            lineTo(c + d, c - d)
            lineTo(c + d, c + d)
            lineTo(c - d, c + d)
            close()
        }
        drawPath(square, color, style = Stroke(strokePx))
        drawLine(color, Offset(0f, c), Offset(c - r, c), strokePx)
        drawLine(color, Offset(c + r, c), Offset(sizePx.toFloat(), c), strokePx)
        drawLine(color, Offset(c, 0f), Offset(c, c - r), strokePx)
        drawLine(color, Offset(c, c + r), Offset(c, sizePx.toFloat()), strokePx)
    }
    return bitmap
}

@Composable
fun QurivaBackdrop(
    modifier: Modifier = Modifier,
    bottomBar: @Composable BoxScope.(LayerBackdrop) -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val density = LocalDensity.current
    val tilePx = with(density) { 56.dp.toPx() }.toInt().coerceAtLeast(2)
    val strokePx = with(density) { 1.dp.toPx() }
    val tile = remember(dark, tilePx, strokePx) {
        islamicPatternTile(tilePx, strokePx, if (dark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.05f))
    }
    val patternBrush = remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
    val warm = Color(0xFFDEBE80)
    val cool = Color(0xFF6EAA9B)
    val backdrop = rememberLayerBackdrop()

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = modifier.fillMaxSize()) {
            // Recorded layer: static background + screen content, so glass
            // samples scrolling cards. Glass overlays are siblings below,
            // never children: recording them here makes RenderNode reference
            // itself and crashes RenderThread (SIGSEGV).
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(if (dark) Color(0xFF070707) else Color(0xFFF2F2F0))
                    drawRect(
                        Brush.radialGradient(
                            listOf(warm.copy(alpha = if (dark) 0.26f else 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.06f),
                            radius = size.width * 0.78f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            listOf(cool.copy(alpha = if (dark) 0.14f else 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.04f, size.height * 0.42f),
                            radius = size.width * 0.72f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            listOf(warm.copy(alpha = if (dark) 0.12f else 0.06f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height),
                            radius = size.width * 0.8f
                        )
                    )
                    drawRect(patternBrush)
                }
                CompositionLocalProvider(LocalRecordingBackdrop provides backdrop) {
                    content()
                }
            }
            // Floating chrome is a sibling of the recorded layer. Never place
            // glass that samples this backdrop inside its own recording.
            bottomBar(backdrop)
        }
    }
}

private fun Color.luminance(): Float =
    (0.2126f * red) + (0.7152f * green) + (0.0722f * blue)
