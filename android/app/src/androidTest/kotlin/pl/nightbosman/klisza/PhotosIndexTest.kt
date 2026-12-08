package pl.nightbosman.klisza

import androidx.lifecycle.ViewModelStore
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.PhotosViewModel

class PhotosIndexTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val name = "photos-index-${UUID.randomUUID()}.db"
    private var db = MediaIndex.open(context, name)
    @After fun close() { db.close(); context.deleteDatabase(name) }
    @Test fun badgesComeFromMetadataWithoutDuplicatingMultipleReceipts() = runBlocking {
        db.media().putItems(listOf(item("a").copy(isAnimated = true, isMotionPhoto = true, isHdr = true)))
        assertFalse(db.media().observePhotos().first().single().isOnPc)
        db.metadata().putFavorite(FavoriteEntity("a", 1))
        for (index in 1..2) db.metadata().putReceipt(ReceiptEntity("r$index", "a", "f$index", "demo",
            "a".repeat(64), "Demo/a.png", ReceiptVia.UPLOAD, 1))
        val projected = db.media().observePhotos().first().single()
        assertTrue(projected.isFavorite); assertTrue(projected.isOnPc)
        assertTrue(projected.isAnimated); assertTrue(projected.isMotionPhoto); assertTrue(projected.isHdr)
    }

    @Test fun favoriteToggleUpdatesTheProjectionAndPersistsWithoutReplacingExistingMarkers() = runBlocking {
        db.media().putItems(listOf(item("a"), item("b"), item("c").copy(isMissing = true)))
        val metadata = db.metadata()
        val ids = setOf("a", "b", "c", "unknown")
        assertEquals(true, metadata.toggleFavorites(setOf("a"), 10))
        assertEquals(true, metadata.toggleFavorites(ids, 20))
        assertEquals(FavoriteEntity("a", 10), metadata.favorite("a"))
        assertEquals(FavoriteEntity("b", 20), metadata.favorite("b"))
        assertNull(metadata.favorite("c"))
        assertNull(metadata.toggleFavorites(setOf("c", "unknown"), 30))

        db.close()
        db = MediaIndex.open(context, name)
        assertTrue(db.media().observePhotos().first().all { it.isFavorite })
        assertEquals(false, db.metadata().toggleFavorites(ids, 40))
        assertFalse(db.media().observePhotos().first().any { it.isFavorite })
    }

    @Test fun favoriteTogglesSerializeAndSupportSelectionsLargerThanOneSqlBatch() = runBlocking {
        val items = List(1_005) { index -> item("demo-$index").copy(mediaStoreId = index.toLong()) }
        db.media().putItems(items)
        val ids = items.map { it.mediaId }.toSet()
        val metadata = db.metadata()
        val changes = List(2) { async(Dispatchers.Default) { metadata.toggleFavorites(ids, 10) } }.awaitAll()
        assertEquals(setOf(true, false), changes.toSet())
        assertFalse(db.media().observePhotos().first().any { it.isFavorite })
    }

    @Test fun addingFavoritesIsIdempotentAndUndoPreservesOtherFavoriteWrites() = runBlocking {
        db.media().putItems(listOf(item("a"), item("b"), item("c"), item("d").copy(isMissing = true)))
        val metadata = db.metadata()
        metadata.putFavorite(FavoriteEntity("a", 10))
        val ids = setOf("a", "b", "c", "d")
        val added = checkNotNull(metadata.addFavorites(ids, 20))
        assertEquals(setOf("b", "c"), added.toSet())
        assertEquals(emptyList<String>(), metadata.addFavorites(ids, 30))
        metadata.toggleFavorites(setOf("c"), 40)
        metadata.toggleFavorites(setOf("c"), 50)
        metadata.undoAddedFavorites(added, 20)
        assertEquals(FavoriteEntity("a", 10), metadata.favorite("a"))
        assertNull(metadata.favorite("b"))
        assertEquals(FavoriteEntity("c", 50), metadata.favorite("c"))
        assertNull(metadata.favorite("d"))
    }

    @Test fun albumTargetsHonorHiddenFoldersAndKeepEmptyAlbumsWithoutLeakingCovers() = runBlocking {
        val dao = db.media()
        val volume = "external_primary"
        dao.putAlbum(AlbumEntity("own", volume, "Pictures/Demo/", "Demo", FolderClass.OWN, coverMediaId = "a"))
        dao.putAlbum(AlbumEntity("hidden", volume, "Pictures/Hidden/", "Hidden", hideScope = HideScope.APP))
        dao.putAlbum(AlbumEntity("rule", volume, "Pictures/Rule/", "Rule"))
        dao.putAlbum(AlbumEntity("missing", volume, "Pictures/Missing/", "Missing", missingSinceMs = 1))
        dao.putItems(listOf(item("a", 10, "own"), item("b", 20, "own"), item("c", 30, "hidden").copy(isPrivate = true),
            item("d", 30, "rule").copy(ownerPackageName = "demo.hidden")))
        db.metadata().putHideRule(HideRuleEntity("folder", HideRuleType.BY_FOLDER, albumId = "rule"))
        db.metadata().putHideRule(HideRuleEntity("source", HideRuleType.BY_APP, sourceApp = "demo.hidden"))
        assertEquals("a", dao.observeAlbumTargets(false).first().single().cover?.mediaId)
        val all = dao.observeAlbumTargets(true).first().associateBy { it.albumId }
        assertEquals(setOf("own", "hidden", "rule"), all.keys)
        assertNull(all.getValue("hidden").cover)
        assertNull(all.getValue("rule").cover)
        db.metadata().putTrash(TrashEntity("a", "own", "Pictures/Demo/a.png", "a.png", ".Klisza/Kosz/a.png", 1, null))
        assertEquals("b", dao.observeAlbumTargets(false).first().single().cover?.mediaId)
    }

    private fun item(id: String, date: Long? = 10, album: String? = null) = MediaItemEntity(id,
        "external_primary", id.first().code.toLong(), "Pictures/Demo/$id.png", "$id.png", MediaType.IMAGE,
        "image/png", album, 10, modifiedAtMs = 20, takenAt = date)

    @Test fun settingsResortSavedProjectionWithPolishNamesAndUpdatedDimensions() = runBlocking<Unit> {
        val settings = MutableStateFlow(AppSettings())
        db.media().putItems(listOf(item("a", 30).copy(displayName = "Ł_1.png", width = 30, height = 30),
            item("b", 20).copy(displayName = "L_10.png", width = 60, height = 15),
            item("c", 10).copy(displayName = "L_2.png", width = 20, height = 20)))
        lateinit var model: PhotosViewModel
        val store = ViewModelStore()
        instrumentation.runOnMainSync { model = PhotosViewModel(db.media(), settings); store.put("photos", model) }
        val job = launch { model.state.collect() }
        suspend fun expect(ids: List<String>) = withTimeout(5000) {
            model.state.first { !it.loading && it.items.map { row -> row.mediaId } == ids }
        }
        try {
            expect(listOf("a", "b", "c"))
            settings.value = AppSettings(sortField = SortField.NAME, sortDirection = SortDirection.ASCENDING)
            expect(listOf("c", "b", "a"))
            settings.value = AppSettings(sortField = SortField.PIXEL_AREA, sortDirection = SortDirection.DESCENDING)
            assertEquals(60, expect(listOf("b", "a", "c")).items.first().width)
            db.media().putItems(listOf(item("c", 10).copy(width = 100_000, height = 100_000)))
            assertEquals(10_000_000_000L, expect(listOf("c", "b", "a")).items.first().pixelArea)
            settings.value = AppSettings(sortDirection = SortDirection.ASCENDING)
            expect(listOf("c", "b", "a"))
            withTimeout(5000) { model.state.first { it.sort.field == SortField.DATE } }
        } finally { job.cancelAndJoin(); instrumentation.runOnMainSync { store.clear() } }
    }

    @Test fun savedIndexDrawsWithoutSyncAndKeepsStableDateOrderIncludingUndated() = runBlocking {
        db.media().putItems(listOf(item("c", null), item("b"), item("a"), item("d", 50)))
        db.close()
        db = MediaIndex.open(context, name)
        assertEquals(listOf("d", "a", "b", "c"), db.media().observePhotos().first().map { it.mediaId })
        assertNull(db.media().sync("external_primary"))
        val saved = db.media().observePhotos().first().first()
        assertEquals("d.png", saved.displayName)
        assertEquals(50L, saved.takenAt)
    }

    @Test fun largeProjectionKeepsOrderAndReflectsVisibilityChanges() = runBlocking {
        val dao = db.media()
        val items = List(10_000) { index ->
            val id = "demo-$index"
            item(id, date = index.toLong()).copy(mediaStoreId = index.toLong(),
                path = "Pictures/Demo/${"folder/".repeat(24)}$id.png")
        }
        dao.putItems(items)
        val expected = items.asReversed().map { it.mediaId }
        val projections = dao.observePhotos()
        assertEquals(expected, projections.first().map { it.mediaId })
        val updated = async {
            withTimeout(15_000) { projections.first { it.size == expected.size - 1000 } }
        }
        dao.putItems(items.takeLast(1000).map { it.copy(isMissing = true) })
        assertEquals(expected.drop(1000), updated.await().map { it.mediaId })
    }

    @Test fun pagedGridsKeepTheOrderAcrossPageBoundariesAndUndatedRows() = runBlocking {
        val dao = db.media()
        dao.putAlbum(AlbumEntity("big", "external_primary", "Pictures/Big/", "Big"))
        val items = List(3_700) { index ->
            item("demo-%04d".format(index), date = if (index < 2_600) index / 3L else null, album = "big").copy(
                mediaStoreId = index.toLong(), mediaType = if (index % 2 == 0) MediaType.VIDEO else MediaType.IMAGE)
        }
        dao.putItems(items.shuffled(kotlin.random.Random(1)))
        val expected = items.sortedWith(compareByDescending<MediaItemEntity> { it.takenAt }.thenBy { it.mediaId })
            .map { it.mediaId }
        assertEquals(expected, dao.observePhotos().first().map { it.mediaId })
        assertEquals(expected.take(120), dao.albumInitialPage("big", false, 120).map { it.mediaId })
        assertEquals(expected, dao.observeAlbumGrid("big").first().map { it.mediaId })
        val videos = items.filter { it.mediaType == MediaType.VIDEO }.map { it.mediaId }.toSet()
        val expectedVideos = expected.filter { it in videos }
        assertEquals(expectedVideos.take(120), dao.collectionInitialPage(
            pl.nightbosman.klisza.core.model.Collection.VIDEOS, null, false, 120).map { it.mediaId })
        assertEquals(expectedVideos, dao.observeCollectionGrid(
            pl.nightbosman.klisza.core.model.Collection.VIDEOS, null, false).first().map { it.mediaId })
    }

    @Test fun gridsDoNotWaitForATransactionOnThePrimaryConnection() = runBlocking {
        val dao = db.media()
        dao.putAlbum(AlbumEntity("big", "external_primary", "Pictures/Big/", "Big"))
        dao.putItems(List(1_500) { index ->
            item("demo-%04d".format(index), date = index.toLong(), album = "big").copy(mediaStoreId = index.toLong())
        })
        // The open Albums tab keeps the grid tables observed, so a new grid flow needs no trigger setup.
        val observing = CompletableDeferred<Unit>()
        val cards = launch(Dispatchers.Default) { dao.observeAlbumCards().collect { observing.complete(Unit) } }
        val inTransaction = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val writer = launch(Dispatchers.Default) {
            observing.await()
            db.withTransaction {
                dao.putItems(listOf(item("w", album = "big").copy(mediaStoreId = 9_999)))
                inTransaction.complete(Unit)
                release.await()
            }
        }
        try {
            withTimeout(10_000) { inTransaction.await() }
            withTimeout(5_000) {
                assertEquals(1_500, dao.observePhotos().first().size)
                assertEquals(1_500, dao.observeAlbumGrid("big").first().size)
            }
        } finally {
            release.complete(Unit)
            writer.join()
            cards.cancelAndJoin()
        }
        assertEquals(1_501, dao.observePhotos().first().size)
    }

    @Test fun privateTrashMissingDetachedAndHiddenItemsNeverEnterPhotos() = runBlocking {
        db.media().putAlbum(AlbumEntity("hidden", "external_primary", "Pictures/Hidden/", "Demo", hideScope = HideScope.APP))
        db.media().putAlbum(AlbumEntity("rule", "external_primary", "Pictures/Rule/", "Demo"))
        db.media().putItems(listOf(item("a"), item("b").copy(isPrivate = true), item("c").copy(isMissing = true),
            item("d").copy(mediaStoreId = null), item("e"), item("f", album = "hidden"), item("g", album = "rule"),
            item("h").copy(ownerPackageName = "demo.hidden"), item("i").copy(sourceApp = "demo.hidden")))
        db.metadata().putTrash(TrashEntity("e", null, "Pictures/Demo/e.png", "e.png", ".Klisza/Kosz/e.png", 1, null))
        db.metadata().putHideRule(HideRuleEntity("folder", HideRuleType.BY_FOLDER, albumId = "rule"))
        db.metadata().putHideRule(HideRuleEntity("source", HideRuleType.BY_APP, sourceApp = "demo.hidden"))
        assertEquals(listOf("a", "i"), db.media().observePhotos().first().map { it.mediaId })
    }

    @Test fun rulesFollowNewFoldersAndCanBeRemovedIndependently() = runBlocking {
        val dao = db.media()
        val albums = AlbumRepository(db)
        val volume = "external_primary"
        dao.putAlbum(AlbumEntity("first", volume, "Pictures/First/", "First"))
        dao.putItems(listOf(item("a", album = "first").copy(ownerPackageName = "demo.game")))
        assertTrue(albums.hideOwner("first", "demo.game"))
        dao.putAlbum(AlbumEntity("new", volume, "Pictures/New/", "New"))
        dao.putItems(listOf(item("b", album = "new").copy(ownerPackageName = "demo.game")))
        assertTrue(dao.observeAlbumCards().first().isEmpty())
        assertTrue(dao.observeAlbumTargets(false).first().isEmpty())
        assertEquals(setOf("first", "new"), dao.observeAlbumCards(true).first()
            .filter { it.hiddenScope == HideScope.APP }.map { it.albumId }.toSet())
        assertEquals("b", dao.observeAlbumGrid("new", true).first().single().mediaId)
        assertTrue(dao.observePhotos().first().isEmpty())
        assertTrue(albums.hideFolders(setOf("first")))
        assertTrue(albums.removeOwnerRule(dao.observeHiddenOwners().first().single().ruleId))
        assertEquals("new", dao.observeAlbumCards().first().single().albumId)
        albums.showFolder("first")
        assertEquals(2, dao.observePhotos().first().size)
    }

    @Test fun smallImageFilterUsesLongerSideAndKeepsUnknownDimensionsAndVideos() = runBlocking {
        val dao = db.media()
        dao.putItems(listOf(item("a").copy(width = 199, height = 80),
            item("b").copy(width = 80, height = 200), item("c").copy(width = 80),
            item("d").copy(width = 120, height = 80, mediaType = MediaType.VIDEO)))
        assertEquals(listOf("a", "b", "c", "d"), dao.observePhotos().first().map { it.mediaId })
        assertEquals(listOf("b", "c", "d"), dao.observePhotos(200).first().map { it.mediaId })
        assertEquals(4, dao.visibleCount())
    }

    @Test fun projectionKeepsThumbHashByContentAndUpdatesAfterEnrichment() = runBlocking {
        val hash = ThumbHashCodec.encode(1, 1, byteArrayOf(30, 60, 90, -1))
        db.media().putItems(listOf(item("a").copy(thumbHash = hash)))
        val first = db.media().observePhotos().first().single()
        assertArrayEquals(hash, first.thumbHash)
        assertEquals(first, db.media().observePhotos().first().single())
        assertEquals(first.hashCode(), first.copy(thumbHash = hash.copyOf()).hashCode())
        db.media().putItems(listOf(item("a").copy(thumbHash = null)))
        assertNotEquals(first, db.media().observePhotos().first().single())
    }

    @Test fun viewModelFollowsInsertMissingAndDateChangesWithoutRestartingSync() = runBlocking {
        lateinit var model: PhotosViewModel
        val store = ViewModelStore()
        instrumentation.runOnMainSync { model = PhotosViewModel(db.media()); store.put("photos", model) }
        val job = launch { model.state.collect() }
        try {
            withTimeout(5000) { model.state.first { !it.loading } }
            db.media().putItems(listOf(item("a"), item("b", 50)))
            withTimeout(5000) { model.state.first { it.items.map { row -> row.mediaId } == listOf("b", "a") } }
            db.media().putItems(listOf(item("a", 100), item("b").copy(isMissing = true)))
            val state = withTimeout(5000) { model.state.first { it.items.map { row -> row.mediaId } == listOf("a") } }
            assertEquals(100L, state.items.single().takenAt)
            assertFalse(state.failed)
        } finally { job.cancelAndJoin(); instrumentation.runOnMainSync { store.clear() } }
    }

    @Test fun progressiveStartupEmitsInitialPageBeforeFullLoadReleases() = runBlocking {
        val dao = db.media()
        val rows = List(145) { index -> item("d-%03d".format(index), 1_000L + index).copy(mediaStoreId = index + 1L) } +
            List(5) { index -> item("u-%03d".format(index), null).copy(mediaStoreId = 200L + index) }
        dao.putItems(rows)
        val releaseFull = CompletableDeferred<Unit>()
        lateinit var model: PhotosViewModel
        val store = ViewModelStore()
        instrumentation.runOnMainSync {
            model = PhotosViewModel(dao, beforeFullLoad = { releaseFull.await() })
            store.put("photos", model)
        }
        val job = launch { model.state.collect() }
        try {
            val initial = withTimeout(5000) { model.state.first { !it.loading } }
            assertEquals(120, initial.items.size)
            assertEquals("d-144", initial.items.first().mediaId)
            assertNotNull(initial.layout?.timeline)
            releaseFull.complete(Unit)
            val full = withTimeout(5000) { model.state.first { it.items.size == 150 } }
            assertEquals("u-004", full.items.last().mediaId)
            assertEquals(150, full.layout?.positions?.size)
        } finally { job.cancelAndJoin(); instrumentation.runOnMainSync { store.clear() } }
    }

    @Test fun unchangedSyncCompletionSkipsRedundantMediaInvalidation() = runBlocking {
        val dao = db.media()
        val syncStore = IndexSyncStore(db)
        val rows = listOf(item("a", 20).copy(mediaStoreId = 1L), item("b", 10).copy(mediaStoreId = 2L))
        dao.putItems(rows)
        val sync = IndexSyncEntity("external_primary", "v1", 7L)
        dao.putSync(sync)
        val emissions = mutableListOf<Int>()
        val firstReady = CompletableDeferred<Unit>()
        val collector = launch {
            dao.observePhotos().collect { list ->
                emissions += list.size
                firstReady.complete(Unit)
            }
        }
        try {
            withTimeout(5000) { firstReady.await() }
            syncStore.complete(sync, setOf(1L, 2L))
            delay(350)
            assertEquals(1, emissions.size)
            syncStore.complete(sync.copy(generation = 8L), setOf(1L))
            withTimeout(5000) { while (emissions.last() != 1) delay(20) }
            assertEquals(listOf(2, 1), emissions)
        } finally { collector.cancelAndJoin() }
    }
}
