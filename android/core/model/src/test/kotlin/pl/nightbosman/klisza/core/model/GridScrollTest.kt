package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class GridScrollTest {
    @Test fun measuredThresholdsUseRowsPerSecondAtEveryDensity() {
        for (density in GridDensity.entries) {
            val threshold = GridScroll.pauseRowsPerSecond(density)
            val tracker = GridScroll(threshold)
            tracker.sample(0.0, 1_000_000_000, false)
            assertFalse(tracker.sample((threshold - .1) / 10, 1_100_000_000, true).paused)
            assertTrue(tracker.sample(threshold / 5, 1_200_000_000, true).paused)
        }
    }

    @Test fun fastMotionPausesAndIdleImmediatelyResumesInBothDirections() {
        for (direction in listOf(-1, 1)) {
            val tracker = GridScroll(6.0)
            tracker.sample(100.0, 1_000_000_000, false)
            assertEquals(GridMotion(direction, true), tracker.sample(100.0 + direction, 1_040_000_000, true))
            assertEquals(GridMotion(direction, false), tracker.sample(100.0 + direction, 1_041_000_000, false))
        }
    }

    @Test fun slowMotionPrefetchesWithoutPauseAndIgnoresSubSampleJitter() {
        val tracker = GridScroll(6.0)
        tracker.sample(0.0, 1_000_000_000, false)
        assertEquals(GridMotion(), tracker.sample(.02, 1_008_000_000, true))
        assertEquals(GridMotion(1, false), tracker.sample(.08, 1_040_000_000, true))
        assertEquals(GridMotion(-1, false), tracker.sample(0.0, 1_080_000_000, true))
    }

    @Test fun hysteresisRequiresSustainedSlowMotionAndJumpPausesImmediately() {
        val tracker = GridScroll(6.0)
        tracker.sample(0.0, 1_000_000_000, false)
        assertTrue(tracker.sample(3.0, 1_008_000_000, true).paused)
        assertTrue(tracker.sample(3.04, 1_048_000_000, true).paused)
        assertTrue(tracker.sample(3.08, 1_088_000_000, true).paused)
        assertTrue(tracker.sample(3.12, 1_128_000_000, true).paused)
        assertFalse(tracker.sample(3.16, 1_168_000_000, true).paused)
    }

    @Test fun prefetchUsesThreeRowsOnlyAheadAndClampsAtBothEnds() {
        for (columns in listOf(4, 8, 12)) {
            assertEquals((48 until 48 + columns * 3).toList(), gridPrefetch((36..47).toList(), 100, columns, 1))
            assertEquals((35 downTo 36 - columns * 3).toList(), gridPrefetch((36..47).toList(), 100, columns, -1))
        }
        assertEquals(listOf(98, 99), gridPrefetch(listOf(95, 96, 97), 100, 4, 1))
        assertEquals(listOf(1, 0), gridPrefetch(listOf(2, 3, 4), 100, 4, -1))
        assertTrue(gridPrefetch(emptyList(), 100, 4, 1).isEmpty())
        assertTrue(gridPrefetch(listOf(2), 100, 4, 0).isEmpty())
    }

    @Test fun denserGridsAllowMoreRowsPerSecondBeforePausingColdLoads() {
        val c4 = GridScroll.pauseRowsPerSecond(GridDensity.COLS_4)
        val c8 = GridScroll.pauseRowsPerSecond(GridDensity.COLS_8)
        val c12 = GridScroll.pauseRowsPerSecond(GridDensity.COLS_12)
        assertTrue(c4 < c8 && c8 < c12)
    }
}
