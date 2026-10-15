package pl.nightbosman.klisza.core.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val instrumentSans = FontFamily(Font(R.font.instrument_sans))
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val onboardingHeading = FontFamily(Font(R.font.instrument_sans, weight = FontWeight(650),
    variationSettings = FontVariation.Settings(FontVariation.width(80f), FontVariation.weight(650))))
private val baseTypography = Typography()
private val typography = Typography(
    displayLarge = baseTypography.displayLarge.copy(fontFamily = instrumentSans),
    displayMedium = baseTypography.displayMedium.copy(fontFamily = onboardingHeading, fontWeight = FontWeight(650),
        fontSize = 44.sp, lineHeight = 52.sp),
    displaySmall = baseTypography.displaySmall.copy(fontFamily = instrumentSans),
    headlineLarge = baseTypography.headlineLarge.copy(fontFamily = instrumentSans),
    headlineMedium = baseTypography.headlineMedium.copy(fontFamily = instrumentSans),
    headlineSmall = baseTypography.headlineSmall.copy(fontFamily = instrumentSans),
    titleLarge = baseTypography.titleLarge.copy(fontFamily = instrumentSans),
    titleMedium = baseTypography.titleMedium.copy(fontFamily = instrumentSans),
    titleSmall = baseTypography.titleSmall.copy(fontFamily = instrumentSans),
    bodyLarge = baseTypography.bodyLarge.copy(fontFamily = instrumentSans),
    bodyMedium = baseTypography.bodyMedium.copy(fontFamily = instrumentSans),
    bodySmall = baseTypography.bodySmall.copy(fontFamily = instrumentSans),
    labelLarge = baseTypography.labelLarge.copy(fontFamily = instrumentSans),
    labelMedium = baseTypography.labelMedium.copy(fontFamily = instrumentSans),
    labelSmall = baseTypography.labelSmall.copy(fontFamily = instrumentSans),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KliszaTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF8A4F00),
            primaryContainer = Color(0xFFFFDDB8),
            onPrimaryContainer = Color(0xFF2C1700),
            onSurfaceVariant = Color(0xFF4A4741),
            outlineVariant = Color(0xFFCBC6BD),
            background = Color(0xFFFAFAF7),
            surface = Color(0xFFFAFAF7),
            onSurface = Color(0xFF1C1B19),
        ),
        typography = typography,
        content = content,
    )
}
