package pl.nightbosman.klisza.core.data

import android.os.Trace
import java.util.concurrent.atomic.AtomicInteger
import pl.nightbosman.klisza.core.model.GridMediaItem

// About 3000 grid rows fill a 2 MB cursor window on the reference phone; a third keeps long paths in one window.
internal const val GRID_PAGE_ROWS = 1000

internal fun interface DatedGridPage {
    suspend fun read(afterTime: Long, afterId: String, limit: Int): List<GridMediaItem>
}

internal fun interface UndatedGridPage {
    suspend fun read(afterId: String, limit: Int): List<GridMediaItem>
}

// Reads the grid order (newest first, undated last) in keyset pages, each a separate one-window query.
// A write between pages can repeat a row that moved; the later copy wins and the write's invalidation rereads.
internal suspend fun readGridPages(dated: DatedGridPage, undated: UndatedGridPage,
    pageRows: Int = GRID_PAGE_ROWS): List<GridMediaItem> {
    val rows = ArrayList<GridMediaItem>()
    var afterTime = Long.MAX_VALUE
    var afterId = ""
    do {
        val page = dated.read(afterTime, afterId, pageRows)
        rows += page
        val last = page.lastOrNull() ?: break
        afterTime = last.takenAt ?: break
        afterId = last.mediaId
    } while (page.size == pageRows)
    afterId = ""
    do {
        val page = undated.read(afterId, pageRows)
        rows += page
        afterId = page.lastOrNull()?.mediaId ?: break
    } while (page.size == pageRows)
    return rows.withoutRepeatedIds()
}

private val gridReads = AtomicInteger()

// atrace cuts the SQL before its filters, so a named section tells the grid reads apart in a system trace.
internal suspend fun traceGridRead(label: String, read: suspend () -> List<GridMediaItem>): List<GridMediaItem> {
    val name = "GridPages $label"
    val cookie = gridReads.incrementAndGet()
    Trace.beginAsyncSection(name, cookie)
    try {
        return read()
    } finally {
        Trace.endAsyncSection(name, cookie)
    }
}

private fun List<GridMediaItem>.withoutRepeatedIds(): List<GridMediaItem> {
    val seen = HashSet<String>(size * 2)
    if (all { seen.add(it.mediaId) }) return this
    seen.clear()
    return asReversed().filter { seen.add(it.mediaId) }.reversed()
}
