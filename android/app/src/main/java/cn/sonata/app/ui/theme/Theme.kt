package cn.sonata.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Musiver-inspired palette: deep near-black backgrounds with a vivid accent.
val Green40 = Color(0xFF1DB954)
val Green80 = Color(0xFF4AE68A)
val Green90 = Color(0xFF7CF2AE)

val SurfaceDark = Color(0xFF121212)
val SurfaceContainerDark = Color(0xFF1E1E1E)
val SurfaceHighDark = Color(0xFF262626)
val OutlineDark = Color(0xFF3A3A3A)

val SurfaceLight = Color(0xFFF7F7F7)
val SurfaceContainerLight = Color(0xFFFFFFFF)
val SurfaceHighLight = Color(0xFFECECEC)

private val DarkColors = darkColorScheme(
    primary = Green80,
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF00522B),
    onPrimaryContainer = Green90,
    secondary = Color(0xFFB8CDBD),
    surface = SurfaceDark,
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = Color(0xFFB5B5B5),
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceHighDark,
    outline = OutlineDark,
    background = Color(0xFF0E0E0E),
    onBackground = Color(0xFFE6E6E6),
    error = Color(0xFFCF6679)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0A7C38),
    onPrimary = Color.White,
    surface = SurfaceLight,
    surfaceVariant = SurfaceContainerLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceHighLight,
    background = Color(0xFFFBFBFB),
)

val AppShapes = Shapes()

@Composable
fun SonataTheme(
    // 音乐 App 统一深色质感（Musiver 风格）；后续可在设置里跟随系统。
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        shapes = AppShapes,
        typography = Typography(),
        content = content
    )
}