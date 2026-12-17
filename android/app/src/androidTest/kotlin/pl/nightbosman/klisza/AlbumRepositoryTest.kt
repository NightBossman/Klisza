package pl.nightbosman.klisza

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection

class AlbumRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private var time = System.currentTimeMillis()
    private val repository = AlbumRepository(db) { time }
    private val store = IndexSyncStore(db)
    private val dao = db.media()
    @After fun close() = db.close()

    private fun record(id: Long, owner: String? = null, path: String = "Pictures/Demo/$id.png") =
        MediaStoreRecord(id, path, "$id.png", MediaType.IMAGE, "image/png", 123,
            modifiedAtMs = 1000, generation = 1, ownerPackageName = owner)

    @Test fun archiveSendsOnlyVisibleMissingItemsAndCountsConfirmedReceipts() = runBlocking {
        store.apply("demo", (1L..5L).map { record(it, owner = "demo.hidden".takeIf { _ -> it == 4L }) })
        val album = dao.folder("demo", "Pictures/Demo/")!!
        val items = (1L..5L).map { dao.storeItem("demo", it)!! }
        dao.putItems(listOf(items.last().copy(isPrivate = true)))
        db.metadata().putHideRule(HideRuleEntity("source", HideRuleType.BY_APP, sourceApp = "demo.hidden"))
        db.metadata().putReceipt(ReceiptEntity("receipt", items[0].mediaId, "file", "host", "a".repeat(64),
            "Demo/1.png", ReceiptVia.UPLOAD, time))
        assertEquals(1, dao.setAlbumArchive(album.albumId, true, NewItemsPolicy.REMIND))
        val queue = TransferQueue(db)
        assertEquals(EnqueueResult.Added(1), queue.enqueue(listOf(items[1].mediaId)))
        assertEquals(ArchiveMissing(1, 123), dao.observeMissingArchive(album.albumId).first())
        assertEquals(EnqueueResult.Added(1, queuedBehind = true), queue.enqueueMissingArchive(album.albumId))
        assertEquals(EnqueueResult.Empty, queue.enqueueMissingArchive(album.albumId))
        val rows = dao.observeStatsMedia(false).first()
        assertEquals(3, rows.size)
        assertTrue(rows.all { it.archived })
        assertEquals(time, rows.single { it.record.item.isOnPc }.lastArchiveAt)
        assertEquals(1, dao.observeAlbumCards().first().single().onPcCount)
    }

    @Test fun automaticArchiveBatchesNewVisibleMediaAtMostOnceEachTenMinutes() = runBlocking {
        store.apply("demo", listOf(record(1)))
        val album = dao.folder("demo", "Pictures/Demo/")!!
        assertEquals(1, dao.setAlbumArchive(album.albumId, true, NewItemsPolicy.AUTO))
        val queue = TransferQueue(db)
        assertFalse(queue.hasAutomaticArchivePending.first())
        db.metadata().putHideRule(HideRuleEntity("source", HideRuleType.BY_APP, sourceApp = "demo.hidden"))
        store.apply("demo", listOf(record(2), record(3, owner = "demo.hidden")), trackArrivals = true)
        assertTrue(queue.hasAutomaticArchivePending.first())
        assertNull(queue.enqueueAutomaticArchive(1_000))
        val first = queue.nextBatch(immediate = false)!!
        assertTrue(first.automaticArchive)
        assertEquals(listOf(dao.storeItem("demo", 2)!!.mediaId), queue.transfers(first.batchId).map { it.mediaId })
        assertFalse(queue.canArchiveAutomatically(dao.storeItem("demo", 3)!!.mediaId))
        queue.putBatch(first.copy(finishedAtMs = 1_100))
        store.apply("demo", listOf(record(4), record(5)), trackArrivals = true)
        val item = dao.storeItem("demo", 5)!!
        dao.putItems(listOf(item.copy(isPrivate = true)))
        assertEquals(601_000L, queue.enqueueAutomaticArchive(2_000))
        assertNull(queue.nextBatch())
        assertNull(queue.enqueueAutomaticArchive(601_000))
        val second = queue.nextBatch(immediate = false)!!
        assertEquals(listOf(dao.storeItem("demo", 4)!!.mediaId), queue.transfers(second.batchId).map { it.mediaId })

        assertEquals(1, dao.setAlbumArchive(album.albumId, true, NewItemsPolicy.REMIND))
        store.apply("demo", listOf(record(6)))
        assertEquals(3, dao.observeAlbumCards().first().single().reminderCount)
        assertFalse(queue.hasAutomaticArchivePending.first())
        assertFalse(queue.canArchiveAutomatically(dao.storeItem("demo", 6)!!.mediaId))
    }

    @Test fun receiptRecoveryStartsWithArchivedAlbumsAndRejectsChangedSources() = runBlocking {
        store.apply("demo", listOf(record(1), record(2, path = "Pictures/Other/2.png")))
        store.complete(IndexSyncEntity("demo", "version", 1), setOf(1, 2))
        val album = dao.folder("demo", "Pictures/Demo/")!!
        assertEquals(1, dao.setAlbumArchive(album.albumId, true, NewItemsPolicy.REMIND))
        val queue = TransferQueue(db)
        val candidate = dao.receiptRecoveryCandidates("host", true, "", 64).single()
        val other = dao.receiptRecoveryCandidates("host", false, "", 64).single()
        assertEquals(1L, candidate.mediaStoreId)
        assertEquals(2L, other.mediaStoreId)
        dao.putItems(listOf(other.copy(generationModified = 2)))
        val matches = listOf(RecoveredReceipt(candidate, "a".repeat(64), "Demo/1.png"),
            RecoveredReceipt(other, "b".repeat(64), "Other/2.png"))
        repeat(2) { queue.restoreReceipts("host", matches) }
        assertTrue(dao.receiptRecoveryCandidates("host", true, "", 64).isEmpty())
        assertEquals(1, db.metadata().receipts(candidate.mediaId).size)
        assertTrue(db.metadata().receipts(other.mediaId).isEmpty())
        assertEquals(1, dao.observeAlbumCards().first().single { it.archiveToCiemnia }.onPcCount)
        assertNull(dao.observeStatsMedia(false).first().single { it.archived }.lastArchiveAt)
    }

    @Test fun albumCardsCountOnlyVisibleItemsAndPreferAnEligibleCover() = runBlocking {
        store.apply("demo", (1L..4L).map { record(it) })
        val album = dao.observeAlbums().first().single()
        val items = (1L..4L).map { dao.storeItem("demo", it)!! }
        dao.putItems(items.mapIndexed { index, item ->
            item.copy(takenAt = index.toLong(), isPrivate = index == 3, ownerPackageName = "demo.hidden".takeIf { index == 2 })
        })
        db.metadata().putHideRule(HideRuleEntity("source", HideRuleType.BY_APP, sourceApp = "demo.hidden"))
        assertEquals(0, dao.setAlbumCover(items[0].mediaId, "another-album"))
        assertEquals(1, dao.setAlbumCover(items[0].mediaId, album.albumId))
        assertEquals(0, dao.setAlbumCover(items[2].mediaId))
        assertEquals(0, dao.setAlbumCover(items[3].mediaId))
        val custom = dao.observeAlbumCards().first().single()
        assertEquals(items[0].mediaId, custom.cover?.mediaId)
        assertEquals(2, custom.itemCount)
        assertEquals(1L, custom.latest)
        dao.markMissing("demo", listOf(1L))
        val fallback = dao.observeAlbumCards().first().single()
        assertEquals(items[1].mediaId, fallback.cover?.mediaId)
        assertEquals(listOf(items[1].mediaId), dao.observeAlbumGrid(album.albumId).first().map { it.mediaId })
        assertEquals(1, dao.setAlbumSort(album.albumId, SortField.NAME, SortDirection.ASCENDING))
        assertEquals(SortField.NAME, dao.observeAlbum(album.albumId).first()?.sortField)
        assertEquals(SortDirection.ASCENDING, dao.observeAlbum(album.albumId).first()?.sortDirection)
    }

    @Test fun draftSurvivesMissingFolderAndKeepsItsIdentityWhenFirstIndexed() = runBlocking {
        val draft = AlbumEntity("draft", "demo", "Pictures/Demo/", "Demo", FolderClass.OWN, isDraft = true)
        dao.putAlbum(draft)
        repository.reconcile("demo", FolderPresence { _, _ -> false })
        val empty = dao.observeAlbumCards().first().single()
        assertEquals(draft.albumId, empty.albumId)
        assertEquals(0, empty.itemCount)
        assertNull(empty.cover)
        assertEquals(draft, dao.observeAlbum(draft.albumId).first())
        assertNull(dao.observeAlbumTargets(false).first().single().cover)

        store.apply("demo", listOf(record(1)))
        val saved = requireNotNull(dao.album(draft.albumId))
        assertFalse(saved.isDraft)
        assertEquals(FolderClass.OWN, saved.folderClass)
        val filled = dao.observeAlbumCards().first().single()
        assertEquals(draft.albumId, filled.albumId)
        assertEquals(1, filled.itemCount)
        assertNotNull(filled.cover)
    }

    @Test fun screenshotCollectionUsesOnlyDesignatedFoldersAndFiltersBySource() = runBlocking {
        val paths = listOf("DCIM/Screenshots", "DCIM/ScreenRecorder", "Pictures/Screenshots",
            "Pictures/Screenshots/Nested", "Pictures/Other", "DCIM/Screenshots")
        store.apply("demo", paths.mapIndexed { index, folder ->
            val id = index + 1L
            record(id, path = "$folder/$id.png")
        })
        val items = paths.indices.map { dao.storeItem("demo", it + 1L)!! }
        dao.putItems(items.mapIndexed { index, item ->
            item.copy(takenAt = index.toLong(), sourceApp = if (index % 2 == 0) "demo.first" else "demo.second",
                mediaType = if (index in listOf(1, 4, 5)) MediaType.VIDEO else MediaType.IMAGE, isPrivate = index == 5)
        })
        items.forEach { db.metadata().putFavorite(FavoriteEntity(it.mediaId, time)) }
        val all = dao.observeCollectionGrid(Collection.SCREENSHOTS, null, false).first()
        assertEquals(items.take(3).reversed().map { it.mediaId }, all.map { it.mediaId })
        assertEquals(items[2].mediaId, dao.observeCollectionCover(Collection.SCREENSHOTS).first()?.cover?.mediaId)
        assertEquals(3, dao.observeCollectionCover(Collection.SCREENSHOTS).first()?.itemCount)
        assertEquals(setOf("demo.first", "demo.second"), dao.observeScreenshotSources().first().map { it.packageName }.toSet())
        val filtered = dao.observeCollectionGrid(Collection.SCREENSHOTS, "demo.second", true).first()
        assertEquals(items[1].mediaId, filtered.single().mediaId)
        assertEquals(2, dao.observeCollectionCover(Collection.VIDEOS).first()?.itemCount)
        assertEquals(5, dao.observeCollectionCover(Collection.FAVORITES).first()?.itemCount)
        assertNull(dao.observeCollectionCover(Collection.PRIVATE).first())
    }

    @Test fun majorityIsRecomputedAfterChangesAndClaimIsExplicit() = runBlocking {
        store.apply("demo", listOf(record(1, "com.example.game"), record(2), record(3, "com.example.game")))
        val album = dao.observeAlbums().first().single()
        assertEquals(FolderClass.APP, album.folderClass)
        dao.markMissing("demo", listOf(3))
        repository.reconcile("demo", FolderPresence { _, _ -> null })
        assertEquals(FolderClass.UNKNOWN, dao.album(album.albumId)!!.folderClass)
        repository.claimFolder(album.albumId)
        store.apply("demo", listOf(record(3, "com.example.game")))
        assertEquals(FolderClass.OWN, dao.album(album.albumId)!!.folderClass)
        repository.unclaimFolder(album.albumId)
        assertEquals(FolderClass.APP, dao.album(album.albumId)!!.folderClass)
    }

    @Test fun bulkClaimRollsBackWhenAnyFolderBecameProtected() = runBlocking {
        store.apply("demo", listOf(record(1), record(2, path = "DCIM/Camera/2.png")))
        val albums = dao.observeAlbums().first()
        try { repository.claimFolders(albums.map { it.albumId }.toSet()); fail() } catch (_: IllegalStateException) { }
        assertEquals(setOf(FolderClass.UNKNOWN, FolderClass.SYSTEM), dao.observeAlbums().first().map { it.folderClass }.toSet())
    }

    @Test fun absenceRetainsSettingsForNinetyDaysAndEmptyFolderIsNotMissing() = runBlocking {
        store.apply("demo", listOf(record(1)))
        val initial = dao.observeAlbums().first().single()
        val custom = initial.copy(folderClass = FolderClass.OWN, sortField = SortField.SIZE,
            hideScope = HideScope.APP, coverMediaId = "cover", archiveToCiemnia = true)
        dao.putAlbum(custom)
        dao.markMissing("demo", listOf(1))
        repository.reconcile("demo", FolderPresence { _, _ -> true })
        assertEquals(custom, dao.album(custom.albumId))
        repository.reconcile("demo", FolderPresence { _, _ -> null })
        assertNull(dao.album(custom.albumId)!!.missingSinceMs)
        repository.reconcile("demo", FolderPresence { _, _ -> false })
        val missing = dao.album(custom.albumId)!!
        assertEquals(time, missing.missingSinceMs)
        time += FolderPolicy.RETENTION_MS - 1
        repository.reconcile("demo", FolderPresence { _, _ -> false })
        assertEquals(missing, dao.album(custom.albumId))
        repository.reconcile("demo", FolderPresence { _, _ -> true })
        assertEquals(custom, dao.album(custom.albumId))
    }

    @Test fun expiredSettingsResetWithoutDeletingMediaFavoritesOrReceipts() = runBlocking {
        store.apply("demo", listOf(record(1)))
        val original = dao.observeAlbums().first().single()
        val item = dao.storeItem("demo", 1)!!
        dao.putAlbum(original.copy(folderClass = FolderClass.OWN, missingSinceMs = time,
            hideScope = HideScope.APP, coverMediaId = item.mediaId, sortField = SortField.SIZE,
            archiveToCiemnia = true, newItemsPolicy = NewItemsPolicy.AUTO))
        db.metadata().putFavorite(FavoriteEntity(item.mediaId, time))
        db.metadata().putHideRule(HideRuleEntity("hide", HideRuleType.BY_FOLDER, original.albumId))
        dao.markMissing("demo", listOf(1))
        time += FolderPolicy.RETENTION_MS
        repository.reconcile("demo", FolderPresence { _, _ -> false })
        assertEquals(time - FolderPolicy.RETENTION_MS, dao.album(original.albumId)!!.missingSinceMs)
        assertEquals(FolderClass.UNKNOWN, dao.album(original.albumId)!!.folderClass)
        assertNull(dao.album(original.albumId)!!.sortField)
        repository.reconcile("demo", FolderPresence { _, _ -> true })
        assertEquals(original, dao.album(original.albumId))
        assertNotNull(dao.item(item.mediaId))
        assertNotNull(db.metadata().favorite(item.mediaId))
        assertTrue(db.metadata().hideRules().isEmpty())
    }

    @Test fun samePathOnAnotherVolumeDoesNotInheritClaimAndReturnPreservesId() = runBlocking {
        store.apply("demo", listOf(record(1)))
        val album = dao.observeAlbums().first().single()
        repository.claimFolder(album.albumId)
        dao.markMissing("demo", listOf(1))
        repository.reconcile("demo", FolderPresence { _, _ -> false })
        store.apply("other", listOf(record(1)))
        assertEquals(FolderClass.UNKNOWN, dao.folder("other", album.path)!!.folderClass)
        store.apply("demo", listOf(record(1)))
        assertEquals(album.albumId, dao.folder("demo", album.path)!!.albumId)
        assertEquals(FolderClass.OWN, dao.album(album.albumId)!!.folderClass)
        assertNull(dao.album(album.albumId)!!.missingSinceMs)
    }

    @Test fun relocateKeepsAlbumMetadataAndConflictsAreAtomic() = runBlocking {
        store.apply("demo", listOf(record(1), record(2, path = "Pictures/Other/2.png")))
        val album = dao.folder("demo", "Pictures/Demo/")!!
        repository.claimFolder(album.albumId)
        dao.putAlbum(dao.album(album.albumId)!!.copy(archiveToCiemnia = true))
        repository.relocateAlbum(album.albumId, "Pictures/Renamed")
        assertEquals("Pictures/Renamed/1.png", dao.storeItem("demo", 1)!!.path)
        assertTrue(dao.album(album.albumId)!!.archiveToCiemnia)
        assertEquals(album.albumId, dao.folder("demo", "Pictures/Renamed/")!!.albumId)
        try { repository.relocateAlbum(album.albumId, "Pictures/Other"); fail() } catch (_: android.database.sqlite.SQLiteConstraintException) { }
        assertEquals("Pictures/Renamed/", dao.album(album.albumId)!!.path)
        assertEquals("Pictures/Renamed/1.png", dao.storeItem("demo", 1)!!.path)
    }

    @Test fun selectionOmitsHiddenMissingAndPrivateCovers() = runBlocking {
        store.apply("demo", listOf(record(1), record(2), record(3, path = "Pictures/Hidden/3.png")))
        val private = dao.storeItem("demo", 1)!!
        dao.putItems(listOf(private.copy(isPrivate = true)))
        val album = dao.folder("demo", "Pictures/Demo/")!!
        dao.putAlbum(album.copy(coverMediaId = private.mediaId))
        val hidden = dao.folder("demo", "Pictures/Hidden/")!!
        db.metadata().putHideRule(HideRuleEntity("hide", HideRuleType.BY_FOLDER, hidden.albumId))
        val visible = repository.folders.first().single()
        assertEquals(1, visible.itemCount)
        assertEquals(dao.storeItem("demo", 2)!!.mediaId, visible.visibleCoverId)
        dao.markMissing("demo", listOf(2))
        repository.reconcile("demo", FolderPresence { _, _ -> false })
        assertTrue(repository.folders.first().isEmpty())
    }
}
