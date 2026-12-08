package pl.nightbosman.klisza

import android.graphics.Bitmap
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.GridThumbnails

class GridThumbnailsTest {
    private fun request(id: String) = ThumbnailRequest("file:///demo/$id", id, 1, 1, 100)

    @Test fun foregroundPrecedesSequentialPrefetchAndPromotionDoesNotDuplicateRead() = runBlocking {
        withContext(Dispatchers.Main) {
            val a = request("a"); val b = request("b"); val c = request("c")
            val starts = mutableListOf<ThumbnailRequest>()
            val gates = listOf(a, b, c).associateWith { CompletableDeferred<Bitmap?>() }
            val queue = GridThumbnails(this) { starts += it; gates.getValue(it).await() }
            try {
                queue.update(listOf(a), listOf(b, c))
                yield(); assertEquals(listOf(a), starts)
                gates.getValue(a).complete(null)
                delay(30); assertEquals(listOf(a, b), starts)
                queue.update(listOf(b), listOf(c))
                yield(); assertEquals(listOf(a, b), starts)
                gates.getValue(b).complete(null)
                delay(30); assertEquals(listOf(a, b, c), starts)
                assertFalse(queue.bitmaps.containsKey(a))
            } finally { queue.close() }
        }
    }

    @Test fun reversalCancelsOldPrefetchAndPauseCancelsEveryReadWithoutPublishing() = runBlocking {
        withContext(Dispatchers.Main) {
            val a = request("a"); val b = request("b"); val c = request("c")
            val started = mutableSetOf<ThumbnailRequest>()
            val cancelled = mutableSetOf<ThumbnailRequest>()
            val queue = GridThumbnails(this) {
                started += it
                if (it == a) null else try { awaitCancellation() } finally { cancelled += it }
            }
            queue.update(listOf(a), listOf(b))
            delay(30); assertTrue(b in started)
            queue.update(listOf(a), listOf(c))
            delay(30); assertTrue(b in cancelled); assertTrue(c in started)
            queue.update(emptyList(), emptyList())
            yield(); assertTrue(c in cancelled); assertTrue(queue.bitmaps.isEmpty())
            queue.close()
        }
    }

    @Test fun pauseCancelsPendingReadsWhileKeepingLoadedBitmaps() = runBlocking {
        withContext(Dispatchers.Main) {
            val a = request("a"); val b = request("b")
            val loaded = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            val cancelled = mutableSetOf<ThumbnailRequest>()
            val queue = GridThumbnails(this) {
                if (it == a) loaded else try { awaitCancellation() } finally { cancelled += it }
            }
            try {
                queue.update(listOf(a), listOf(b))
                delay(30)
                queue.pause()
                yield()
                assertTrue(b in cancelled)
                assertSame(loaded, queue.bitmaps[a])
            } finally {
                queue.close()
                loaded.recycle()
            }
        }
    }

    @Test fun newDensityAndVersionReplaceRequestsAndNoWorkSurvivesExit() = runBlocking {
        withContext(Dispatchers.Main) {
            val a = request("a")
            val cancelled = mutableSetOf<ThumbnailRequest>()
            val started = mutableSetOf<ThumbnailRequest>()
            val queue = GridThumbnails(this) {
                started += it
                try { awaitCancellation() } finally { cancelled += it }
            }
            queue.update(listOf(a), emptyList()); yield()
            val changed = a.copy(density = GridDensity.COLS_12, generation = 2)
            queue.update(listOf(changed), emptyList()); yield()
            assertEquals(setOf(a, changed), started); assertEquals(setOf(a), cancelled)
            queue.close(); yield(); assertEquals(started, cancelled)
        }
    }
}
