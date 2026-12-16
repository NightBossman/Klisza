package pl.nightbosman.klisza.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

object KliszaBrand {
    val paper = Color(0xFFFAFAF7)
    val silver = Color(0xFF1C1B19)
    val mask = Color(0xFFEE9233)
    val maskLight = Color(0xFFF7B464)
    val ink = Color(0xFF22180F)
    val lamp = Color(0xFFF2542D)
    val darkroom = Color(0xFF120D0C)
    val glow = Color(0xFF4A150C)
}

object KliszaSpecialColors {
    val viewerBackground = Color.Black
    val viewerContent = Color.White
    val viewerSecondary = Color(0xCCFFFFFF)
    val viewerScrimTop = Color(0x8C000000)
    val viewerScrimBottom = Color(0xA6000000)
    val viewerAudioScrim = Color(0x6C000000)
    val viewerAudioUnavailable = Color(0xFFB3B3B3)
    val badgeContent = Color.White
    /** Blurred along the badge outline only, so photo corners stay undarkened. */
    val badgeHalo = Color(0x99000000)
    val darkroomContent = Color(0xFFF3E9E2)
    val darkroomSecondary = Color(0xFFC9BDB4)
    val darkroomIdleGlow = KliszaBrand.lamp.copy(alpha = .14f)
    val darkroomSendingGlow = KliszaBrand.lamp.copy(alpha = .32f)
    fun connected(darkTheme: Boolean) = if (darkTheme) Color(0xFF73CC94) else Color(0xFF2E8B57)
    /** The connected green; in the light theme one shade darker, because 12 sp text needs 4.5:1 on surface. */
    fun addedToday(darkTheme: Boolean) = if (darkTheme) Color(0xFF73CC94) else Color(0xFF257A4B)
    fun viewer(darkTheme: Boolean) = if (darkTheme) darkViewer else lightViewer
    private val darkViewer = ViewerColors(viewerBackground, viewerContent, viewerSecondary, viewerScrimTop, viewerScrimBottom)
    private val lightViewer = ViewerColors(KliszaBrand.paper, KliszaBrand.silver, Color(0xCC1C1B19),
        Color(0x8CFAFAF7), Color(0xA6FAFAF7))
}

/** The Viewer's surroundings follow the theme; controls drawn on a video keep their dark chips in both themes. */
@Immutable
class ViewerColors(val background: Color, val content: Color, val secondary: Color, val scrimTop: Color, val scrimBottom: Color)

@Composable
@ReadOnlyComposable
fun kliszaViewerColors(): ViewerColors = KliszaSpecialColors.viewer(MaterialTheme.colorScheme.background.luminance() < .5f)

fun kliszaColorScheme(darkTheme: Boolean, wallpaper: ColorScheme? = null): ColorScheme {
    val base = if (darkTheme) darkColorScheme(
        primary = Color(0xFFFFB868),
        onPrimary = Color(0xFF4A2800),
        primaryContainer = Color(0xFF693C00),
        onPrimaryContainer = Color(0xFFFFDDB8),
        secondary = Color(0xFFD6C3B3),
        onSecondary = Color(0xFF3A2E24),
        secondaryContainer = Color(0xFF52453A),
        onSecondaryContainer = Color(0xFFF2E1D2),
        tertiary = Color(0xFFA6CEC9),
        onTertiary = Color(0xFF0A3633),
        tertiaryContainer = Color(0xFF264D49),
        onTertiaryContainer = Color(0xFFC2EAE5),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF15120F),
        onBackground = Color(0xFFECE6E0),
        surface = Color(0xFF15120F),
        surfaceDim = Color(0xFF15120F),
        surfaceBright = Color(0xFF3C3834),
        surfaceContainerLowest = Color(0xFF100D0B),
        surfaceContainerLow = Color(0xFF1D1A17),
        surfaceContainer = Color(0xFF221E1B),
        surfaceContainerHigh = Color(0xFF2C2825),
        surfaceContainerHighest = Color(0xFF37332F),
        surfaceVariant = Color(0xFF37332F),
        onSurface = Color(0xFFECE6E0),
        onSurfaceVariant = Color(0xFFCFC7BD),
        outline = Color(0xFF989087),
        outlineVariant = Color(0xFF4A4741),
        inverseSurface = Color(0xFFECE6E0),
        inverseOnSurface = Color(0xFF322F2B),
        inversePrimary = Color(0xFF8A4F00),
        surfaceTint = Color(0xFFFFB868),
        scrim = Color(0xFF000000),
        primaryFixed = Color(0xFFFFDDB8),
        primaryFixedDim = Color(0xFFFFB868),
        onPrimaryFixed = Color(0xFF2C1700),
        onPrimaryFixedVariant = Color(0xFF693C00),
        secondaryFixed = Color(0xFFF2E1D2),
        secondaryFixedDim = Color(0xFFD6C3B3),
        onSecondaryFixed = Color(0xFF241A11),
        onSecondaryFixedVariant = Color(0xFF52453A),
        tertiaryFixed = Color(0xFFC2EAE5),
        tertiaryFixedDim = Color(0xFFA6CEC9),
        onTertiaryFixed = Color(0xFF00201E),
        onTertiaryFixedVariant = Color(0xFF264D49),
    ) else lightColorScheme(
        primary = Color(0xFF8A4F00),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDDB8),
        onPrimaryContainer = Color(0xFF2C1700),
        secondary = Color(0xFF6B5E52),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF2E1D2),
        onSecondaryContainer = Color(0xFF241A11),
        tertiary = Color(0xFF3F6561),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFC2EAE5),
        onTertiaryContainer = Color(0xFF00201E),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFFAFAF7),
        onBackground = Color(0xFF1C1B19),
        surface = Color(0xFFFAFAF7),
        surfaceDim = Color(0xFFDBDAD6),
        surfaceBright = Color(0xFFFAFAF7),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF4F4F1),
        surfaceContainer = Color(0xFFEEEEEB),
        surfaceContainerHigh = Color(0xFFE8E8E5),
        surfaceContainerHighest = Color(0xFFE3E2DF),
        surfaceVariant = Color(0xFFE3E2DF),
        onSurface = Color(0xFF1C1B19),
        onSurfaceVariant = Color(0xFF4A4741),
        outline = Color(0xFF7B776F),
        outlineVariant = Color(0xFFCBC6BD),
        inverseSurface = Color(0xFF31302D),
        inverseOnSurface = Color(0xFFF3F0EB),
        inversePrimary = Color(0xFFFFB868),
        surfaceTint = Color(0xFF8A4F00),
        scrim = Color(0xFF000000),
        primaryFixed = Color(0xFFFFDDB8),
        primaryFixedDim = Color(0xFFFFB868),
        onPrimaryFixed = Color(0xFF2C1700),
        onPrimaryFixedVariant = Color(0xFF693C00),
        secondaryFixed = Color(0xFFF2E1D2),
        secondaryFixedDim = Color(0xFFD6C3B3),
        onSecondaryFixed = Color(0xFF241A11),
        onSecondaryFixedVariant = Color(0xFF52453A),
        tertiaryFixed = Color(0xFFC2EAE5),
        tertiaryFixedDim = Color(0xFFA6CEC9),
        onTertiaryFixed = Color(0xFF00201E),
        onTertiaryFixedVariant = Color(0xFF264D49),
    )
    return if (wallpaper == null) base else base.copy(
        primary = wallpaper.primary,
        onPrimary = wallpaper.onPrimary,
        primaryContainer = wallpaper.primaryContainer,
        onPrimaryContainer = wallpaper.onPrimaryContainer,
        secondary = wallpaper.secondary,
        onSecondary = wallpaper.onSecondary,
        secondaryContainer = wallpaper.secondaryContainer,
        onSecondaryContainer = wallpaper.onSecondaryContainer,
        tertiary = wallpaper.tertiary,
        onTertiary = wallpaper.onTertiary,
        tertiaryContainer = wallpaper.tertiaryContainer,
        onTertiaryContainer = wallpaper.onTertiaryContainer,
        inversePrimary = wallpaper.inversePrimary,
        primaryFixed = wallpaper.primaryFixed,
        primaryFixedDim = wallpaper.primaryFixedDim,
        onPrimaryFixed = wallpaper.onPrimaryFixed,
        onPrimaryFixedVariant = wallpaper.onPrimaryFixedVariant,
        secondaryFixed = wallpaper.secondaryFixed,
        secondaryFixedDim = wallpaper.secondaryFixedDim,
        onSecondaryFixed = wallpaper.onSecondaryFixed,
        onSecondaryFixedVariant = wallpaper.onSecondaryFixedVariant,
        tertiaryFixed = wallpaper.tertiaryFixed,
        tertiaryFixedDim = wallpaper.tertiaryFixedDim,
        onTertiaryFixed = wallpaper.onTertiaryFixed,
        onTertiaryFixedVariant = wallpaper.onTertiaryFixedVariant,
    )
}
