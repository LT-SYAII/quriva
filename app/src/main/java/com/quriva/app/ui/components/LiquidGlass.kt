package com.quriva.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Lightweight glass treatment: layered tint + reflection, no blur or per-frame shader. */
@Composable
fun LiquidGlass(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.35f
    val base = if (dark) Color(0xB817302E) else Color(0xBDF9FFFD)
    val reflection = if (dark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.72f)
    val edge = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.9f)
    val clickable = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)

    Box(
        modifier = modifier
            .then(clickable)
            .clip(shape)
            .background(base)
            .drawWithCache {
                val sheen = Brush.linearGradient(
                    colors = listOf(reflection, Color.Transparent, reflection.copy(alpha = 0.08f)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                onDrawBehind { drawRect(sheen) }
            }
            .border(1.dp, edge, shape)
    ) { content() }
}

private fun Color.luminance(): Float =
    (0.2126f * red) + (0.7152f * green) + (0.0722f * blue)
