package pl.nightbosman.klisza.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalTextApi::class)
private fun instrumentStyle(size: Int, height: Int, weight: Int, width: Int) = TextStyle(
    fontFamily = FontFamily(Font(R.font.instrument_sans, weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.width(width.toFloat()), FontVariation.weight(weight)))),
    fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = height.sp,
    fontFeatureSettings = "tnum", letterSpacing = 0.sp,
)

private val regularTypography = Typography(
    displayLarge = instrumentStyle(44, 52, 650, 80),
    displayMedium = instrumentStyle(44, 52, 650, 80),
    displaySmall = instrumentStyle(28, 36, 600, 88),
    headlineLarge = instrumentStyle(28, 36, 600, 88),
    headlineMedium = instrumentStyle(28, 36, 600, 88),
    headlineSmall = instrumentStyle(24, 32, 600, 90),
    titleLarge = instrumentStyle(22, 28, 600, 92),
    titleMedium = instrumentStyle(16, 24, 600, 96),
    titleSmall = instrumentStyle(14, 20, 600, 96),
    bodyLarge = instrumentStyle(16, 24, 400, 100),
    bodyMedium = instrumentStyle(14, 20, 400, 100),
    bodySmall = instrumentStyle(12, 16, 400, 100),
    labelLarge = instrumentStyle(14, 20, 550, 96),
    labelMedium = instrumentStyle(12, 16, 500, 96),
    labelSmall = instrumentStyle(11, 16, 550, 96),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val KliszaTypography = regularTypography.copy(
    displayLargeEmphasized = regularTypography.displayLarge,
    displayMediumEmphasized = regularTypography.displayMedium,
    displaySmallEmphasized = regularTypography.displaySmall,
    headlineLargeEmphasized = regularTypography.headlineLarge,
    headlineMediumEmphasized = regularTypography.headlineMedium,
    headlineSmallEmphasized = regularTypography.headlineSmall,
    titleLargeEmphasized = regularTypography.titleLarge,
    titleMediumEmphasized = regularTypography.titleMedium,
    titleSmallEmphasized = regularTypography.titleSmall,
    bodyLargeEmphasized = regularTypography.bodyLarge,
    bodyMediumEmphasized = regularTypography.bodyMedium,
    bodySmallEmphasized = regularTypography.bodySmall,
    labelLargeEmphasized = regularTypography.labelLarge,
    labelMediumEmphasized = regularTypography.labelMedium,
    labelSmallEmphasized = regularTypography.labelSmall,
)
