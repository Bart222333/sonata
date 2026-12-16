package cn.sonata.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 内置 5 套 Google Material 3 主题 */
enum class AppThemeMode(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val previewBg: Color,
    val previewAccent: Color,
    val previewSurface: Color
) {
    FOREST_DARK(
        id = "forest_dark",
        displayName = "森林绿暗黑",
        subtitle = "经典低饱和森林绿 · 深炭黑",
        previewBg = Color(0xFF0D1110),
        previewAccent = Color(0xFF6FD0AE),
        previewSurface = Color(0xFF1A2420)
    ),
    DYNAMIC(
        id = "dynamic",
        displayName = "Material You",
        subtitle = "跟随系统壁纸与深浅色动态取色",
        previewBg = Color(0xFF182026),
        previewAccent = Color(0xFF8AB4F8),
        previewSurface = Color(0xFF28323B)
    ),
    GOOGLE_LIGHT(
        id = "google_light",
        displayName = "谷歌极简浅色",
        subtitle = "Pixel 清透浅灰白 · 日间舒适",
        previewBg = Color(0xFFF8FAF9),
        previewAccent = Color(0xFF1F6E54),
        previewSurface = Color(0xFFE7EFEA)
    ),
    GOOGLE_DARK(
        id = "google_dark",
        displayName = "谷歌深空蓝灰",
        subtitle = "Pixel 原生深灰 · 柔和谷歌蓝",
        previewBg = Color(0xFF111318),
        previewAccent = Color(0xFFA8C7FA),
        previewSurface = Color(0xFF1E222B)
    ),
    WARM_AMBER(
        id = "warm_amber",
        displayName = "暖岩琥珀",
        subtitle = "黑胶复古暖暗 · 低蓝光护眼",
        previewBg = Color(0xFF141210),
        previewAccent = Color(0xFFE8B878),
        previewSurface = Color(0xFF241F1A)
    );

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: FOREST_DARK
    }
}

/** 主题状态持久化（SharedPreferences + StateFlow，切换即时生效） */
object ThemeStore {
    private const val PREF_NAME = "sonata_theme_prefs"
    private const val KEY_THEME = "selected_theme_id"

    private val _mode = MutableStateFlow(AppThemeMode.FOREST_DARK)
    val mode: StateFlow<AppThemeMode> = _mode.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _mode.value = AppThemeMode.fromId(prefs.getString(KEY_THEME, null))
    }

    fun setMode(context: Context, newMode: AppThemeMode) {
        _mode.value = newMode
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, newMode.id)
            .apply()
    }
}

private val ForestDarkScheme = darkColorScheme(
    primary = Color(0xFF6FD0AE),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF1C4B3B),
    onPrimaryContainer = Color(0xFFB7F0D9),
    secondary = Color(0xFFB1CCC0),
    onSecondary = Color(0xFF1D352B),
    secondaryContainer = Color(0xFF233A32),
    onSecondaryContainer = Color(0xFFCDE8DC),
    tertiary = Color(0xFFA5CCE0),
    background = Color(0xFF0D1110),
    onBackground = Color(0xFFE3EAE7),
    surface = Color(0xFF0D1110),
    onSurface = Color(0xFFE3EAE7),
    surfaceVariant = Color(0xFF1B2421),
    onSurfaceVariant = Color(0xFF9EB0A8),
    surfaceContainerLowest = Color(0xFF080C0B),
    surfaceContainerLow = Color(0xFF141B19),
    surfaceContainer = Color(0xFF19221F),
    surfaceContainerHigh = Color(0xFF212D29),
    surfaceContainerHighest = Color(0xFF2B3833),
    outline = Color(0xFF475751),
    outlineVariant = Color(0xFF2E3B36),
    error = Color(0xFFFFB4AB)
)

private val GoogleLightScheme = lightColorScheme(
    primary = Color(0xFF1F6E54),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7EEDB),
    onPrimaryContainer = Color(0xFF072117),
    secondary = Color(0xFF4B6359),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4E8DF),
    onSecondaryContainer = Color(0xFF0D2018),
    tertiary = Color(0xFF3E6374),
    background = Color(0xFFF8FAF9),
    onBackground = Color(0xFF181C1B),
    surface = Color(0xFFF8FAF9),
    onSurface = Color(0xFF181C1B),
    surfaceVariant = Color(0xFFE5ECE8),
    onSurfaceVariant = Color(0xFF4A5550),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F5F3),
    surfaceContainer = Color(0xFFEBF0ED),
    surfaceContainerHigh = Color(0xFFE3EAE6),
    surfaceContainerHighest = Color(0xFFDCE4E0),
    outline = Color(0xFF75827C),
    outlineVariant = Color(0xFFC7D2CC),
    error = Color(0xFFBA1A1A)
)

private val GoogleDarkScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF284777),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283141),
    secondaryContainer = Color(0xFF2C3545),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Color(0xFFDEBCDF),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF1F232C),
    onSurfaceVariant = Color(0xFFA6ABB9),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C22),
    surfaceContainer = Color(0xFF1E222A),
    surfaceContainerHigh = Color(0xFF272C36),
    surfaceContainerHighest = Color(0xFF323743),
    outline = Color(0xFF565D6D),
    outlineVariant = Color(0xFF343A47),
    error = Color(0xFFFFB4AB)
)

private val WarmAmberScheme = darkColorScheme(
    primary = Color(0xFFE8B878),
    onPrimary = Color(0xFF402B07),
    primaryContainer = Color(0xFF5A3F16),
    onPrimaryContainer = Color(0xFFFFDFB3),
    secondary = Color(0xFFD8C4AA),
    onSecondary = Color(0xFF3B2F20),
    secondaryContainer = Color(0xFF3A3025),
    onSecondaryContainer = Color(0xFFF5E0C7),
    tertiary = Color(0xFFB5CCA0),
    background = Color(0xFF141210),
    onBackground = Color(0xFFEDE6DE),
    surface = Color(0xFF141210),
    onSurface = Color(0xFFEDE6DE),
    surfaceVariant = Color(0xFF241F1B),
    onSurfaceVariant = Color(0xFFB2A699),
    surfaceContainerLowest = Color(0xFF0F0D0B),
    surfaceContainerLow = Color(0xFF1C1815),
    surfaceContainer = Color(0xFF231E1A),
    surfaceContainerHigh = Color(0xFF2D2722),
    surfaceContainerHighest = Color(0xFF38312B),
    outline = Color(0xFF63584E),
    outlineVariant = Color(0xFF3D352E),
    error = Color(0xFFFFB4AB)
)

/** Google Material 3 标志性柔和圆角体系 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun isEffectiveDarkTheme(mode: AppThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (mode) {
        AppThemeMode.GOOGLE_LIGHT -> false
        AppThemeMode.DYNAMIC -> systemDark
        AppThemeMode.FOREST_DARK, AppThemeMode.GOOGLE_DARK, AppThemeMode.WARM_AMBER -> true
    }
}

@Composable
fun SonataTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val mode by ThemeStore.mode.collectAsState()
    val dark = isEffectiveDarkTheme(mode)

    val colors: ColorScheme = when (mode) {
        AppThemeMode.FOREST_DARK -> ForestDarkScheme
        AppThemeMode.GOOGLE_LIGHT -> GoogleLightScheme
        AppThemeMode.GOOGLE_DARK -> GoogleDarkScheme
        AppThemeMode.WARM_AMBER -> WarmAmberScheme
        AppThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (dark) GoogleDarkScheme else GoogleLightScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colors,
        shapes = AppShapes,
        typography = Typography(),
        content = content
    )
}
