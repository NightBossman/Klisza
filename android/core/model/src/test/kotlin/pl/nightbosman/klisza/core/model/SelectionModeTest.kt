package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class SelectionModeTest {
    private val ids = listOf("a", "b", "c", "d", "e")
    @Test fun dragAddsContinuousRangeInEitherDirectionAndRestoresOutsideChoicesOnRetreat() {
        val mode = SelectionMode(ids, setOf("e"), "b")
        assertEquals(setOf("b", "c", "d", "e"), mode.rangeTo("d"))
        assertEquals(setOf("a", "b", "e"), mode.rangeTo("a"))
        assertEquals(setOf("b", "e"), mode.rangeTo("b"))
        assertEquals(setOf("e"), mode.rangeTo("unknown"))
    }
    @Test fun dragFromSelectedAnchorRemovesRangeAndRestoresItOnRetreat() {
        val mode = SelectionMode(ids, setOf("a", "b", "c", "d"), "c")
        assertEquals(setOf("a", "b"), mode.rangeTo("e"))
        assertEquals(setOf("a", "d"), mode.rangeTo("b"))
        assertEquals(setOf("a", "b", "d"), mode.rangeTo("c"))
    }
    @Test fun headersSelectWholeGroupAndOnlyFullySelectedGroupTogglesOff() {
        assertEquals(setOf("a", "b", "e"), toggleSelectionGroup(setOf("b", "e"), setOf("a", "b")))
        assertEquals(setOf("e"), toggleSelectionGroup(setOf("a", "b", "e"), setOf("a", "b")))
    }
    @Test fun counterUsesCurrentItemsCountsReceiptsOnceAndHandlesOverflow() {
        val item = GridMediaItem("a", "demo", 1, "demo.png", "demo.png", MediaType.IMAGE, 100, 1, 1, null, null)
        val items = listOf(item, item.copy(mediaId = "b", isOnPc = true, isFavorite = true),
            item.copy(mediaId = "other", isFavorite = true))
        assertEquals(SelectionSummary(2, 200, 1, 1), SelectionSummary.from(items, setOf("a", "b", "gone")))
        val positions = items.mapIndexed { i, it -> it.mediaId to i }.toMap()
        assertEquals(SelectionSummary(1, 100, 0, 0), SelectionSummary.from(items, setOf("a"), positions))
        val indexed = SelectionMode.indexed(items, positions, setOf("other"), "a")
        assertEquals(setOf("a", "b", "other"), indexed.rangeTo("b"))
        assertEquals(Long.MAX_VALUE, SelectionSummary.from(listOf(item.copy(sizeBytes = Long.MAX_VALUE),
            item.copy(mediaId = "b")), setOf("a", "b")).sizeBytes)
    }
}
