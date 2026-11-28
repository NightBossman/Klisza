package pl.nightbosman.klisza.photos

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.core.data.MediaDao
import pl.nightbosman.klisza.core.data.MetadataDao
import pl.nightbosman.klisza.throttleLatest
import pl.nightbosman.klisza.core.model.*

data class PhotosState(val items: List<GridMediaItem> = emptyList(), val loading: Boolean = true,
    val failed: Boolean = false, val sort: MediaSort = MediaSort()) {
    // The view model already compared the lists off the main thread; equal content arrives as the same list.
    override fun equals(other: Any?) = other is PhotosState && items === other.items &&
        loading == other.loading && failed == other.failed && sort == other.sort
    override fun hashCode() = ((System.identityHashCode(items) * 31 + loading.hashCode()) * 31 + failed.hashCode()) * 31 + sort.hashCode()
}

@OptIn(ExperimentalCoroutinesApi::class)
class PhotosViewModel(private val dao: MediaDao, settings: Flow<AppSettings> = flowOf(AppSettings()),
    private val metadata: MetadataDao? = null) : ViewModel() {
    private val reload = MutableStateFlow(0)
    private val videoPositions = Mutex()
    val state: StateFlow<PhotosState> = reload.flatMapLatest {
        val items = settings.map { if (it.smallImageFilter) it.smallImageThresholdPx else 0 }
            .distinctUntilChanged().flatMapLatest { dao.observePhotos(it).throttleLatest(INDEX_UPDATE_PERIOD_MS) }
            .distinctUntilChanged()
        combine(items,
            settings.map { MediaSort(it.sortField, it.sortDirection) }.distinctUntilChanged()) { items, sort ->
            PhotosState(sort.sorted(items), loading = false, sort = sort)
        }
            .catch { emit(PhotosState(loading = false, failed = true)) }
            .flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhotosState())
    fun retry() { reload.value++ }
    fun viewerMetadata(mediaId: String) = dao.observeViewerMetadata(mediaId)
    fun viewerDetails(mediaId: String) = dao.observeViewerDetails(mediaId).catch { error ->
        if (error !is SQLiteException) throw error
        emit(null)
    }

    fun toggleFavorites(mediaIds: Set<String>, onResult: (Boolean?) -> Unit) {
        viewModelScope.launch {
            val result = try {
                metadata?.toggleFavorites(mediaIds, System.currentTimeMillis())
            } catch (_: SQLiteException) {
                Log.w("PhotosViewModel", "Could not change favorites")
                null
            }
            onResult(result)
        }
    }

    internal suspend fun addFavorites(mediaIds: Set<String>, addedAtMs: Long): List<String>? =
        try {
            metadata?.addFavorites(mediaIds, addedAtMs)
        } catch (_: SQLiteException) {
            Log.w("PhotosViewModel", "Could not add favorites")
            null
        }

    internal suspend fun undoAddedFavorites(mediaIds: List<String>, addedAtMs: Long): Boolean =
        try {
            metadata?.undoAddedFavorites(mediaIds, addedAtMs) != null
        } catch (_: SQLiteException) {
            Log.w("PhotosViewModel", "Could not undo favorite additions")
            false
        }

    fun recordOpen(mediaId: String) {
        val metadata = metadata ?: return
        val openedAtMs = System.currentTimeMillis()
        viewModelScope.launch {
            try {
                metadata.recordOpen(mediaId, openedAtMs)
            } catch (_: SQLiteException) {
                Log.w("PhotosViewModel", "Could not record media open")
            }
        }
    }

    suspend fun videoPosition(item: GridMediaItem): Long = videoPositions.withLock {
        try {
            metadata?.videoPosition(item.mediaId, item.generationModified, item.modifiedAtMs, item.sizeBytes) ?: 0L
        } catch (_: SQLiteException) {
            Log.w("PhotosViewModel", "Could not read video position")
            0L
        }
    }

    fun saveVideoPosition(item: GridMediaItem, positionMs: Long) {
        val metadata = metadata ?: return
        viewModelScope.launch {
            videoPositions.withLock {
                try {
                    metadata.saveVideoPosition(item.mediaId, item.generationModified, item.modifiedAtMs, item.sizeBytes, positionMs)
                } catch (_: SQLiteException) {
                    Log.w("PhotosViewModel", "Could not save video position")
                }
            }
        }
    }
}
