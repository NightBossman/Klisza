package pl.nightbosman.klisza.photos

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.nextViewerIndexAfterRemoval

class GridStartupTest {
    @Test fun gridLayoutBuildsIndexAndDateTimelineOnlyForDateSort() {
        val items = listOf(
            item("a", 1_700_100_000_000L),
            item("b", 1_700_050_000_000L),
            item("c", null),
        )
        val dated = buildGridLayout(items, MediaSort(SortField.DATE, SortDirection.DESCENDING), GridDensity.COLS_4, ZoneOffset.UTC)
        assertEquals(mapOf("a" to 0, "b" to 1, "c" to 2), dated.positions)
        assertNotNull(dated.timeline)
        assertEquals(3, dated.timeline!!.entries.count { it.mediaIndex != null })

        val named = buildGridLayout(items, MediaSort(SortField.NAME, SortDirection.ASCENDING), GridDensity.COLS_4, ZoneOffset.UTC)
        assertEquals(mapOf("a" to 0, "b" to 1, "c" to 2), named.positions)
        assertNull(named.timeline)
    }

    @Test fun initialPhotosLimitScalesWithGridDensity() {
        assertTrue(initialPhotosLimit(GridDensity.COLS_4) < initialPhotosLimit(GridDensity.COLS_8))
        assertTrue(initialPhotosLimit(GridDensity.COLS_8) < initialPhotosLimit(GridDensity.COLS_12))
    }

    @Test fun photosStateEqualityTracksPrecomputedLayoutIdentity() {
        val items = listOf(item("a", 1_700_100_000_000L))
        val first = buildGridLayout(items, MediaSort(), GridDensity.COLS_4, ZoneOffset.UTC)
        val second = buildGridLayout(items, MediaSort(), GridDensity.COLS_8, ZoneOffset.UTC)
        assertEquals(
            PhotosState(items, loading = false, layout = first),
            PhotosState(items, loading = false, layout = first),
        )
        assertNotEquals(
            PhotosState(items, loading = false, layout = first),
            PhotosState(items, loading = false, layout = second),
        )
        assertNotEquals(
            PhotosState(items, loading = false, layout = first, partial = true),
            PhotosState(items, loading = false, layout = first, partial = false),
        )
    }

    @Test fun nextViewerIndexAdvancesToNeighborAndClosesWhenEmptyOrUnseen() {
        assertEquals(1, nextViewerIndexAfterRemoval(seenInGrid = true, lastIndex = 1, remainingCount = 3))
        assertEquals(1, nextViewerIndexAfterRemoval(seenInGrid = true, lastIndex = 2, remainingCount = 2))
        assertEquals(0, nextViewerIndexAfterRemoval(seenInGrid = true, lastIndex = 0, remainingCount = 1))
        assertEquals(-1, nextViewerIndexAfterRemoval(seenInGrid = true, lastIndex = 0, remainingCount = 0))
        assertEquals(-1, nextViewerIndexAfterRemoval(seenInGrid = false, lastIndex = 1, remainingCount = 3))
    }

    private fun item(id: String, takenAt: Long?) = GridMediaItem(
        id, "external_primary", 1, "Pictures/$id.jpg", "$id.jpg", MediaType.IMAGE, 100, 1, 10, takenAt, null,
    )
}
