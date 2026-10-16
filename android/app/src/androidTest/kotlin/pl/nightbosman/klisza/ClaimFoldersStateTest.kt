package pl.nightbosman.klisza

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.albums.*
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class ClaimFoldersStateTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val db = Room.inMemoryDatabaseBuilder(instrumentation.targetContext, MediaIndex::class.java).build()
    private val repository = AlbumRepository(db)
    private val models = ViewModelStore()
    private var number = 0
    private fun ui(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun model(saved: SavedStateHandle): ClaimFoldersViewModel {
        lateinit var result: ClaimFoldersViewModel
        ui { result = ClaimFoldersViewModel(repository, saved); models.put("${number++}", result) }
        return result
    }
    private suspend fun seed() {
        IndexSyncStore(db).apply("demo", (1L..2L).map { id -> MediaStoreRecord(id, "Pictures/$id/demo.png",
            "demo.png", MediaType.IMAGE, "image/png", 123, modifiedAtMs = 1, generation = 1) })
    }
    private suspend fun ClaimFoldersViewModel.await(predicate: (ClaimFoldersState) -> Boolean) =
        withTimeout(5000) { state.first(predicate) }
    @After fun close() { ui { models.clear() }; db.close() }

    @Test fun selectionSurvivesRestorationAndBulkClaimAndUndoUpdateRoom() = runBlocking {
        seed()
        val saved = SavedStateHandle()
        val first = model(saved)
        first.await { !it.loading }
        val ids = first.state.value.folders.map { it.album.albumId }.toSet()
        ui { ids.forEach(first::toggle) }
        val restored = model(SavedStateHandle(mapOf("selectedFolders" to saved.get<ArrayList<String>>("selectedFolders"))))
        restored.await { !it.loading }
        assertEquals(ids, restored.state.value.selected)
        val done = CompletableDeferred<Unit>()
        ui { restored.claim { done.complete(Unit) } }
        withTimeout(5000) { done.await() }
        restored.await { !it.saving && it.selected.isEmpty() && it.folders.all { folder -> folder.album.folderClass == FolderClass.OWN } }
        assertTrue(db.media().observeAlbums().first().all { it.folderClass == FolderClass.OWN })
        ui { restored.unclaim(ids.first()) }
        restored.await { it.folders.any { folder -> folder.album.albumId == ids.first() && folder.album.folderClass == FolderClass.UNKNOWN } }
        Unit
    }

    @Test fun protectedAndMissingFoldersCannotRemainSelected() = runBlocking {
        seed()
        val model = model(SavedStateHandle())
        model.await { !it.loading }
        val albums = db.media().observeAlbums().first()
        ui { albums.forEach { model.toggle(it.albumId) } }
        db.media().putAlbum(albums[0].copy(folderClass = FolderClass.APP))
        db.media().putAlbum(albums[1].copy(missingSinceMs = 123))
        model.await { it.selected.isEmpty() }
        ui { model.toggle(albums[0].albumId) }
        assertTrue(model.state.value.selected.isEmpty())
        assertTrue(model.state.value.folders.none { it.album.albumId == albums[1].albumId })
    }
}
