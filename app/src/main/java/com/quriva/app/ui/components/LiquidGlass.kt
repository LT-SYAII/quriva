package com.quriva.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Shape
import android.os.Build

/**
 * Black-and-white liquid glass surface inspired by the Aceternity component.
 *
 * Android cannot sample the window behind a composable, so the refraction is
 * approximated with layered gradients, a bevelled rim, specular highlights and
 * chromatic edge fringing. It is deliberately static: no per-frame shader or
 * backdrop blur, which keeps scrolling smooth on low-end devices.
 */
data class LiquidGlassProps(
    val radius: Dp = 28.dp,
    val bevelDepth: Dp = 14.dp,
    val scale: Float = 48f,
    val aberration: Float = 4f,
    val frost: Float = 0.4f,
    val tint: Float = 0.12f
)

/**
 * Legacy content surface. Glass is reserved for floating navigation controls;
 * content cards use an honest opaque tonal surface instead.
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
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = com.quriva.app.ui.LocalReduceMotion.current
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassPress"
    )
    val clickable = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = interaction,
        indication = null,
        onClick = onClick
    )
    Surface(
        modifier = modifier.graphicsLayer { scaleX = pressScale; scaleY = pressScale }.then(clickable),
        shape = RoundedCornerShape(radius),
        color = colors.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Box { content() }
    }
}

val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalReduceTransparency = staticCompositionLocalOf { false }

/**
 * Glass bars are registered by screens and rendered by [QurivaBackdrop] as
 * siblings of the recorded layer. Keeping drawBackdrop out of the layerBackdrop
 * node is required: a glass composable inside its own recorded layer makes
 * RenderNode reference itself and crashes RenderThread (SIGSEGV).
 */
class GlassOverlaySlots {
    val topBar = mutableStateOf<(@Composable () -> Unit)?>(null)
    val bottomBar = mutableStateOf<(@Composable () -> Unit)?>(null)
    private var topToken: Any? = null
    private var bottomToken: Any? = null

    fun setTop(token: Any, bar: @Composable () -> Unit) {
        if (topToken !== token || topBar.value !== bar) {
            topToken = token
            topBar.value = bar
        }
    }

    fun clearTop(token: Any) {
        if (topToken === token) {
            topToken = null
            topBar.value = null
        }
    }

    fun setBottom(token: Any, bar: @Composable () -> Unit) {
        if (bottomToken !== token || bottomBar.value !== bar) {
            bottomToken = token
            bottomBar.value = bar
        }
    }

    fun clearBottom(token: Any) {
        if (bottomToken === token) {
            bottomToken = null
            bottomBar.value = null
        }
    }
}

val LocalGlassOverlay = staticCompositionLocalOf { GlassOverlaySlots() }

@Composable
private fun GlassBottomOverlay(slots: GlassOverlaySlots) {
    val bar = slots.bottomBar.value
    if (bar != null) Box(Modifier.fillMaxWidth()) { bar() }
}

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
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    val reduceTransparency = LocalReduceTransparency.current
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val solidFill = colors.surface.fade(0.97f)
    val fill = when {
        backdrop == null || reduceTransparency || !canBlur -> solidFill
        glassFill != null -> glassFill
        else -> colors.onBackground.fade(0.16f)
    }
    val effectModifier = if (backdrop != null) {
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (!reduceTransparency) {
                    vibrancy()
                    blur(if (canBlur) blurRadius.toPx() else 0f)
                    lens(lensHeight.toPx(), lensAmount.toPx())
                }
            },
            onDrawSurface = { drawRect(fill) }
        )
    } else {
        modifier.background(fill, shape)
    }
    Box(effectModifier.then(click), content = content)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Dp = 28.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = colors.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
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
    val openMenu = com.quriva.app.ui.LocalOpenAppMenu.current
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
            if (openMenu != null) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = openMenu,
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(com.quriva.app.R.drawable.ic_menu),
                            contentDescription = null,
                            tint = colors.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Menu",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface
                        )
                    }
                }
            }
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
    modifier: Modifier = Modifier
) {
    val slots = LocalGlassOverlay.current
    val token = remember { Any() }
    val dock = remember(items, modifier) {
        @Composable {
            val colors = MaterialTheme.colorScheme
            val dark = colors.background.luminance() < 0.4f
            val dockFill = if (dark) Color(0xFF121214).copy(alpha = 0.48f) else colors.surface.fade(0.92f)
            GlassSurface(
                backdrop = LocalGlassBackdrop.current,
                shape = RoundedCornerShape(30.dp),
                modifier = modifier.fillMaxWidth(),
                blurRadius = 16.dp,
                lensHeight = 20.dp,
                lensAmount = 20.dp,
                glassFill = dockFill
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val selectedBg = if (dark) Color.White.copy(alpha = 0.15f) else Color(0xFF111111).copy(alpha = 0.08f)
                        val highlight = if (dark) Color.White.copy(alpha = 0.30f) else Color(0xFF111111).copy(alpha = 0.12f)
                        val foreground = when {
                            dark && item.selected -> Color.White
                            dark -> Color.White.copy(alpha = 0.75f)
                            item.selected -> Color(0xFF111111)
                            else -> Color(0xFF111111).copy(alpha = 0.70f)
                        }
                        val itemShape = RoundedCornerShape(20.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(itemShape)
                                .clickable(onClick = item.onClick)
                                .then(
                                    if (item.selected) Modifier
                                        .background(selectedBg, itemShape)
                                        .drawBehind {
                                            val stroke = 1.dp.toPx()
                                            drawLine(
                                                highlight,
                                                androidx.compose.ui.geometry.Offset(12.dp.toPx(), stroke / 2),
                                                androidx.compose.ui.geometry.Offset(size.width - 12.dp.toPx(), stroke / 2),
                                                stroke
                                            )
                                        }
                                    else Modifier
                                )
                                .padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(item.icon),
                                contentDescription = item.label,
                                tint = foreground,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = foreground,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
    SideEffect { slots.setBottom(token, dock) }
    DisposableEffect(Unit) { onDispose { slots.clearBottom(token) } }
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
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val density = LocalDensity.current
    val tilePx = with(density) { 56.dp.toPx() }.toInt().coerceAtLeast(2)
    val strokePx = with(density) { 1.dp.toPx() }
    val tile = remember(dark, tilePx, strokePx) {
        islamicPatternTile(tilePx, strokePx, if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
    }
    val patternBrush = remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
    val warm = Color(0xFFDEBE80)
    val cool = Color(0xFF6EAA9B)
    val backdrop = rememberLayerBackdrop()
    val slots = LocalGlassOverlay.current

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
                content()
            }
            // Sibling overlays. Read state only inside small children so a bar
            // update never recomposes the recorded layer or its content.
            Box(Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                GlassBottomOverlay(slots)
            }
        }
    }
}

private fun Color.luminance(): Float =
    (0.2126f * red) + (0.7152f * green) + (0.0722f * blue)
