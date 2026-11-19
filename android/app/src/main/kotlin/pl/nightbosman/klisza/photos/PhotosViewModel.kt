package pl.nightbosman.klisza.photos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.core.data.MediaDao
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
class PhotosViewModel(private val dao: MediaDao, settings: Flow<AppSettings> = flowOf(AppSettings())) : ViewModel() {
    private val reload = MutableStateFlow(0)
    val state: StateFlow<PhotosState> = reload.flatMapLatest {
        combine(dao.observePhotos().throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged(),
            settings.map { MediaSort(it.sortField, it.sortDirection) }.distinctUntilChanged()) { items, sort ->
            PhotosState(sort.sorted(items), loading = false, sort = sort)
        }
            .catch { emit(PhotosState(loading = false, failed = true)) }
            .flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhotosState())
    fun retry() { reload.value++ }
    fun viewerMetadata(mediaId: String) = dao.observeViewerMetadata(mediaId)
}
