package pl.nightbosman.klisza.core.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

private val instrumentSans = FontFamily(Font(R.font.instrument_sans))
private val baseTypography = Typography()
private val typography = Typography(
    displayLarge = baseTypography.displayLarge.copy(fontFamily = instrumentSans),
    displayMedium = baseTypography.displayMedium.copy(fontFamily = instrumentSans),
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
            background = Color(0xFFFAFAF7),
            surface = Color(0xFFFAFAF7),
            onSurface = Color(0xFF1C1B19),
        ),
        typography = typography,
        content = content,
    )
}
