package com.boycovd.quickworkout.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val NeonCyan = Color(0xFF00E5FF)
val NeonMint = Color(0xFF69F0AE)
val BackgroundDark = Color(0xFF121212)
val SurfaceDark = Color(0xFF1E1E1E)
val SurfaceElevated = Color(0xFF262626)
val MutedText = Color(0xFF9AA0A6)

private val DarkColors = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF001619),
    primaryContainer = Color(0xFF004D59),
    onPrimaryContainer = Color(0xFFB8F7FF),
    secondary = NeonMint,
    onSecondary = Color(0xFF00251A),
    background = BackgroundDark,
    onBackground = Color(0xFFF2F4F5),
    surface = SurfaceDark,
    onSurface = Color(0xFFF2F4F5),
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = MutedText,
    error = Color(0xFFFF5252),
    onError = Color(0xFFFFFFFF),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00838F),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF009E73),
    background = Color(0xFFF7F9FA),
    surface = Color(0xFFFFFFFF),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 52.sp, lineHeight = 56.sp),
    displayMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

val LocalGlassDesign = compositionLocalOf { false }

@Composable
fun QuickWorkoutTheme(
    darkTheme: Boolean = true,
    glassDesign: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalGlassDesign provides glassDesign) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
