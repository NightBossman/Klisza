package pl.nightbosman.klisza

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class MediaEnrichmentQueueTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val calls = mutableListOf<Long>()
    private suspend fun seed(count: Int) {
        IndexSyncStore(db).apply("demo", (1L..count.toLong()).map { id ->
            MediaStoreRecord(id, "Pictures/Demo/$id.png", "$id.png", MediaType.IMAGE, "image/png", 100,
                takenAtMs = 1_791_028_800_000 + id, modifiedAtMs = 1_791_028_800_000 + id, generation = 1)
        })
    }
    private suspend fun complete(item: MediaItemEntity): Boolean {
        calls.add(item.mediaStoreId!!)
        return MediaEnrichmentStore(db).apply(item, DetectedFormat.PNG, null, null, complete = true)
    }
    private fun queue(read: suspend (MediaItemEntity) -> Boolean = ::complete) = MediaEnrichmentQueue(db, read, pause = {})
    @After fun close() = db.close()

    @Test fun visibleItemsPreemptTheNewestIncludingAcrossPages() = runBlocking {
        seed(140)
        val queue = queue()
        queue.setVisible(listOf(db.media().storeItem("demo", 2)!!.mediaId, db.media().storeItem("demo", 1)!!.mediaId))
        assertEquals(EnrichmentPass(140, 0, 0), queue.drain())
        assertEquals(listOf(2L, 1L, 140L, 139L), calls.take(4))
        assertEquals(140, calls.distinct().size)
        assertEquals((140L downTo 3L).toList(), calls.drop(2))
        assertEquals(EnrichmentPass(0, 0, 0), queue().drain())
    }

    @Test fun aNewVisibleItemTakesPriorityDuringTheSamePass() = runBlocking {
        seed(4)
        lateinit var queue: MediaEnrichmentQueue
        queue = queue { item ->
            val result = complete(item)
            if (calls.size == 1) queue.setVisible(listOf(db.media().storeItem("demo", 1)!!.mediaId))
            result
        }
        queue.drain()
        assertEquals(listOf(4L, 1L, 3L, 2L), calls)
    }

    @Test fun cancellationKeepsOnlyCommittedItemsAndANewQueueResumes() = runBlocking {
        seed(4)
        val started = CompletableDeferred<Unit>()
        val queue = queue { item ->
            if (calls.size == 1) { started.complete(Unit); awaitCancellation() }
            complete(item)
        }
        val job = launch { queue.drain() }
        withTimeout(5000) { started.await() }
        job.cancelAndJoin()
        assertEquals(listOf(4L), calls)
        assertEquals(3, db.media().pendingEnrichmentCount(1))
        assertEquals(EnrichmentPass(3, 0, 0), queue().drain())
        assertEquals(listOf(4L, 3L, 2L, 1L), calls)
    }

    @Test fun failedFilesDoNotSpinOrPreventOlderFilesAndRetryNextPass() = runBlocking {
        seed(70)
        val queue = queue { item ->
            if (item.mediaStoreId == 70L) throw IOException("Synthetic read failure")
            complete(item)
        }
        assertEquals(EnrichmentPass(69, 1, 1), withTimeout(5000) { queue.drain() })
        assertEquals(0, db.media().storeItem("demo", 70)!!.enrichmentVersion)
        assertEquals(EnrichmentPass(1, 0, 0), queue().drain())
    }

    @Test fun missingPrivateTrashDetachedAndCompletedItemsNeverReachTheReader() = runBlocking {
        seed(6)
        val items = (1L..6L).map { db.media().storeItem("demo", it)!! }
        db.media().putItems(listOf(items[0].copy(isMissing = true), items[1].copy(isPrivate = true),
            items[3].copy(mediaStoreId = null), items[4].copy(enrichmentVersion = MediaEnrichmentStore.VERSION)))
        val trashed = items[2]
        db.metadata().putTrash(TrashEntity(trashed.mediaId, trashed.albumId, trashed.path, trashed.displayName,
            "trash/3.png", 1, null))
        val queue = queue()
        queue.setVisible(items.map { it.mediaId })
        assertEquals(EnrichmentPass(1, 0, 0), queue.drain())
        assertEquals(listOf(6L), calls)
    }

    @Test fun foregroundAndBackgroundShareOneReaderAndRevokedAccessStopsThePass() = runBlocking {
        seed(10)
        var active = 0
        var maximum = 0
        val queue = queue { item ->
            active++; maximum = maxOf(maximum, active)
            delay(2)
            try { complete(item) } finally { active-- }
        }
        listOf(async { queue.drain() }, async { queue.drain() }).awaitAll()
        assertEquals(1, maximum)
        assertEquals(10, calls.distinct().size)
        seed(11)
        var allowed = true
        val protected = MediaEnrichmentQueue(db, { item -> allowed = false; complete(item) },
            { if (!allowed) throw SecurityException("Synthetic permission revoked") }, pause = {})
        try { protected.drain(); fail("Expected revoked access") } catch (_: SecurityException) { }
        assertEquals(1, calls.count { it == 11L })
    }

    @Test fun openingAndASyncDuringAnActivePassBothWakeForegroundCatchUp() = runBlocking {
        seed(1)
        val index = MutableStateFlow<InitialIndexState>(InitialIndexState.Ready(1))
        val firstRead = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val secondRead = CompletableDeferred<Unit>()
        val queue = queue { item ->
            val applied = complete(item)
            if (item.mediaStoreId == 1L) { firstRead.complete(Unit); resume.await() }
            else secondRead.complete(Unit)
            applied
        }
        val job = launch { queue.observe(index) }
        withTimeout(5000) { firstRead.await() }
        seed(2)
        index.value = InitialIndexState.Scanning(0)
        yield()
        index.value = InitialIndexState.Ready(2)
        resume.complete(Unit)
        withTimeout(5000) { secondRead.await() }
        job.cancelAndJoin()
        assertEquals(listOf(1L, 2L), calls)
        assertEquals(0, db.media().pendingEnrichmentCount(1))
    }
}
