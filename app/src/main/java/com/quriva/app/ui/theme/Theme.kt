package com.quriva.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R

val ArabicFontFamily = FontFamily(Font(R.font.amiri, FontWeight.Normal))

/** Playfair Display (OFL), used only for the display headline and surah names. */
val DisplayFontFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))

val DisplaySerifStyle = TextStyle.Default.copy(
    color = Color.Unspecified,
    fontFamily = DisplayFontFamily,
    fontWeight = FontWeight.SemiBold
)

/** Multiply an existing alpha instead of replacing it. Theme colors must stay opaque. */
fun androidx.compose.ui.graphics.Color.fade(f: Float) = copy(alpha = alpha * f)

val QurivaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 52.sp,
        lineHeight = 54.sp,
        letterSpacing = (-1.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 42.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.4.sp
    )
)

val QurivaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0A0A0A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9E9E9),
    onPrimaryContainer = Color(0xFF0A0A0A),
    secondary = Color(0xFF5C5C5C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFEFEF),
    onSecondaryContainer = Color(0xFF111111),
    tertiary = Color(0xFF6E6E6E),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F2F0),
    onBackground = Color(0xFF0B0B0B),
    surface = Color(0xFFFDFDFC),
    onSurface = Color(0xFF0B0B0B),
    surfaceVariant = Color(0xFFF1F1EF),
    onSurfaceVariant = Color(0xFF565654),
    outline = Color(0x2E000000),
    outlineVariant = Color(0x16000000),
    inverseSurface = Color(0xFF101010),
    inverseOnSurface = Color(0xFFF7F7F5),
    error = Color(0xFF4A4A4A),
    onError = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0A0A0A),
    primaryContainer = Color(0xFF1E1E1E),
    onPrimaryContainer = Color(0xFFF5F5F5),
    secondary = Color(0xFFB8B8B8),
    onSecondary = Color(0xFF0A0A0A),
    secondaryContainer = Color(0xFF1A1A1A),
    onSecondaryContainer = Color(0xFFEDEDED),
    tertiary = Color(0xFF9E9E9E),
    onTertiary = Color(0xFF0A0A0A),
    background = Color(0xFF070707),
    onBackground = Color(0xFFF4F4F2),
    surface = Color(0xFF131313),
    onSurface = Color(0xFFF4F4F2),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFA3A3A0),
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x1AFFFFFF),
    inverseSurface = Color(0xFFF4F4F2),
    inverseOnSurface = Color(0xFF0D0D0D),
    error = Color(0xFFD0D0D0),
    onError = Color(0xFF101010)
)

@Composable
fun QurivaTheme(
    darkTheme: Boolean,
    highContrast: Boolean = false,
    largeText: Boolean = false,
    content: @Composable () -> Unit
) {
    val base = if (darkTheme) DarkColors else LightColors
    val colors = if (!highContrast) base else if (darkTheme) base.copy(
        onSurfaceVariant = Color.White, outline = Color(0xFF737373), outlineVariant = Color(0xFF525252)
    ) else base.copy(
        onSurfaceVariant = Color.Black, outline = Color(0xFF525252), outlineVariant = Color(0xFF737373)
    )
    val typography = if (!largeText) QurivaTypography else QurivaTypography.copy(
        bodyLarge = QurivaTypography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 27.sp),
        bodyMedium = QurivaTypography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodySmall = QurivaTypography.bodySmall.copy(fontSize = 14.sp, lineHeight = 21.sp),
        labelLarge = QurivaTypography.labelLarge.copy(fontSize = 16.sp),
        labelMedium = QurivaTypography.labelMedium.copy(fontSize = 14.sp),
        labelSmall = QurivaTypography.labelSmall.copy(fontSize = 13.sp)
    )
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = QurivaShapes,
        content = content
    )
}
