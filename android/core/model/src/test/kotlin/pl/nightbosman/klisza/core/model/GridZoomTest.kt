package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class GridZoomTest {
    @Test fun thresholdsSelectAdjacentLevelsAndRespectBounds() {
        assertNull(GridZoom.target(GridDensity.COLS_8, .81f))
        assertNull(GridZoom.target(GridDensity.COLS_8, 1.24f))
        assertEquals(GridDensity.COLS_12, GridZoom.target(GridDensity.COLS_8, .8f))
        assertEquals(GridDensity.COLS_4, GridZoom.target(GridDensity.COLS_8, 1.25f))
        assertEquals(GridDensity.COLS_8, GridZoom.target(GridDensity.COLS_4, .1f))
        assertNull(GridZoom.target(GridDensity.COLS_4, 2f))
        assertNull(GridZoom.target(GridDensity.COLS_12, .5f))
        listOf(Float.NaN, Float.POSITIVE_INFINITY, 0f, -1f).forEach { assertNull(GridZoom.target(GridDensity.COLS_8, it)) }
    }

    @Test fun reflowKeepsTheSameItemInTheColumnAndAtTheFingerHeight() {
        for (columns in listOf(4, 8, 12)) for (index in listOf(0, 1, 137, 9999)) {
            for (column in 0 until columns) {
                val x = (column + .5f) * 1080 / columns
                val result = GridZoom.reflow(index, columns, 1080, 5, x, 700f, .3f)
                assertEquals(column, result.scrollIndex % columns)
                assertEquals(index, result.scrollIndex - result.leadingSlots)
                assertTrue(result.leadingSlots in 0 until columns)
                assertEquals(700f, -result.scrollOffset + .3f * result.edge, .51f)
            }
        }
    }

    @Test fun leftoverPixelsDoNotWidenAColumnAndOutOfBoundsFingersStayValid() {
        val first = GridZoom.reflow(99, 12, 1080, 5, -10f, 0f, -2f)
        val last = GridZoom.reflow(99, 12, 1080, 5, 2000f, 1500f, 2f)
        assertEquals(0, first.scrollIndex % 12)
        assertEquals(11, last.scrollIndex % 12)
        assertEquals(85, first.edge)
        assertEquals(85, last.edge)
        assertEquals(0, first.scrollOffset)
        assertEquals(-1415, last.scrollOffset)
    }
}
