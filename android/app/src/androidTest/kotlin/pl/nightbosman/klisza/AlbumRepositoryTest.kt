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
