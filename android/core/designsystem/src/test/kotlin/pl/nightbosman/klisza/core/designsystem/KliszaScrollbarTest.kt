package pl.nightbosman.klisza.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KliszaScrollbarTest {
    @Test fun nonScrollableContentDisablesIndicator() {
        assertFalse(ScrollbarGeometry.fromScroll(0, 0, 800).canScroll)
        assertFalse(ScrollbarGeometry.fromScroll(0, Int.MAX_VALUE, 800).canScroll)
        assertFalse(ScrollbarGeometry.fromIndexed(0, 0, 0, 0, 100f, 800).canScroll)
        assertFalse(ScrollbarGeometry.fromIndexed(0, 0, 4, 4, 100f, 800, canScrollBackward = false, canScrollForward = false).canScroll)
    }

    @Test fun scrollStateMapsProgressAndClampsThumbFraction() {
        val start = ScrollbarGeometry.fromScroll(0, 2000, 1000)
        val middle = ScrollbarGeometry.fromScroll(1000, 2000, 1000)
        val end = ScrollbarGeometry.fromScroll(2000, 2000, 1000)
        assertTrue(start.canScroll)
        assertEquals(0f, start.fraction, 1e-4f)
        assertEquals(0.5f, middle.fraction, 1e-4f)
        assertEquals(1f, end.fraction, 1e-4f)
        assertEquals(1000f / 3000f, start.thumbFraction, 1e-4f)

        val huge = ScrollbarGeometry.fromScroll(5000, 100_000, 500)
        assertEquals(0.08f, huge.thumbFraction, 1e-4f)
        val short = ScrollbarGeometry.fromScroll(50, 100, 1000)
        assertEquals(0.42f, short.thumbFraction, 1e-4f)
    }

    @Test fun gridAndListIndexedMetricsPinEndsCleanly() {
        val top = ScrollbarGeometry.fromIndexed(0, 0, 12, 120, 200f, 1000, columns = 3,
            canScrollBackward = false, canScrollForward = true)
        val mid = ScrollbarGeometry.fromIndexed(60, 0, 12, 120, 200f, 1000, columns = 3,
            canScrollBackward = true, canScrollForward = true)
        val bottom = ScrollbarGeometry.fromIndexed(108, 100, 12, 120, 200f, 1000, columns = 3,
            canScrollBackward = true, canScrollForward = false)
        assertEquals(0f, top.fraction, 1e-4f)
        assertTrue(mid.fraction in 0.45f..0.65f)
        assertEquals(1f, bottom.fraction, 1e-4f)
    }
}
