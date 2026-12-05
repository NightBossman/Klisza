package pl.nightbosman.klisza

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class IndexSyncTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val source = FakeSource()
    private val sync = IndexSync(db, source)
    @After fun close() = db.close()

    @Test fun initialPagesAreVisibleBeforeCompletionAndChangesPreserveMetadata() = runBlocking {
        source.rows = listOf(record(1), record(2))
        val first = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        source.betweenPages = { first.complete(Unit); resume.await() }
        val job = launch { sync.synchronize() }
        withTimeout(5000) { first.await() }
        assertEquals(1, db.media().visibleCount())
        assertEquals(InitialIndexState.Scanning(1), sync.state.value)
        resume.complete(Unit)
        job.join()
        assertEquals(InitialIndexState.Ready(2), sync.state.value)
        val original = db.media().storeItem("demo", 1)!!
        db.metadata().putFavorite(FavoriteEntity(original.mediaId, 1))
        source.betweenPages = {}
        source.current = MediaStoreVersion("v1", 2)
        source.rows = listOf(record(1, 2).copy(path = "Pictures/Moved/one.png"), record(3, 2))
        sync.synchronize()
        assertEquals(listOf(null, 1L), source.queries)
        assertEquals(original.mediaId, db.media().storeItem("demo", 1)!!.mediaId)
        assertNotNull(db.metadata().favorite(original.mediaId))
        assertTrue(db.media().storeItem("demo", 2)!!.isMissing)
        assertEquals(2, db.media().observeVisibleCount().first())
        val summaries = db.media().observeAlbumSummaries().first()
        assertEquals(2, summaries.sumOf { it.itemCount })
        assertEquals(original.mediaId, summaries.single { it.albumId == db.media().storeItem("demo", 1)!!.albumId }.coverMediaId)
    }

    @Test fun failedPassKeepsCheckpointAndRetryUsesTheSameGeneration() = runBlocking {
        source.rows = listOf(record(1))
        sync.synchronize()
        source.current = MediaStoreVersion("v1", 3)
        source.rows = listOf(record(1, 2), record(2, 3))
        source.betweenPages = { error("Unavailable") }
        sync.synchronize()
        assertEquals(InitialIndexState.Failed, sync.state.value)
        assertEquals(1L, db.media().sync("demo")!!.generation)
        source.betweenPages = {}
        sync.synchronize()
        assertEquals(listOf(null, 1L, 1L), source.queries)
        assertEquals(3L, db.media().sync("demo")!!.generation)
        assertEquals(2, db.media().visibleCount())
    }

    @Test fun disconnectedVolumeReturnsWithoutFullMetadataRead() = runBlocking {
        source.rows = listOf(record(1))
        sync.synchronize()
        source.attached = emptySet()
        sync.synchronize()
        assertEquals(0, db.media().visibleCount())
        source.attached = setOf("demo")
        sync.synchronize()
        assertEquals(1, db.media().visibleCount())
        assertEquals(listOf(null, 1L), source.queries)
    }

    @Test fun burstOfNotificationsWaitsThreeHundredMillisecondsAndRunsOnce() = runBlocking {
        val changes = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val observer = launch { sync.observe(kotlinx.coroutines.flow.flow { for (change in changes) emit(change) }) }
        try {
            repeat(5) { changes.send(Unit); delay(40) }
            assertTrue(source.queries.isEmpty())
            withTimeout(5000) { sync.state.first { it is InitialIndexState.Ready } }
            assertEquals(1, source.queries.size)
        } finally { observer.cancelAndJoin(); changes.close() }
    }

    @Test fun syntheticBenchmarkUsesTheSameIndexWithoutRealMedia() = runBlocking {
        val isolated = IndexSync(db, pl.nightbosman.klisza.core.media.SyntheticIndexSource(context))
        isolated.synchronize()
        assertEquals(InitialIndexState.Ready(10_000), isolated.state.value)
        assertEquals(listOf("synthetic"), db.media().syncedVolumes())
        assertEquals(1000, db.media().observeVisibleItems().first().count { it.mediaType == MediaType.VIDEO })
        isolated.synchronize()
        assertEquals(InitialIndexState.Ready(10_000), isolated.state.value)
    }

    @Test fun versionResetDoesNotAttachOldFavoritesToReusedIds() = runBlocking {
        source.rows = listOf(record(1))
        sync.synchronize()
        val old = db.media().storeItem("demo", 1)!!
        db.metadata().putFavorite(FavoriteEntity(old.mediaId, 1))
        source.current = MediaStoreVersion("v2", 1)
        source.rows = listOf(record(1).copy(displayName = "different.png"))
        sync.synchronize()
        assertEquals(listOf(null, null), source.queries)
        assertNotEquals(old.mediaId, db.media().storeItem("demo", 1)!!.mediaId)
        assertNotNull(db.metadata().favorite(old.mediaId))
        assertTrue(db.media().item(old.mediaId)!!.isMissing)
    }

    @Test fun generationDuringReadIsCaughtByNextPassAndCancellationDoesNotCommit() = runBlocking {
        source.rows = listOf(record(1), record(2))
        source.betweenPages = { source.current = MediaStoreVersion("v1", 2) }
        sync.synchronize()
        assertEquals(1L, db.media().sync("demo")!!.generation)
        source.rows = listOf(record(1, 2), record(2, 2))
        source.betweenPages = { throw CancellationException("Stopped") }
        try { sync.synchronize(); fail("Cancellation was swallowed") } catch (_: CancellationException) { }
        assertEquals(1L, db.media().sync("demo")!!.generation)
    }

    @Test fun versionChangeDuringReadCannotCommitAndPrivateMediaStayPrivate() = runBlocking {
        source.rows = listOf(record(1), record(2))
        source.betweenPages = { source.current = MediaStoreVersion("v2", 1) }
        sync.synchronize()
        assertEquals(-1L, db.media().sync("demo")!!.generation)
        assertEquals(InitialIndexState.Failed, sync.state.value)
        val item = db.media().storeItem("demo", 1)!!
        db.media().putItems(listOf(item.copy(isPrivate = true)))
        source.betweenPages = {}
        sync.synchronize()
        assertTrue(db.media().item(item.mediaId)!!.isPrivate)
        assertEquals(1, db.media().visibleCount())
    }

    @Test fun folderPathsDifferingOnlyInLetterCaseShareOneAlbum() = runBlocking {
        source.rows = listOf(record(1), record(2).copy(path = "pictures/Demo/2.png"), record(3).copy(path = "PICTURES/demo/3.png"),
            record(4).copy(path = "dcim/Screenshots/4.png"))
        sync.synchronize()
        val albumIds = (1L..3L).map { db.media().storeItem("demo", it)!!.albumId }.toSet()
        assertEquals(1, albumIds.size)
        val albumId = albumIds.single()!!
        assertEquals("Pictures/Demo/", db.media().album(albumId)!!.path)
        assertEquals(FolderClass.SYSTEM, db.media().album(db.media().storeItem("demo", 4)!!.albumId!!)!!.folderClass)
        assertEquals(3, db.media().observeAlbumGrid(albumId).first().size)
    }

    @Test fun albumsCountWhatReachedTheFolderSinceMidnightIncludingMoves() = runBlocking {
        val midnight = System.currentTimeMillis() - 60_000
        val yesterday = midnight - 86_400_000
        suspend fun added(path: String) = db.media().observeAlbumCards(dayStart = midnight).first()
            .single { it.albumPath == path }.addedToday
        source.rows = listOf(record(1).copy(addedAtMs = yesterday), record(2).copy(addedAtMs = midnight + 1),
            record(3).copy(path = "Pictures/Other/3.png", addedAtMs = yesterday),
            record(4).copy(path = "Pictures/Other/4.png", addedAtMs = yesterday))
        sync.synchronize()
        assertEquals(1, added("Pictures/Demo/"))
        assertEquals(0, added("Pictures/Other/"))
        assertEquals(0, db.media().observeAlbumCards().first().sumOf { it.addedToday })
        source.current = MediaStoreVersion("v1", 2)
        source.rows = source.rows.map { if (it.id == 3L) it.copy(path = "Pictures/Demo/3.png", generation = 2) else it }
        sync.synchronize()
        assertEquals(2, added("Pictures/Demo/"))
        val other = db.media().storeItem("demo", 4)!!.albumId!!
        val first = db.media().storeItem("demo", 1)!!
        db.media().relocateItem(first.mediaId, other, "demo", 1, "Pictures/Other/1.png", "1.png", 3)
        assertEquals(1, added("Pictures/Other/"))
        source.current = MediaStoreVersion("v2", 3)
        source.rows = source.rows.map { if (it.id == 1L) it.copy(path = "Pictures/Other/1.png", generation = 3) else it }
        sync.synchronize()
        assertEquals("A version reset reattaches rows without moving them", 0, added("Pictures/Other/"))
    }

    private fun record(id: Long, generation: Long = 1) = MediaStoreRecord(id, "Pictures/Demo/$id.png",
        "$id.png", MediaType.IMAGE, "image/png", 100, modifiedAtMs = 1000, generation = generation)

    private class FakeSource : MediaStoreSource {
        var current = MediaStoreVersion("v1", 1)
        var rows = emptyList<MediaStoreRecord>()
        var attached = setOf("demo")
        var betweenPages: suspend () -> Unit = {}
        val queries = mutableListOf<Long?>()
        override suspend fun volumes() = attached
        override suspend fun version(volume: String) = current
        override suspend fun presentIds(volume: String) = rows.map { it.id }.toSet()
        override suspend fun readChanges(volume: String, after: Long?, through: Long,
            consume: suspend (List<MediaStoreRecord>) -> Unit) {
            queries += after
            rows.filter { (after == null || it.generation > after) && it.generation <= through }.forEach {
                consume(listOf(it))
                betweenPages()
            }
        }
    }
}
