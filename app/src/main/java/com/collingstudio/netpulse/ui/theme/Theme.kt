package com.collingstudio.netpulse.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val NpRed = Color(0xFFE5262F)
val NpRedDark = Color(0xFFFF4B54)

@Immutable
data class NpColors(
    val good: Color,
    val warn: Color,
    val bad: Color,
    val download: Color,
    val upload: Color,
)

private val DarkColors = darkColorScheme(
    primary = NpRedDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A1317),
    onPrimaryContainer = Color(0xFFFFDAD9),
    background = Color(0xFF0B0B0C),
    onBackground = Color(0xFFF2F2F3),
    surface = Color(0xFF161618),
    onSurface = Color(0xFFF2F2F3),
    surfaceVariant = Color(0xFF232326),
    onSurfaceVariant = Color(0xFFA6A6AE),
    surfaceContainer = Color(0xFF1B1B1E),
    surfaceContainerHigh = Color(0xFF232326),
    outline = Color(0xFF55555C),
    outlineVariant = Color(0xFF2E2E33),
    error = Color(0xFFFF6B6B),
)

private val LightColors = lightColorScheme(
    primary = NpRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF410004),
    background = Color(0xFFF6F6F7),
    onBackground = Color(0xFF141416),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141416),
    surfaceVariant = Color(0xFFEDEDEF),
    onSurfaceVariant = Color(0xFF5E5E66),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDEDEF),
    outline = Color(0xFF9A9AA2),
    outlineVariant = Color(0xFFE0E0E4),
    error = Color(0xFFBA1A1A),
)

private val DarkNp = NpColors(
    good = Color(0xFF3DDC84), warn = Color(0xFFFFB84D), bad = Color(0xFFFF6B6B),
    download = Color(0xFFFF4B54), upload = Color(0xFF7FB8FF),
)
private val LightNp = NpColors(
    good = Color(0xFF1E9E55), warn = Color(0xFFD98200), bad = Color(0xFFBA1A1A),
    download = Color(0xFFE5262F), upload = Color(0xFF2F6FD6),
)

val LocalNpColors = staticCompositionLocalOf { DarkNp }

private val NpTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 0.3.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.5.sp),
)

private val NpShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

object NpTheme {
    val colors: NpColors
        @Composable get() = LocalNpColors.current
}

@Composable
fun NetPulseTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalNpColors provides if (darkTheme) DarkNp else LightNp) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = NpTypography,
            shapes = NpShapes,
            content = content,
        )
    }
}
