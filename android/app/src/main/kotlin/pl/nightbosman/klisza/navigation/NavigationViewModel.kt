package pl.nightbosman.klisza.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.nightbosman.klisza.core.model.ViewerChrome

enum class GalleryTab { PHOTOS, ALBUMS }
enum class GalleryScreen { GALLERY, SETTINGS, CLAIM_FOLDERS, CIEMNIA }

data class ViewerState(val mediaId: String, val chrome: ViewerChrome)

data class NavigationState(
    val tab: GalleryTab = GalleryTab.PHOTOS,
    val screen: GalleryScreen = GalleryScreen.GALLERY,
    val albumId: String? = null,
    val selected: Set<String> = emptySet(),
    val viewer: ViewerState? = null,
) {
    val handlesBack: Boolean get() = screen != GalleryScreen.GALLERY || selected.isNotEmpty() ||
        viewer != null || albumId != null || tab == GalleryTab.ALBUMS
}

class NavigationViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val mutableState = MutableStateFlow(NavigationState(
        tab = GalleryTab.entries.firstOrNull { it.name == saved.get<String>("galleryTab") } ?: GalleryTab.PHOTOS,
        screen = GalleryScreen.entries.firstOrNull { it.name == saved.get<String>("galleryScreen") } ?: GalleryScreen.GALLERY,
        albumId = saved["galleryAlbum"],
        selected = saved.get<ArrayList<String>>("gallerySelection")?.toSet().orEmpty(),
        viewer = saved.get<String>("viewerMedia")?.let { id ->
            ViewerState(id, ViewerChrome.entries.firstOrNull { it.name == saved.get<String>("viewerChrome") }
                ?: ViewerChrome.VISIBLE)
        },
    ))
    val state = mutableState.asStateFlow()

    fun selectTab(tab: GalleryTab) {
        val current = state.value
        if (current.screen == GalleryScreen.GALLERY && current.albumId == null && current.selected.isEmpty() && current.viewer == null)
            update(current.copy(tab = tab))
    }

    fun open(screen: GalleryScreen) = update(state.value.copy(screen = screen, viewer = null))
    fun openAlbum(albumId: String) = update(NavigationState(tab = GalleryTab.ALBUMS, albumId = albumId))
    fun select(mediaIds: Set<String>) = update(state.value.copy(selected = mediaIds.toSet()))

    fun openViewer(mediaId: String, chrome: ViewerChrome) {
        val current = state.value
        if (current.screen == GalleryScreen.GALLERY && current.selected.isEmpty() && current.viewer == null)
            update(current.copy(viewer = ViewerState(mediaId, chrome)))
    }

    fun viewMedia(mediaId: String) {
        val current = state.value
        val viewer = current.viewer ?: return
        if (viewer.mediaId != mediaId) update(current.copy(viewer = viewer.copy(mediaId = mediaId)))
    }

    fun toggleViewerChrome() {
        val current = state.value
        val viewer = current.viewer ?: return
        val chrome = if (viewer.chrome == ViewerChrome.VISIBLE) ViewerChrome.HIDDEN else ViewerChrome.VISIBLE
        update(current.copy(viewer = viewer.copy(chrome = chrome)))
    }

    fun back(): Boolean {
        val current = state.value
        val next = when {
            current.viewer != null -> current.copy(viewer = null)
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
        saved["viewerMedia"] = value.viewer?.mediaId
        saved["viewerChrome"] = value.viewer?.chrome?.name
        mutableState.value = value
    }
}
