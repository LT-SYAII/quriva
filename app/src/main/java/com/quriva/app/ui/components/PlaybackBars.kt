package com.quriva.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.quriva.app.ui.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/** Decorative playback indicator; its caller supplies the actual playing state and label. */
@Composable
internal fun PlaybackBars(color: Color, modifier: Modifier) {
    val phase = if (LocalReduceMotion.current) null else {
        rememberInfiniteTransition(label = "recitation").animateFloat(
            initialValue = 0f, targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "bars"
        )
    }
    Canvas(modifier) {
        val stroke = size.width / 6f
        val bottom = size.height - stroke / 2f
        val angle = phase?.value ?: 0f
        repeat(3) { index ->
            val height = 0.62f + 0.36f * sin(angle * (index + 1) + index * 2f)
            val x = (index + 0.5f) * size.width / 3f
            drawLine(color, Offset(x, bottom), Offset(x, bottom - height * (size.height - stroke)), stroke, StrokeCap.Round)
        }
    }
}
