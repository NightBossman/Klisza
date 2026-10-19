package pl.nightbosman.klisza.photos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import pl.nightbosman.klisza.core.data.MediaDao
import pl.nightbosman.klisza.core.model.GridMediaItem

data class PhotosState(val items: List<GridMediaItem> = emptyList(), val loading: Boolean = true,
    val failed: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class PhotosViewModel(dao: MediaDao) : ViewModel() {
    private val reload = MutableStateFlow(0)
    val state: StateFlow<PhotosState> = reload.flatMapLatest {
        dao.observePhotos().distinctUntilChanged().map { PhotosState(it, loading = false) }
            .catch { emit(PhotosState(loading = false, failed = true)) }
            .flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhotosState())
    fun retry() { reload.value++ }
}
