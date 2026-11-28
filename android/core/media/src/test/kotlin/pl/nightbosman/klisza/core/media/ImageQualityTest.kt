package pl.nightbosman.klisza.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageQualityTest {
    @Test fun meanBrightnessUsesLumaAndCompositesTransparency() {
        val quality = ImageQuality.measure(intArrayOf(0xff000000.toInt(), 0, 0xffff0000.toInt()), 3, 1)
        assertEquals((0.0 + 0.5 + 0.2126) / 3, quality.meanBrightness, 1e-9)
        assertNull(quality.laplacianVariance)
    }

    @Test fun laplacianMeasuresVarianceOfInteriorResponses() {
        val pixels = IntArray(12) { 0xff000000.toInt() }.apply { this[5] = -1 }
        val quality = ImageQuality.measure(pixels, 4, 3)
        assertEquals(1.0 / 12, quality.meanBrightness, 1e-9)
        assertEquals(406406.25, requireNotNull(quality.laplacianVariance), 1e-6)
        assertEquals(0.0, ImageQuality.measure(IntArray(9) { -1 }, 3, 3).laplacianVariance)
    }
}
