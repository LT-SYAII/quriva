package com.quriva.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.quriva.app.ui.LocalReduceMotion
import java.util.Locale

/**
 * Real provider portrait with a deterministic monogram fallback. The fallback
 * is used only when the API has no photo or Coil cannot load it; we never draw
 * a generic person illustration and pretend it is the reciter.
 */
@Composable
fun QariPortrait(
    name: String,
    portraitUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    shape: Shape = CircleShape,
    contentDescription: String? = null,
    monogramTextStyle: TextStyle? = null
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val validUrl = portraitUrl
        ?.trim()
        ?.takeIf { it.isNotBlank() && !it.contains("small-logo", ignoreCase = true) }
    val clipped = modifier.size(size).clip(shape)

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
            contentDescription = contentDescription ?: "Foto " + name,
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
fun countryLabel(code: String?): String? {
    if (code.isNullOrBlank()) return null
    return when (code.uppercase(Locale.ROOT)) {
        "SA" -> "Arab Saudi"
        "EG" -> "Mesir"
        "KW" -> "Kuwait"
        "AE" -> "UEA"
        "QA" -> "Qatar"
        "BH" -> "Bahrain"
        "OM" -> "Oman"
        "JO" -> "Yordania"
        "MA" -> "Maroko"
        "DZ" -> "Aljazair"
        "TN" -> "Tunisia"
        "LY" -> "Libya"
        "SD" -> "Sudan"
        "YE" -> "Yaman"
        "IQ" -> "Irak"
        "SY" -> "Suriah"
        "LB" -> "Lebanon"
        "PS" -> "Palestina"
        "TR" -> "Turki"
        "ID" -> "Indonesia"
        "MY" -> "Malaysia"
        "BN" -> "Brunei"
        "PK" -> "Pakistan"
        "IN" -> "India"
        "BD" -> "Bangladesh"
        "US" -> "Amerika Serikat"
        "GB" -> "Inggris"
        "FR" -> "Prancis"
        "DE" -> "Jerman"
        "RU" -> "Rusia"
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
        "KM" -> "Komoro"
        "DJ" -> "Djibouti"
        "ER" -> "Eritrea"
        "ET" -> "Etiopia"
        "KE" -> "Kenya"
        "TZ" -> "Tanzania"
        "ZA" -> "Afrika Selatan"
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
