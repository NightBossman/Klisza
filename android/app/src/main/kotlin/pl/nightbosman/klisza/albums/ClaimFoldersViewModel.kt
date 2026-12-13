package pl.nightbosman.klisza.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

private sealed interface FolderLoad {
    data object Loading : FolderLoad
    data class Ready(val folders: List<ClaimFolder>, val eligible: Set<String>) : FolderLoad
    data object Failed : FolderLoad
}

@OptIn(ExperimentalCoroutinesApi::class)
class ClaimFoldersViewModel(private val repository: AlbumRepository,
    private val saved: SavedStateHandle) : ViewModel() {
    private val initialSelected = saved.get<ArrayList<String>>("selectedFolders")?.toSet().orEmpty()
    private val reloadTrigger = MutableStateFlow(0)
    private val selectedFlow = MutableStateFlow(initialSelected)
    private val savingFlow = MutableStateFlow(false)
    private val writeFailedFlow = MutableStateFlow(false)
    private var latestEligible: Set<String> = emptySet()
    private var loading = true

    private val folderLoad: Flow<FolderLoad> = reloadTrigger.flatMapLatest {
        repository.folders.throttleLatest(INDEX_UPDATE_PERIOD_MS).map<List<ClaimFolder>, FolderLoad> { folders ->
            val nonEmpty = folders.filter { it.itemCount > 0 }
            val eligible = nonEmpty.filter { it.album.folderClass == FolderClass.UNKNOWN }
                .mapTo(HashSet()) { it.album.albumId }
            FolderLoad.Ready(nonEmpty, eligible)
        }.onStart { emit(FolderLoad.Loading) }.catch { error ->
            if (error is CancellationException) throw error
            emit(FolderLoad.Failed)
        }.flowOn(Dispatchers.Default)
    }

    // Stop observing Room after leaving the screen so folder stats queries do not re-run during gallery sync.
    val state: StateFlow<ClaimFoldersState> = combine(folderLoad, selectedFlow, savingFlow,
        writeFailedFlow) { load, selected, saving, writeFailed ->
        when (load) {
            FolderLoad.Loading -> {
                loading = true
                ClaimFoldersState(selected = selected, loading = true, saving = saving, failed = writeFailed)
            }
            FolderLoad.Failed -> {
                loading = false
                ClaimFoldersState(selected = selected, loading = false, saving = saving, failed = true)
            }
            is FolderLoad.Ready -> {
                loading = false
                latestEligible = load.eligible
                val valid = selected.intersect(load.eligible)
                if (valid != selected) {
                    saveSelection(valid)
                    selectedFlow.value = valid
                }
                ClaimFoldersState(load.folders, valid, loading = false, saving = saving, failed = writeFailed)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClaimFoldersState(selected = initialSelected))

    fun reload() {
        writeFailedFlow.value = false
        reloadTrigger.value++
    }

    fun toggle(albumId: String) {
        if (savingFlow.value || albumId !in latestEligible) return
        val current = selectedFlow.value.intersect(latestEligible)
        val selected = if (albumId in current) current - albumId else current + albumId
        saveSelection(selected)
        writeFailedFlow.value = false
        selectedFlow.value = selected
    }

    fun clearSelection() {
        saveSelection(emptySet())
        writeFailedFlow.value = false
        selectedFlow.value = emptySet()
    }

    fun claim(success: () -> Unit) {
        val ids = selectedFlow.value.intersect(latestEligible)
        write({ repository.claimFolders(ids) }) {
            clearSelection()
            success()
        }
    }

    fun unclaim(albumId: String) = write({ repository.unclaimFolder(albumId) }) {}

    private fun write(action: suspend () -> Unit, success: () -> Unit) {
        if (savingFlow.value || loading) return
        savingFlow.value = true
        writeFailedFlow.value = false
        viewModelScope.launch {
            try {
                action()
                success()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                writeFailedFlow.value = true
            } finally {
                savingFlow.value = false
            }
        }
    }

    private fun saveSelection(selected: Set<String>) { saved["selectedFolders"] = ArrayList(selected) }
}
