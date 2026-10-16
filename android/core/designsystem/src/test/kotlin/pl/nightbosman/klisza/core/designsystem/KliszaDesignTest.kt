package pl.nightbosman.klisza.core.designsystem

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.model.ThemeMode

class KliszaDesignTest {
    @Test fun lightDefaultAndExplicitChoicesAreIndependentOfSystemTheme() {
        listOf(false, true).forEach { system ->
            assertFalse(ThemeMode.LIGHT.isDark(system))
            assertTrue(ThemeMode.DARK.isDark(system))
            assertEquals(system, ThemeMode.SYSTEM.isDark(system))
        }
    }

    @Test fun fontSizesAndWeightsFollowTheDesignScaleAndAllNumbersAreTabular() {
        val styles = listOf(KliszaTypography.displayMedium, KliszaTypography.headlineMedium,
            KliszaTypography.headlineSmall, KliszaTypography.titleLarge, KliszaTypography.titleMedium,
            KliszaTypography.titleSmall, KliszaTypography.bodyLarge, KliszaTypography.bodyMedium,
            KliszaTypography.bodySmall, KliszaTypography.labelLarge, KliszaTypography.labelMedium, KliszaTypography.labelSmall)
        val sizes = listOf(44, 28, 24, 22, 16, 14, 16, 14, 12, 14, 12, 11)
        val heights = listOf(52, 36, 32, 28, 24, 20, 24, 20, 16, 20, 16, 16)
        val weights = listOf(650, 600, 600, 600, 600, 600, 400, 400, 400, 550, 500, 550)
        styles.forEachIndexed { index, style ->
            assertEquals(sizes[index].sp, style.fontSize)
            assertEquals(heights[index].sp, style.lineHeight)
            assertEquals(FontWeight(weights[index]), style.fontWeight)
            assertEquals("tnum", style.fontFeatureSettings)
            assertNotNull(style.fontFamily)
        }
    }

    @Test fun semanticHapticsReachThePlatformFeedbackAdapter() {
        val recorded = mutableListOf<HapticFeedbackType>()
        val haptics = KliszaHaptics { recorded.add(it) }
        KliszaHaptic.entries.forEach(haptics::play)
        assertEquals(listOf(HapticFeedbackType.LongPress, HapticFeedbackType.SegmentFrequentTick,
            HapticFeedbackType.GestureThresholdActivate, HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff,
            HapticFeedbackType.SegmentFrequentTick, HapticFeedbackType.Confirm, HapticFeedbackType.Reject), recorded)
    }
}
