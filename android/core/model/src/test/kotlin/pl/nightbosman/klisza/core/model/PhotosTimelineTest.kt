package pl.nightbosman.klisza.core.model

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class PhotosTimelineTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private fun item(id: Int, date: String?) = GridMediaItem("demo-$id", "demo", id.toLong(), "demo.png",
        "demo.png", MediaType.IMAGE, 100, 1, 1000,
        date?.let { LocalDate.parse(it).atStartOfDay(zone).toInstant().toEpochMilli() }, null)
    private val items = listOf(item(0, "2026-10-18"), item(1, "2026-10-18"), item(2, "2026-10-17"),
        item(3, "2025-10-17"), item(4, null), item(5, null))

    @Test fun daysUseLocalDatesStableRangesAndUndatedLast() {
        val timeline = PhotosTimeline.create(items, GridDensity.COLS_4, zone)
        assertEquals(DateHeader.DAY, timeline.header)
        assertEquals(listOf(LocalDate.parse("2026-10-18"), LocalDate.parse("2026-10-17"),
            LocalDate.parse("2025-10-17"), null), timeline.groups.map { it.date })
        assertEquals(listOf(0, 2, 3, 4), timeline.groups.map { it.start })
        assertEquals(listOf(2, 3, 4, 6), timeline.groups.map { it.endExclusive })
        assertEquals(Long.MIN_VALUE, timeline.groups.last().key)
        assertEquals(items.indices.toList(), timeline.entries.mapNotNull { it.mediaIndex })
        items.indices.forEach { assertEquals(it, timeline.mediaIndex(timeline.gridIndex(it))) }
    }

    @Test fun bothDenseLayoutsMergeDaysButKeepYearsAndUndatedSeparate() {
        for (density in listOf(GridDensity.COLS_8, GridDensity.COLS_12)) {
            val timeline = PhotosTimeline.create(items, density, zone)
            assertEquals(DateHeader.MONTH, timeline.header)
            assertEquals(listOf(LocalDate.parse("2026-10-01"), LocalDate.parse("2025-10-01"), null),
                timeline.groups.map { it.date })
            assertEquals(listOf(0, 3, 4), timeline.groups.map { it.start })
            assertEquals(0, timeline.groupStart(2))
            assertEquals(3, timeline.groupStart(3))
        }
    }

    @Test fun timezoneAndDaylightSavingUseTheInstantInsteadOfUtcDay() {
        val utc = java.time.Instant.parse("2026-10-17T22:30:00Z").toEpochMilli()
        val row = item(0, null).copy(takenAt = utc)
        assertEquals(LocalDate.parse("2026-10-18"), PhotosTimeline.create(listOf(row), GridDensity.COLS_4, zone).groups.single().date)
        assertEquals(LocalDate.parse("2026-10-17"), PhotosTimeline.create(listOf(row), GridDensity.COLS_4, ZoneId.of("UTC")).groups.single().date)
        val repeated = listOf("2026-10-25T00:30:00Z", "2026-10-25T01:30:00Z").mapIndexed { index, time ->
            item(index, null).copy(takenAt = java.time.Instant.parse(time).toEpochMilli())
        }
        assertEquals(1, PhotosTimeline.create(repeated, GridDensity.COLS_4, zone).groups.size)
    }

    @Test fun headersAndPartialRowsCountInPrefetchWithoutBecomingMedia() {
        val timeline = PhotosTimeline.create(items, GridDensity.COLS_4, zone)
        assertEquals(listOf(0, 1, 1, 2, 3, 4, 5, 6, 7, 7), timeline.entries.map { it.row })
        assertNull(timeline.mediaIndex(0))
        assertEquals(listOf(2), timeline.prefetch(listOf(1, 2), 1))
        assertEquals(listOf(3), timeline.prefetch(listOf(8, 9), -1))
        assertTrue(timeline.prefetch(listOf(0), -1).isEmpty())
        assertTrue(timeline.prefetch(listOf(9), 1).isEmpty())
        assertTrue(timeline.prefetch(emptyList(), 1).isEmpty())
        assertTrue(timeline.prefetch(listOf(1), 0).isEmpty())
    }

    @Test fun emptyAndEntirelyUndatedListsNeedNoInventedDate() {
        assertTrue(PhotosTimeline.create(emptyList(), GridDensity.COLS_4, zone).entries.isEmpty())
        val timeline = PhotosTimeline.create(items.takeLast(2), GridDensity.COLS_12, zone)
        assertNull(timeline.groups.single().date)
        assertEquals(3, timeline.entries.size)
    }

    @Test fun monthJumpFindsFirstHeaderOrNearestVisibleMonth() {
        for (density in GridDensity.entries) {
            val timeline = PhotosTimeline.create(items, density, zone)
            assertEquals(0, timeline.groupForMonth(YearMonth.of(2026, 10))?.start)
            val older = requireNotNull(timeline.groupForMonth(YearMonth.of(2025, 12)))
            assertEquals(3, older.start)
            assertNull(timeline.mediaIndex(timeline.gridIndex(older.start) - 1))
        }
        assertNull(PhotosTimeline.create(items.takeLast(2), GridDensity.COLS_4, zone).groupForMonth(YearMonth.of(2026, 10)))
    }

    @Test fun groupedReflowKeepsChronologicalColumnsWithoutLeadingSpaces() {
        for (columns in listOf(4, 8, 12)) for (index in 0 until 100) {
            val layout = GridZoom.reflow(index, columns, 1080, 6, 700f, 800f, .5f, alignColumn = false)
            assertEquals(0, layout.leadingSlots)
            assertEquals(index, layout.scrollIndex)
            val available = 1080 - 6 * (columns - 1)
            val edge = available / columns
            assertEquals(edge, layout.edge)
            assertEquals((edge * .5f - 800f).toInt(), layout.scrollOffset)
        }
    }

    @Test fun polishMonthTitlesUseAllTwelveNominativesAndDaysUseGenitives() {
        val nominatives = listOf("Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec", "Lipiec", "Sierpień",
            "Wrzesień", "Październik", "Listopad", "Grudzień")
        val genitives = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia",
            "września", "października", "listopada", "grudnia")
        for (month in 1..12) {
            val date = LocalDate.of(2026, month, 3)
            assertEquals("${nominatives[month - 1]} 2026", PolishFormats.dateTitle("LLLL uuuu", date))
            assertEquals("3 ${genitives[month - 1]}", PolishFormats.date("d MMMM").format(date))
        }
        assertEquals("Sobota, 3 października", PolishFormats.dateTitle("EEEE, d MMMM", LocalDate.of(2026, 10, 3)))
        assertEquals("Piątek, 3 października 2025", PolishFormats.dateTitle("EEEE, d MMMM uuuu", LocalDate.of(2025, 10, 3)))
    }

    @Test fun cachedDayAndMonthBoundsHandleNullTransitionsAndSpringDst() {
        val spring = listOf("2026-03-29T00:30:00Z", "2026-03-29T21:59:59Z", "2026-03-29T22:00:00Z")
            .mapIndexed { i, t -> item(i, null).copy(takenAt = java.time.Instant.parse(t).toEpochMilli()) }
        val interleaved = listOf(spring[0], item(9, null), spring[1], spring[2])
        val day = PhotosTimeline.create(interleaved, GridDensity.COLS_4, zone)
        assertEquals(listOf(LocalDate.parse("2026-03-29"), null, LocalDate.parse("2026-03-29"), LocalDate.parse("2026-03-30")),
            day.groups.map { it.date })
        val month = PhotosTimeline.create(interleaved, GridDensity.COLS_8, zone)
        assertEquals(listOf(LocalDate.parse("2026-03-01"), null, LocalDate.parse("2026-03-01")),
            month.groups.map { it.date })
    }
}
