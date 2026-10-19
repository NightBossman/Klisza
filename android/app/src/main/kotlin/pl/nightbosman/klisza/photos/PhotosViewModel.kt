package pl.nightbosman.klisza.photos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.core.data.MediaDao
import pl.nightbosman.klisza.throttleLatest
import pl.nightbosman.klisza.core.model.GridMediaItem

data class PhotosState(val items: List<GridMediaItem> = emptyList(), val loading: Boolean = true,
    val failed: Boolean = false) {
    // The view model already compared the lists off the main thread; equal content arrives as the same list.
    override fun equals(other: Any?) = other is PhotosState && items === other.items &&
        loading == other.loading && failed == other.failed
    override fun hashCode() = (System.identityHashCode(items) * 31 + loading.hashCode()) * 31 + failed.hashCode()
}

@OptIn(ExperimentalCoroutinesApi::class)
class PhotosViewModel(dao: MediaDao) : ViewModel() {
    private val reload = MutableStateFlow(0)
    val state: StateFlow<PhotosState> = reload.flatMapLatest {
        dao.observePhotos().throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged().map { PhotosState(it, loading = false) }
            .catch { emit(PhotosState(loading = false, failed = true)) }
            .flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhotosState())
    fun retry() { reload.value++ }
}
