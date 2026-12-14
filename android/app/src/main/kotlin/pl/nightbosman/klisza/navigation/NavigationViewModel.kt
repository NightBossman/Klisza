package pl.nightbosman.klisza.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.core.model.ViewerChrome

enum class GalleryTab { PHOTOS, ALBUMS }
enum class GalleryScreen { GALLERY, SETTINGS, CLAIM_FOLDERS, HIDDEN_FOLDERS, CIEMNIA, PRIVATE_TRASH, STATS, CLEANER, ARCHIVE }

data class ViewerState(val mediaId: String, val chrome: ViewerChrome)

data class NavigationState(
    val tab: GalleryTab = GalleryTab.PHOTOS,
    val screen: GalleryScreen = GalleryScreen.GALLERY,
    val albumId: String? = null,
    val selected: Set<String> = emptySet(),
    val viewer: ViewerState? = null,
    val collection: Collection? = null,
    val screenshotSource: String? = null,
    val gridTarget: String? = null,
    val includeHiddenAlbum: Boolean = false,
    val statsTimeline: Boolean = false,
    val monthTarget: YearMonth? = null,
    val cleanerCategory: CleanerCategory? = null,
    val cleanerGroup: String? = null,
    val cleanerFromArchive: Boolean = false,
) {
    val inAlbum: Boolean get() = albumId != null || collection != null
    val inPrivate: Boolean get() = collection == Collection.PRIVATE || screen == GalleryScreen.PRIVATE_TRASH
    val handlesBack: Boolean get() = screen != GalleryScreen.GALLERY || selected.isNotEmpty() ||
        viewer != null || inAlbum || tab == GalleryTab.ALBUMS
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
        collection = Collection.entries.firstOrNull { it.name == saved.get<String>("galleryCollection") },
        screenshotSource = saved["screenshotSource"],
        gridTarget = saved["gridTarget"],
        includeHiddenAlbum = saved["includeHiddenAlbum"] ?: false,
        statsTimeline = saved["statsTimeline"] ?: false,
        monthTarget = saved.get<String>("monthTarget")?.let(YearMonth::parse),
        cleanerCategory = CleanerCategory.entries.firstOrNull { it.name == saved.get<String>("cleanerCategory") },
        cleanerGroup = saved["cleanerGroup"],
        cleanerFromArchive = saved["cleanerFromArchive"] ?: false,
    ))
    val state = mutableState.asStateFlow()
    private var persistedInitialized = false

    fun selectTab(tab: GalleryTab) {
        val current = state.value
        if (current.screen == GalleryScreen.GALLERY && !current.inAlbum && current.selected.isEmpty() && current.viewer == null)
            update(if (tab == GalleryTab.PHOTOS) current.copy(tab = tab) else
                current.copy(tab = tab, statsTimeline = false, monthTarget = null))
    }

    fun open(screen: GalleryScreen) = update(state.value.copy(screen = screen, viewer = null))
    fun openAlbum(albumId: String) = update(NavigationState(tab = GalleryTab.ALBUMS, albumId = albumId))

    internal fun openArchiveCleaner() {
        val current = state.value
        if (current.screen == GalleryScreen.ARCHIVE)
            update(current.copy(screen = GalleryScreen.CLEANER, cleanerFromArchive = true))
    }

    fun openCleanerCategory(category: CleanerCategory) {
        val current = state.value
        if (current.screen == GalleryScreen.CLEANER)
            update(current.copy(cleanerCategory = category, viewer = null, cleanerGroup = null, selected = emptySet()))
    }

    fun openCleanerViewer(mediaId: String, group: String?, chrome: ViewerChrome) {
        val current = state.value
        if (current.screen == GalleryScreen.CLEANER && current.cleanerCategory != null && current.viewer == null)
            update(current.copy(viewer = ViewerState(mediaId, chrome), cleanerGroup = group))
    }

    fun revealInGrid(mediaId: String, albumId: String?, includeHidden: Boolean = false) {
        update(NavigationState(tab = if (albumId == null) GalleryTab.PHOTOS else GalleryTab.ALBUMS,
            albumId = albumId, gridTarget = mediaId, includeHiddenAlbum = albumId != null && includeHidden))
    }

    fun consumeGridTarget(mediaId: String) {
        val current = state.value
        if (current.gridTarget == mediaId) update(current.copy(gridTarget = null))
    }

    fun openStatsMonth(month: YearMonth) = update(NavigationState(statsTimeline = true, monthTarget = month))

    fun consumeMonthTarget(month: YearMonth) {
        val current = state.value
        if (current.monthTarget == month) update(current.copy(monthTarget = null))
    }

    fun clearStatsTimeline() {
        val current = state.value
        if (current.statsTimeline) update(current.copy(statsTimeline = false, monthTarget = null))
    }
    fun openCollection(collection: Collection) = update(NavigationState(tab = GalleryTab.ALBUMS, collection = collection))
    fun clearPrivateSelection() {
        val current = state.value
        if (current.collection == Collection.PRIVATE && (current.viewer != null || current.selected.isNotEmpty()))
            update(current.copy(viewer = null, selected = emptySet()))
    }
    fun filterScreenshots(source: String?) {
        val current = state.value
        if (current.collection == Collection.SCREENSHOTS && current.selected.isEmpty() && current.viewer == null)
            update(current.copy(screenshotSource = source))
    }
    fun select(mediaIds: Set<String>) {
        val current = state.value
        if (mediaIds == current.selected) return
        update(current.copy(selected = if (mediaIds.isEmpty()) emptySet() else HashSet(mediaIds)))
    }

    fun openViewer(mediaId: String, chrome: ViewerChrome) {
        val current = state.value
        if (current.screen in setOf(GalleryScreen.GALLERY, GalleryScreen.STATS) && current.selected.isEmpty() && current.viewer == null)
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
            current.viewer != null -> current.copy(viewer = null, cleanerGroup = null)
            current.screen == GalleryScreen.CLEANER && current.selected.isNotEmpty() -> current.copy(selected = emptySet())
            current.screen == GalleryScreen.CLEANER && current.cleanerCategory != null -> current.copy(cleanerCategory = null)
            current.screen == GalleryScreen.CLEANER && current.cleanerFromArchive ->
                current.copy(screen = GalleryScreen.ARCHIVE, cleanerFromArchive = false)
            current.screen in setOf(GalleryScreen.CLAIM_FOLDERS, GalleryScreen.HIDDEN_FOLDERS) ->
                current.copy(screen = GalleryScreen.SETTINGS)
            current.screen != GalleryScreen.GALLERY -> current.copy(screen = GalleryScreen.GALLERY)
            current.selected.isNotEmpty() -> current.copy(selected = emptySet())
            current.inAlbum -> current.copy(tab = GalleryTab.ALBUMS, albumId = null, collection = null, screenshotSource = null,
                gridTarget = null, includeHiddenAlbum = false)
            current.tab == GalleryTab.ALBUMS -> current.copy(tab = GalleryTab.PHOTOS)
            else -> return false
        }
        update(next)
        return true
    }

    private fun update(value: NavigationState) {
        val previous = mutableState.value
        val init = !persistedInitialized
        if (init || previous.tab != value.tab) saved["galleryTab"] = value.tab.name
        if (init || previous.screen != value.screen) saved["galleryScreen"] = value.screen.name
        if (init || previous.albumId != value.albumId) saved["galleryAlbum"] = value.albumId
        if (init || previous.collection != value.collection) saved["galleryCollection"] = value.collection?.name
        if (init || previous.screenshotSource != value.screenshotSource) saved["screenshotSource"] = value.screenshotSource
        if (init || previous.gridTarget != value.gridTarget) saved["gridTarget"] = value.gridTarget
        if (init || previous.includeHiddenAlbum != value.includeHiddenAlbum) saved["includeHiddenAlbum"] = value.includeHiddenAlbum
        if (init || previous.statsTimeline != value.statsTimeline) saved["statsTimeline"] = value.statsTimeline
        if (init || previous.monthTarget != value.monthTarget) saved["monthTarget"] = value.monthTarget?.toString()
        if (init || previous.cleanerCategory != value.cleanerCategory) saved["cleanerCategory"] = value.cleanerCategory?.name
        if (init || previous.cleanerGroup != value.cleanerGroup) saved["cleanerGroup"] = value.cleanerGroup
        if (init || previous.cleanerFromArchive != value.cleanerFromArchive) saved["cleanerFromArchive"] = value.cleanerFromArchive
        val private = value.inPrivate
        val wasPrivate = previous.inPrivate
        if (init || private != wasPrivate || previous.selected != value.selected) {
            saved["gallerySelection"] = ArrayList(if (private) emptySet() else value.selected)
        }
        val nextMedia = value.viewer?.mediaId.takeUnless { private }
        val prevMedia = previous.viewer?.mediaId.takeUnless { wasPrivate }
        if (init || nextMedia != prevMedia) saved["viewerMedia"] = nextMedia
        val nextChrome = value.viewer?.chrome?.name.takeUnless { private }
        val prevChrome = previous.viewer?.chrome?.name.takeUnless { wasPrivate }
        if (init || nextChrome != prevChrome) saved["viewerChrome"] = nextChrome
        persistedInitialized = true
        mutableState.value = value
    }
}
