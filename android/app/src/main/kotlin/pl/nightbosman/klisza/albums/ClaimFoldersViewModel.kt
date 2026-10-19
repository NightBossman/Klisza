package pl.nightbosman.klisza.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.ClaimFolder
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.throttleLatest

data class ClaimFoldersState(
    val folders: List<ClaimFolder> = emptyList(),
    val selected: Set<String> = emptySet(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val failed: Boolean = false,
)

class ClaimFoldersViewModel(private val repository: AlbumRepository,
    private val saved: SavedStateHandle) : ViewModel() {
    private val mutableState = MutableStateFlow(ClaimFoldersState(
        selected = saved.get<ArrayList<String>>("selectedFolders")?.toSet().orEmpty()))
    val state = mutableState.asStateFlow()
    private var observation: Job? = null

    init { reload() }

    fun reload() {
        observation?.cancel()
        mutableState.update { it.copy(loading = true, failed = false) }
        observation = viewModelScope.launch {
            repository.folders.throttleLatest(INDEX_UPDATE_PERIOD_MS).catch { error ->
                if (error is CancellationException) throw error
                mutableState.update { it.copy(loading = false, failed = true) }
            }.collect { folders ->
                val eligible = folders.filter { it.itemCount > 0 && it.album.folderClass == FolderClass.UNKNOWN }
                    .map { it.album.albumId }.toSet()
                val selected = state.value.selected.intersect(eligible)
                saveSelection(selected)
                mutableState.update { it.copy(folders = folders.filter { folder -> folder.itemCount > 0 },
                    selected = selected, loading = false) }
            }
        }
    }

    fun toggle(albumId: String) {
        val current = state.value
        if (current.saving || current.folders.none { it.album.albumId == albumId && it.album.folderClass == FolderClass.UNKNOWN }) return
        val selected = if (albumId in current.selected) current.selected - albumId else current.selected + albumId
        saveSelection(selected)
        mutableState.update { it.copy(selected = selected, failed = false) }
    }

    fun clearSelection() {
        saveSelection(emptySet())
        mutableState.update { it.copy(selected = emptySet(), failed = false) }
    }

    fun claim(success: () -> Unit) = write({ repository.claimFolders(state.value.selected) }) {
        clearSelection()
        success()
    }

    fun unclaim(albumId: String) = write({ repository.unclaimFolder(albumId) }) {}

    private fun write(action: suspend () -> Unit, success: () -> Unit) {
        if (state.value.saving || state.value.loading) return
        mutableState.update { it.copy(saving = true, failed = false) }
        viewModelScope.launch {
            try {
                action()
                success()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableState.update { it.copy(failed = true) }
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
        }
    }

    private fun saveSelection(selected: Set<String>) { saved["selectedFolders"] = ArrayList(selected) }
}
