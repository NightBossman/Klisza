package pl.nightbosman.klisza.core.model

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class PhotosScrollTest {
    @Test fun flatGeometryIncludesLeadingSlotsAndPartialRowsAtAllDensitiesWithoutYears() {
        for (density in GridDensity.entries) for (slots in listOf(0, density.columns - 1)) {
            val count = 101
            val scroll = PhotosScroll(null, 90, 72, 2, itemCount = count, columns = density.columns, leadingSlots = slots)
            assertEquals(((count + slots + density.columns - 1) / density.columns) * 92f - 2f, scroll.height, 0f)
            assertTrue(scroll.years(100).isEmpty())
            for (step in 0..100) {
                val target = scroll.target(step / 100f, 100)
                assertTrue(target.index in 0 until count + slots)
                assertEquals(step / 100f, scroll.fraction(target.index, target.offset, 100), .01f)
            }
        }
        val empty = PhotosScroll(null, 90, 72, 2)
        assertEquals(PhotosScrollTarget(0, 0), empty.target(1f, 100))
        assertEquals(0f, empty.fraction(0, 0, 100), 0f)
    }
    private val zone = ZoneId.of("Europe/Warsaw")
    private fun timeline(density: GridDensity, count: Int = 100) = PhotosTimeline.create((0 until count).map { index ->
        GridMediaItem("demo-$index", "demo", index.toLong(), "demo.png", "demo.png", MediaType.IMAGE,
            100, 1, 1000, if (index >= 90) null else LocalDate.of(2026 - index / 30, 10, 18)
                .atStartOfDay(zone).toInstant().toEpochMilli(), null)
    }, density, zone)

    @Test fun geometryIncludesHeadersPartialRowsAndSpacingAtEveryDensity() {
        for (density in GridDensity.entries) {
            val timeline = timeline(density)
            val scroll = PhotosScroll(timeline, 90, 72, 2)
            val mediaRows = timeline.entries.filter { it.mediaIndex != null }.distinctBy { it.row }.size
            assertEquals(timeline.groups.size * 74f + mediaRows * 92f - 2f, scroll.height, 0f)
            assertEquals(PhotosScrollTarget(0, 0), scroll.target(-1f, 100))
            for (step in 0..100) {
                val target = scroll.target(step / 100f, 100)
                assertEquals(step / 100f, scroll.fraction(target.index, target.offset, 100), .005f)
            }
            val end = scroll.target(2f, 100)
            assertEquals(1f, scroll.fraction(end.index, end.offset, 100), .005f)
            assertNull(timeline.groups[timeline.entries[end.index].groupIndex].date)
        }
    }
    @Test fun yearMarkersUseGroupPositionsWithoutInventingUndatedYears() {
        val scroll = PhotosScroll(timeline(GridDensity.COLS_12), 90, 72, 2)
        assertEquals(listOf(2026, 2025, 2024), scroll.years(100).map { it.year })
        val positions = scroll.years(100).map { it.position }
        assertEquals(0f, positions.first(), 0f)
        assertTrue(positions.zipWithNext().all { (a, b) -> a < b })
    }
    @Test fun emptyAndShortContentCannotScrollOrDivideByZero() {
        for (count in listOf(0, 1)) {
            val scroll = PhotosScroll(timeline(GridDensity.COLS_4, count), 90, 72, 2)
            assertEquals(0f, scroll.extent(200), 0f)
            assertEquals(0f, scroll.fraction(0, 100, 200), 0f)
            assertEquals(PhotosScrollTarget(0, 0), scroll.target(1f, 200))
            assertTrue(scroll.years(200).isEmpty())
        }
    }
    @Test fun rowStartIsSharedByAllColumnsAndLargeOffsetsStayBounded() {
        val timeline = timeline(GridDensity.COLS_12)
        val scroll = PhotosScroll(timeline, 90, 72, 2)
        assertEquals(scroll.fraction(1, 30, 100), scroll.fraction(12, 30, 100), 0f)
        assertEquals(1f, scroll.fraction(timeline.entries.lastIndex, Int.MAX_VALUE, 100), 0f)
    }
    @Test fun measuredWrappedHeadersAdjustPositionsWithoutMovingTheBeginning() {
        val timeline = timeline(GridDensity.COLS_4)
        val normal = PhotosScroll(timeline, 90, 72, 2)
        val wrapped = PhotosScroll(timeline, 90, 72, 2, mapOf(timeline.groups.first().key to 120))
        assertEquals(normal.height + 48f, wrapped.height, 0f)
        assertEquals(PhotosScrollTarget(0, 0), wrapped.target(0f, 100))
        val target = wrapped.target(.5f, 100)
        assertEquals(.5f, wrapped.fraction(target.index, target.offset, 100), .005f)
    }
}
