package pl.nightbosman.klisza.core.model

import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class MediaSortTest {
    private fun item(id: String, name: String = id, date: Long? = 1, size: Long = 1,
        width: Int = 1, height: Int = 1, duration: Long? = null, video: Boolean = false) =
        GridMediaItem(id, "demo", 1, name, name, if (video) MediaType.VIDEO else MediaType.IMAGE,
            size, 1, 1, date, duration, width = width, height = height)
    private fun ids(items: List<GridMediaItem>, field: SortField, ascending: Boolean = true) =
        MediaSort(field, if (ascending) SortDirection.ASCENDING else SortDirection.DESCENDING).sorted(items).map { it.mediaId }

    @Test fun naturalNamesUsePolishLettersAndIgnoreSystemLocaleCaseAndCanonicalSpelling() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            val names = listOf("Ż_1", "Z_1", "Ł_1", "L_10", "L_2", "Ą_1", "A_1", "Ź_1")
            val items = names.map { item(it) }
            val expected = listOf("A_1", "Ą_1", "L_2", "L_10", "Ł_1", "Z_1", "Ź_1", "Ż_1")
            assertEquals(expected, ids(items, SortField.NAME))
            assertEquals(expected.reversed(), ids(items, SortField.NAME, false))
            assertEquals(listOf("a", "b", "c"), ids(listOf(item("c", "ą2"), item("b", "A\u03282"),
                item("a", "Ą02")), SortField.NAME))
        } finally { Locale.setDefault(previous) }
    }

    @Test fun numericRunsNeverOverflowAndCompareAllPartsWithStableIdTies() {
        val items = listOf(item("big", "IMG_${"9".repeat(80)}.png"), item("b", "IMG_002_10.png"),
            item("a", "IMG_2_10.png"), item("small", "IMG_2_2.png"), item("zero", "IMG_0_0.png"))
        assertEquals(listOf("zero", "small", "a", "b", "big"), ids(items, SortField.NAME))
        assertEquals(listOf("big", "a", "b", "small", "zero"), ids(items, SortField.NAME, false))
        assertEquals(listOf("empty", "a"), ids(listOf(item("a", "A"), item("empty", "")), SortField.NAME))
    }

    @Test fun dateAndMissingValuesStayLastInBothDirections() {
        val items = listOf(item("c", date = null), item("b", date = 20), item("a", date = 10))
        assertEquals(listOf("a", "b", "c"), ids(items, SortField.DATE))
        assertEquals(listOf("b", "a", "c"), MediaSort().sorted(items).map { it.mediaId })
    }

    @Test fun sizeAndPixelAreaUseLongValuesAndAreaInsteadOfLongestEdge() {
        val items = listOf(item("a", size = Long.MAX_VALUE, width = 100_000, height = 100_000),
            item("b", size = 2, width = 200, height = 2), item("c", size = 1, width = 30, height = 30),
            item("d", size = 3, width = 0, height = 500))
        assertEquals(listOf("c", "b", "d", "a"), ids(items, SortField.SIZE))
        assertEquals(listOf("a", "d", "b", "c"), ids(items, SortField.SIZE, false))
        assertEquals(listOf("b", "c", "a", "d"), ids(items, SortField.PIXEL_AREA))
        assertEquals(listOf("a", "c", "b", "d"), ids(items, SortField.PIXEL_AREA, false))
        val sameArea = listOf(item("wide", width = 60, height = 15), item("square", width = 30, height = 30))
        assertEquals(listOf("square", "wide"), ids(sameArea, SortField.PIXEL_AREA))
        assertEquals(listOf("wide", "square"), ids(sameArea, SortField.PIXEL_AREA, false))
    }

    @Test fun durationOnlyUsesVideosAndKeepsImagesAndUnknownLengthsLast() {
        val items = listOf(item("a", duration = 999), item("b", duration = 5000, video = true),
            item("c", video = true), item("d", duration = 2000, video = true))
        assertEquals(listOf("d", "b", "a", "c"), ids(items, SortField.DURATION))
        assertEquals(listOf("b", "d", "a", "c"), ids(items, SortField.DURATION, false))
        for (field in SortField.entries) assertEquals(listOf("a", "b"),
            ids(listOf(item("b", "same"), item("a", "same")), field, false))
    }

    @Test fun alreadySortedDefaultOrderReturnsTheSameListInstance() {
        val ordered = listOf(item("a", date = 30), item("b", date = 30), item("c", date = 10), item("d", date = null))
        assertSame(ordered, MediaSort().sorted(ordered))
        val tieBroken = listOf(item("b", date = 30), item("a", date = 30))
        assertEquals(listOf("a", "b"), MediaSort().sorted(tieBroken).map { it.mediaId })
    }
}
