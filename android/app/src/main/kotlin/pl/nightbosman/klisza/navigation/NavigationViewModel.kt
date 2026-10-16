package pl.nightbosman.klisza.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GalleryTab { PHOTOS, ALBUMS }
enum class GalleryScreen { GALLERY, SETTINGS, CLAIM_FOLDERS, CIEMNIA }

data class NavigationState(
    val tab: GalleryTab = GalleryTab.PHOTOS,
    val screen: GalleryScreen = GalleryScreen.GALLERY,
    val albumId: String? = null,
    val selected: Set<String> = emptySet(),
) {
    val handlesBack: Boolean get() = screen != GalleryScreen.GALLERY || selected.isNotEmpty() ||
        albumId != null || tab == GalleryTab.ALBUMS
}

class NavigationViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val mutableState = MutableStateFlow(NavigationState(
        tab = GalleryTab.entries.firstOrNull { it.name == saved.get<String>("galleryTab") } ?: GalleryTab.PHOTOS,
        screen = GalleryScreen.entries.firstOrNull { it.name == saved.get<String>("galleryScreen") } ?: GalleryScreen.GALLERY,
        albumId = saved["galleryAlbum"],
        selected = saved.get<ArrayList<String>>("gallerySelection")?.toSet().orEmpty(),
    ))
    val state = mutableState.asStateFlow()

    fun selectTab(tab: GalleryTab) {
        if (state.value.screen == GalleryScreen.GALLERY && state.value.albumId == null && state.value.selected.isEmpty())
            update(state.value.copy(tab = tab))
    }

    fun open(screen: GalleryScreen) = update(state.value.copy(screen = screen))
    fun openAlbum(albumId: String) = update(NavigationState(tab = GalleryTab.ALBUMS, albumId = albumId))
    fun select(mediaIds: Set<String>) = update(state.value.copy(selected = mediaIds.toSet()))

    fun back(): Boolean {
        val current = state.value
        val next = when {
            current.screen == GalleryScreen.CLAIM_FOLDERS -> current.copy(screen = GalleryScreen.SETTINGS)
            current.screen != GalleryScreen.GALLERY -> current.copy(screen = GalleryScreen.GALLERY)
            current.selected.isNotEmpty() -> current.copy(selected = emptySet())
            current.albumId != null -> current.copy(tab = GalleryTab.ALBUMS, albumId = null)
            current.tab == GalleryTab.ALBUMS -> current.copy(tab = GalleryTab.PHOTOS)
            else -> return false
        }
        update(next)
        return true
    }

    private fun update(value: NavigationState) {
        saved["galleryTab"] = value.tab.name
        saved["galleryScreen"] = value.screen.name
        saved["galleryAlbum"] = value.albumId
        saved["gallerySelection"] = ArrayList(value.selected)
        mutableState.value = value
    }
}
