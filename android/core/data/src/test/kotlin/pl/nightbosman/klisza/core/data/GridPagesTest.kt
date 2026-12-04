package pl.nightbosman.klisza.core.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType

class GridPagesTest {
    private var table = listOf<GridMediaItem>()
    private val calls = mutableListOf<String>()
    private var betweenPages: (Int) -> Unit = {}

    private val dated = DatedGridPage { afterTime, afterId, limit ->
        calls += "dated $afterTime $afterId"
        betweenPages(calls.size)
        table.filter { it.takenAt != null && (it.takenAt!! < afterTime || it.takenAt == afterTime && it.mediaId > afterId) }
            .sortedWith(gridOrder).take(limit)
    }
    private val undated = UndatedGridPage { afterId, limit ->
        calls += "undated $afterId"
        betweenPages(calls.size)
        table.filter { it.takenAt == null && it.mediaId > afterId }.sortedBy { it.mediaId }.take(limit)
    }

    @Test fun pagesFollowTheGridOrderAcrossEqualDatesAndUndatedRows() = runBlocking {
        table = listOf(item("e", 5), item("b", 7), item("d", 7), item("a", 7), item("c", 3), item("y", null),
            item("x", null), item("z", null))
        assertEquals(listOf("a", "b", "d", "e", "c", "x", "y", "z"), readGridPages(dated, undated, 2).map { it.mediaId })
        assertEquals(listOf("dated ${Long.MAX_VALUE} ", "dated 7 b", "dated 5 e", "undated ", "undated y"), calls)
    }

    @Test fun anExactlyFullLastPageNeedsOneMoreReadPerPhase() = runBlocking {
        table = listOf(item("a", 2), item("b", 1))
        assertEquals(listOf("a", "b"), readGridPages(dated, undated, 2).map { it.mediaId })
        assertEquals(listOf("dated ${Long.MAX_VALUE} ", "dated 1 b", "undated "), calls)
    }

    @Test fun aRowMovedBehindTheNextPageBetweenReadsAppearsOnceWithItsNewDate() = runBlocking {
        table = listOf(item("a", 9), item("b", 8), item("c", 7), item("d", 6))
        betweenPages = { call -> if (call == 2) table = table.map { if (it.mediaId == "a") item("a", 5) else it } }
        val rows = readGridPages(dated, undated, 2)
        assertEquals(listOf("b", "c", "d", "a"), rows.map { it.mediaId })
        assertEquals(5L, rows.last().takenAt)
    }

    @Test fun aRowLosingItsDateMovesToTheUndatedTail() = runBlocking {
        table = listOf(item("a", 9), item("b", 8), item("c", null))
        betweenPages = { call -> if (call == 2) table = table.map { if (it.mediaId == "a") item("a", null) else it } }
        assertEquals(listOf("b", "a", "c"), readGridPages(dated, undated, 1).map { it.mediaId })
    }

    private val gridOrder = compareByDescending<GridMediaItem> { it.takenAt }.thenBy { it.mediaId }

    private fun item(id: String, takenAt: Long?) = GridMediaItem(id, "external_primary", 1, "Pictures/$id.png",
        "$id.png", MediaType.IMAGE, 1, 1, 1, takenAt, null)
}
