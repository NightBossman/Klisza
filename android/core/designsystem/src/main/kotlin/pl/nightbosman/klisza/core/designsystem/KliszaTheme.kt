package pl.nightbosman.klisza.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import pl.nightbosman.klisza.core.model.ThemeMode

fun ThemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> systemDark
}

fun wallpaperColorsAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KliszaTheme(themeMode: ThemeMode = ThemeMode.LIGHT, dynamicColors: Boolean = false,
    content: @Composable () -> Unit) {
    val darkTheme = themeMode.isDark(isSystemInDarkTheme())
    val context = LocalContext.current
    val scheme = remember(darkTheme, dynamicColors, context) {
        val wallpaper = if (dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else null
        kliszaColorScheme(darkTheme, wallpaper)
    }
    val animationsEnabled = systemAnimationsEnabled()
    CompositionLocalProvider(LocalKliszaAnimationsEnabled provides animationsEnabled) {
        MaterialExpressiveTheme(
            colorScheme = scheme, motionScheme = KliszaMotionScheme,
            shapes = KliszaShapes.material, typography = KliszaTypography, content = { MenuScrimHost(content) },
        )
    }
}
