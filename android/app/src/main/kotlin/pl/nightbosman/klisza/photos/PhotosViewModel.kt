package pl.nightbosman.klisza.photos

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.UserMutationBus
import pl.nightbosman.klisza.core.data.MediaDao
import pl.nightbosman.klisza.core.data.MetadataDao
import pl.nightbosman.klisza.throttleLatest
import pl.nightbosman.klisza.core.model.*

class GridLayoutCache(
    val positions: Map<String, Int>,
    val timeline: PhotosTimeline?,
    val density: GridDensity,
    val zone: ZoneId,
)

internal fun initialPhotosLimit(density: GridDensity): Int = when (density) {
    GridDensity.COLS_4 -> 120
    GridDensity.COLS_8 -> 180
    GridDensity.COLS_12 -> 300
}

internal fun buildPositions(items: List<GridMediaItem>): Map<String, Int> {
    val positions = HashMap<String, Int>(items.size * 2)
    for (index in items.indices) positions[items[index].mediaId] = index
    return positions
}

internal fun buildGridLayout(items: List<GridMediaItem>, sort: MediaSort, density: GridDensity,
    zone: ZoneId, positions: Map<String, Int> = buildPositions(items)): GridLayoutCache {
    val timeline = if (sort.field == SortField.DATE) PhotosTimeline.create(items, density, zone) else null
    return GridLayoutCache(positions, timeline, density, zone)
}

data class PhotosState(val items: List<GridMediaItem> = emptyList(), val loading: Boolean = true,
    val failed: Boolean = false, val sort: MediaSort = MediaSort(), val layout: GridLayoutCache? = null,
    val partial: Boolean = false) {
    // The view model already compared the lists off the main thread; equal content arrives as the same list.
    override fun equals(other: Any?) = other is PhotosState && items === other.items &&
        loading == other.loading && failed == other.failed && sort == other.sort &&
        layout === other.layout && partial == other.partial
    override fun hashCode() = ((((System.identityHashCode(items) * 31 + loading.hashCode()) * 31 +
        failed.hashCode()) * 31 + sort.hashCode()) * 31 + System.identityHashCode(layout)) * 31 + partial.hashCode()
}

private class SortedPhotos(val items: List<GridMediaItem>, val sort: MediaSort,
    val positions: Map<String, Int>, val partial: Boolean)

data class PreloadedPhotos(val minImagePx: Int, val state: PhotosState)

interface StartupPhotos {
    val current: PreloadedPhotos?
    suspend fun awaitReady(): PreloadedPhotos?
}

@OptIn(ExperimentalCoroutinesApi::class)
class PhotosViewModel(private val dao: MediaDao, settings: Flow<AppSettings> = flowOf(AppSettings()),
    private val metadata: MetadataDao? = null,
    private val preloaded: StartupPhotos? = null,
    private val beforeFullLoad: suspend () -> Unit = {},
    private val zone: () -> ZoneId = ZoneId::systemDefault) : ViewModel() {
    private val reload = MutableStateFlow(0)
    private val videoPositions = Mutex()
    val state: StateFlow<PhotosState> = reload.flatMapLatest { attempt ->
        var reused: PhotosState? = null
        val items = settings.map { if (it.smallImageFilter) it.smallImageThresholdPx else 0 }
            .distinctUntilChanged().flatMapLatest { minPx ->
                flow {
                    val snapshot = settings.first()
                    val defaultOrder = snapshot.sortField == SortField.DATE &&
                        snapshot.sortDirection == SortDirection.DESCENDING
                    if (defaultOrder) {
                        // Reuse the application-level initial page when ready, otherwise fetch one fast page directly.
                        val limit = initialPhotosLimit(snapshot.gridDensity)
                        val ready = if (attempt == 0) preloaded?.awaitReady()?.takeIf { it.minImagePx == minPx } else null
                        if (ready != null) {
                            reused = ready.state
                            emit(ready.state.items to ready.state.partial)
                        } else {
                            val first = dao.photosInitialPage(minPx, limit)
                            emit(first to (first.size >= limit))
                        }
                        beforeFullLoad()
                    }
                    emitAll(dao.observePhotos(minPx).throttleLatest(INDEX_UPDATE_PERIOD_MS).map { it to false })
                }.distinctUntilChanged()
            }
        val sortedItems = combine(items,
            settings.map { MediaSort(it.sortField, it.sortDirection) }.distinctUntilChanged()) { (rows, partial), sort ->
            val seed = reused ?: preloaded?.current?.state
            if (seed != null && rows === seed.items && sort == seed.sort && seed.layout != null) {
                SortedPhotos(seed.items, seed.sort, seed.layout.positions, partial)
            } else {
                val ordered = sort.sorted(rows)
                SortedPhotos(ordered, sort, buildPositions(ordered), partial)
            }
        }
        combine(sortedItems, settings.map { it.gridDensity }.distinctUntilChanged()) { prepared, density ->
            val currentZone = zone()
            val seed = reused ?: preloaded?.current?.state
            if (seed != null && prepared.items === seed.items && prepared.sort == seed.sort &&
                seed.partial == prepared.partial &&
                seed.layout?.density == density && seed.layout.zone == currentZone) {
                seed
            } else {
                PhotosState(prepared.items, loading = false, sort = prepared.sort,
                    layout = buildGridLayout(prepared.items, prepared.sort, density, currentZone, prepared.positions),
                    partial = prepared.partial)
            }
        }
            .catch { emit(PhotosState(loading = false, failed = true)) }
            .flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), preloaded?.current?.state ?: PhotosState())
    fun retry() { reload.value++ }
    fun viewerMetadata(mediaId: String) = viewerMetadata(mediaId, includePrivate = false)
    fun viewerMetadata(mediaId: String, includePrivate: Boolean) = dao.observeViewerMetadata(mediaId, includePrivate)
    fun viewerDetails(mediaId: String) = viewerDetails(mediaId, includePrivate = false)
    fun viewerDetails(mediaId: String, includePrivate: Boolean) = dao.observeViewerDetails(mediaId, includePrivate).catch { error ->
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
            if (result != null) UserMutationBus.mark()
            onResult(result)
        }
    }

    internal suspend fun addFavorites(mediaIds: Set<String>, addedAtMs: Long): List<String>? =
        try {
            metadata?.addFavorites(mediaIds, addedAtMs)?.also { UserMutationBus.mark() }
        } catch (_: SQLiteException) {
            Log.w("PhotosViewModel", "Could not add favorites")
            null
        }

    internal suspend fun undoAddedFavorites(mediaIds: List<String>, addedAtMs: Long): Boolean =
        try {
            (metadata?.undoAddedFavorites(mediaIds, addedAtMs) != null).also { if (it) UserMutationBus.mark() }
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
