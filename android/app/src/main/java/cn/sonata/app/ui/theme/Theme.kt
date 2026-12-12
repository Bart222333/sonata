package cn.sonata.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 低饱和森林绿主题：深炭黑底配合克制的森林绿点缀
val ForestGreen = Color(0xFF4E9A7E)
val ForestGreenLight = Color(0xFFA8DEC9)
val ForestContainer = Color(0xFF214438)

val SurfaceDark = Color(0xFF121715)
val SurfaceContainerDark = Color(0xFF1A221F)
val SurfaceHighDark = Color(0xFF222D29)
val OutlineDark = Color(0xFF32423C)

val SurfaceLight = Color(0xFFF7F7F7)
val SurfaceContainerLight = Color(0xFFFFFFFF)
val SurfaceHighLight = Color(0xFFECECEC)

private val DarkColors = darkColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = ForestContainer,
    onPrimaryContainer = ForestGreenLight,
    secondary = Color(0xFF9EB0A8),
    secondaryContainer = ForestContainer,
    onSecondaryContainer = ForestGreenLight,
    surface = SurfaceDark,
    onSurface = Color(0xFFE4EAE7),
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = Color(0xFF9EB0A8),
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceHighDark,
    outline = OutlineDark,
    background = Color(0xFF0D1110),
    onBackground = Color(0xFFE4EAE7),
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