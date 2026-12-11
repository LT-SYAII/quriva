package com.quriva.app.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.quriva.app.data.isUsableQariPhoto
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.LocalReduceMotion
import com.quriva.app.ui.PageEasing
import java.util.Locale

internal val LocalPageVisibility = compositionLocalOf<AnimatedVisibilityScope?> { null }
@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalPortraitTransitions = compositionLocalOf<SharedTransitionScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ReciterPortraitTransitions(content: @Composable () -> Unit) {
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPortraitTransitions provides this, content = content)
    }
}

/**
 * Real provider portrait with a deterministic monogram fallback. The fallback
 * is used only when the API has no photo or Coil cannot load it; we never draw
 * a generic person illustration and pretend it is the reciter.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun QariPortrait(
    name: String,
    portraitUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    shape: Shape = CircleShape,
    contentDescription: String? = null,
    monogramTextStyle: TextStyle? = null,
    transitionKey: String? = null
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val validUrl = portraitUrl?.trim()?.takeIf { isUsableQariPhoto(it) }
    val transitions = LocalPortraitTransitions.current
    val page = LocalPageVisibility.current
    val artwork = if (transitionKey != null && transitions != null && page != null && !reduceMotion) {
        with(transitions) {
            modifier.sharedElement(
                sharedContentState = rememberSharedContentState(transitionKey), animatedVisibilityScope = page,
                boundsTransform = { _, _ -> tween(350, easing = PageEasing) },
                clipInOverlayDuringTransition = OverlayClip(shape)
            )
        }
    } else modifier
    val clipped = artwork.size(size).clip(shape)

    if (validUrl == null) {
        QariMonogram(
            name = name,
            modifier = clipped,
            textStyle = monogramTextStyle,
            size = size
        )
    } else {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(validUrl)
                .crossfade(!reduceMotion)
                .build(),
            contentDescription = contentDescription ?: LocalAppText.current.s("Foto $name", "Photo of $name"),
            contentScale = ContentScale.Crop,
            modifier = clipped,
            loading = {
                QariMonogram(
                    name = name,
                    modifier = Modifier.fillMaxSize(),
                    textStyle = monogramTextStyle,
                    size = size
                )
            },
            error = {
                QariMonogram(
                    name = name,
                    modifier = Modifier.fillMaxSize(),
                    textStyle = monogramTextStyle,
                    size = size
                )
            }
        )
    }
}

@Composable
fun QariMonogram(
    name: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle? = null,
    size: Dp = 72.dp
) {
    val palette = rememberPalette(name)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(palette)
        ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = monogram(name),
            style = textStyle ?: MaterialTheme.typography.titleLarge.copy(
                fontSize = (size.value * 0.30f).sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White.copy(alpha = 0.94f),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private fun rememberPalette(name: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF2F5D62), Color(0xFF1D3A3D)),
        listOf(Color(0xFF5B3A54), Color(0xFF2E1D2B)),
        listOf(Color(0xFF4B4A67), Color(0xFF262538)),
        listOf(Color(0xFF6B4F3A), Color(0xFF36271D)),
        listOf(Color(0xFF355C4A), Color(0xFF1B2F26)),
        listOf(Color(0xFF5A3F3F), Color(0xFF2E1F1F)),
        listOf(Color(0xFF3D4E6B), Color(0xFF1E2736)),
        listOf(Color(0xFF63523F), Color(0xFF31291F))
    )
    val index = ((name.hashCode() and 0x7fffffff) % palettes.size)
    return palettes[index]
}

private fun monogram(name: String): String {
    val words = name.trim()
        .split(' ', '-', '_')
        .filter { it.isNotBlank() }
    if (words.isEmpty()) return "?"
    if (words.size == 1) {
        return words.first().take(2).uppercase(Locale.ROOT)
    }
    return (words[0].take(1) + words[1].take(1)).uppercase(Locale.ROOT)
}

/** Human-readable country label for the qari cards. */
fun countryLabel(code: String?, english: Boolean = false): String? {
    if (code.isNullOrBlank()) return null
    return when (code.uppercase(Locale.ROOT)) {
        "SA" -> if (english) "Saudi Arabia" else "Arab Saudi"
        "EG" -> if (english) "Egypt" else "Mesir"
        "KW" -> "Kuwait"
        "AE" -> if (english) "UAE" else "UEA"
        "QA" -> "Qatar"
        "BH" -> "Bahrain"
        "OM" -> "Oman"
        "JO" -> if (english) "Jordan" else "Yordania"
        "MA" -> if (english) "Morocco" else "Maroko"
        "DZ" -> if (english) "Algeria" else "Aljazair"
        "TN" -> "Tunisia"
        "LY" -> "Libya"
        "SD" -> "Sudan"
        "YE" -> if (english) "Yemen" else "Yaman"
        "IQ" -> if (english) "Iraq" else "Irak"
        "SY" -> if (english) "Syria" else "Suriah"
        "LB" -> "Lebanon"
        "PS" -> if (english) "Palestine" else "Palestina"
        "TR" -> if (english) "Türkiye" else "Turki"
        "ID" -> "Indonesia"
        "MY" -> "Malaysia"
        "BN" -> "Brunei"
        "PK" -> "Pakistan"
        "IN" -> "India"
        "BD" -> "Bangladesh"
        "US" -> if (english) "United States" else "Amerika Serikat"
        "GB" -> if (english) "United Kingdom" else "Inggris"
        "CA" -> if (english) "Canada" else "Kanada"
        "FR" -> if (english) "France" else "Prancis"
        "DE" -> if (english) "Germany" else "Jerman"
        "RU" -> if (english) "Russia" else "Rusia"
        "RU-CE" -> if (english) "Chechen Republic" else "Republik Chechnya"
        "RU-DA" -> if (english) "Dagestan Republic" else "Republik Dagestan"
        "KZ" -> "Kazakhstan"
        "UZ" -> "Uzbekistan"
        "TJ" -> "Tajikistan"
        "GH" -> "Ghana"
        "NG" -> "Nigeria"
        "SO" -> "Somalia"
        "AF" -> "Afghanistan"
        "IR" -> "Iran"
        "MR" -> "Mauritania"
        "SN" -> "Senegal"
        "GM" -> "Gambia"
        "ML" -> "Mali"
        "NE" -> "Niger"
        "TD" -> "Chad"
        "KM" -> if (english) "Comoros" else "Komoro"
        "DJ" -> "Djibouti"
        "ER" -> "Eritrea"
        "ET" -> if (english) "Ethiopia" else "Etiopia"
        "KE" -> "Kenya"
        "TZ" -> "Tanzania"
        "ZA" -> if (english) "South Africa" else "Afrika Selatan"
        else -> code.uppercase(Locale.ROOT)
    }
}

/** Regional-indicator flag emoji, or null for an unknown code. */
fun countryFlag(code: String?): String? {
    if (code == null || code.length != 2) return null
    val upper = code.uppercase(Locale.ROOT)
    if (upper[0] !in 'A'..'Z' || upper[1] !in 'A'..'Z') return null
    val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
    val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
    return String(first) + String(second)
}
