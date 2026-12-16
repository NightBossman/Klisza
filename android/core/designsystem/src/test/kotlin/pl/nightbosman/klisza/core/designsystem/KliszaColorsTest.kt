package pl.nightbosman.klisza.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class KliszaColorsTest {
    private fun colors(scheme: ColorScheme): Map<String, Color> = scheme.javaClass.methods
        .filter { it.name.startsWith("get") && it.name.contains('-') && it.parameterCount == 0 && it.returnType == Long::class.javaPrimitiveType }
        .associate { it.name.substringBefore('-').removePrefix("get").replaceFirstChar { c -> c.lowercase() } to
            Color((it.invoke(scheme) as Long).toULong()) }

    private fun contrast(foreground: Color, background: Color): Double {
        val a = foreground.luminance().toDouble()
        val b = background.luminance().toDouble()
        return (maxOf(a, b) + .05) / (minOf(a, b) + .05)
    }

    @Test fun palettesMatchEveryRoleInTheDesignContract() {
        val root = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .first { File(it, "docs/DESIGN.md").isFile }
        val rows = Regex("\\| (\\w+) \\| `#([0-9A-F]{6})` \\| `#([0-9A-F]{6})` \\|")
            .findAll(File(root, "docs/DESIGN.md").readText()).toList()
        assertEquals(32, rows.size)
        listOf(false, true).forEach { dark ->
            val actual = colors(kliszaColorScheme(dark))
            rows.forEach { row ->
                val expected = Color(0xFF000000 or row.groupValues[if (dark) 3 else 2].toLong(16))
                assertEquals("${row.groupValues[1]} dark=$dark", expected, actual[row.groupValues[1]])
            }
        }
    }

    @Test fun allTextPairsMeetNormalTextContrastAndIconsMeetThreeToOne() {
        listOf(false, true).forEach { dark ->
            val scheme = kliszaColorScheme(dark)
            val tokens = colors(scheme)
            val textPairs = listOf("primary", "primaryContainer", "secondary", "secondaryContainer",
                "tertiary", "tertiaryContainer", "error", "errorContainer", "background", "surface")
                .map { it to "on" + it.replaceFirstChar { c -> c.uppercase() } } +
                listOf("inverseSurface" to "inverseOnSurface", "inverseSurface" to "inversePrimary")
            textPairs.forEach { (background, foreground) ->
                val ratio = contrast(tokens.getValue(foreground), tokens.getValue(background))
                assertTrue("$foreground/$background dark=$dark: $ratio", ratio >= 4.5)
            }
            tokens.filterKeys { it.startsWith("surface") && it != "surfaceTint" }.forEach { (name, background) ->
                listOf(scheme.onSurface, scheme.onSurfaceVariant).forEach { foreground ->
                    assertTrue("text/$name dark=$dark", contrast(foreground, background) >= 4.5)
                }
            }
            assertTrue(contrast(scheme.outline, scheme.surface) >= 3.0)
            assertTrue(contrast(KliszaSpecialColors.connected(dark), scheme.surface) >= 3.0)
            assertTrue(contrast(KliszaSpecialColors.addedToday(dark), scheme.surface) >= 4.5)
            val viewer = KliszaSpecialColors.viewer(dark)
            if (!dark) assertTrue(viewer.background == scheme.background)
            assertTrue(contrast(viewer.content, viewer.background) >= 4.5)
            assertTrue(contrast(viewer.secondary.compositeOver(viewer.background), viewer.background) >= 4.5)
            assertNotEquals(KliszaBrand.lamp, scheme.error)
        }
        assertTrue(contrast(KliszaSpecialColors.viewerContent, KliszaSpecialColors.viewerBackground) >= 4.5)
        val audioScrim = KliszaSpecialColors.viewerAudioScrim.compositeOver(Color.White)
        assertTrue(contrast(KliszaSpecialColors.viewerContent, audioScrim) >= 3.0)
        val noAudioScrim = KliszaSpecialColors.viewerScrimBottom.compositeOver(Color.White)
        assertTrue(contrast(KliszaSpecialColors.viewerAudioUnavailable, noAudioScrim) >= 3.0)
        assertTrue(contrast(KliszaSpecialColors.darkroomContent, KliszaBrand.darkroom) >= 4.5)
        assertTrue(contrast(KliszaSpecialColors.darkroomSecondary, KliszaBrand.darkroom) >= 4.5)
    }

    @Test fun wallpaperCanOnlyReplaceAccentFamilies() {
        val wallpaper = lightColorScheme(primary = Color.Cyan, surface = Color.Magenta,
            error = Color.Blue, surfaceTint = Color.Green)
        listOf(false, true).forEach { dark ->
            val base = colors(kliszaColorScheme(dark))
            val dynamic = colors(kliszaColorScheme(dark, wallpaper))
            val source = colors(wallpaper)
            assertEquals(base.keys, dynamic.keys)
            base.forEach { (name, color) ->
                val accent = listOf("primary", "secondary", "tertiary").any { name.contains(it, ignoreCase = true) }
                assertEquals(name, if (accent) source.getValue(name) else color, dynamic.getValue(name))
            }
        }
    }
}
