package pl.nightbosman.klisza

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.navigation.*

class NavigationStateTest {
    @Test fun statsViewerReturnsToStatsAndGridTargetIsConsumedOnce() {
        val saved = SavedStateHandle()
        val model = NavigationViewModel(saved)
        model.open(GalleryScreen.STATS)
        model.openViewer("record", ViewerChrome.VISIBLE)
        assertTrue(model.back())
        assertEquals(GalleryScreen.STATS, model.state.value.screen)
        model.revealInGrid("record", "album", includeHidden = true)
        val restored = NavigationViewModel(saved)
        assertEquals("album", restored.state.value.albumId)
        assertEquals("record", restored.state.value.gridTarget)
        assertTrue(restored.state.value.includeHiddenAlbum)
        restored.consumeGridTarget("another")
        assertEquals("record", restored.state.value.gridTarget)
        restored.consumeGridTarget("record")
        assertNull(restored.state.value.gridTarget)
        assertTrue(restored.back())
        assertFalse(restored.state.value.includeHiddenAlbum)
    }

    @Test fun privateAlbumRestoresWithoutThePrivateViewerOrSelection() {
        val saved = SavedStateHandle()
        val model = NavigationViewModel(saved)
        model.openCollection(Collection.PRIVATE)
        model.openViewer("private-item", ViewerChrome.HIDDEN)
        model.select(setOf("private-item"))
        val restored = NavigationViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals(Collection.PRIVATE, restored.state.value.collection)
        assertNull(restored.state.value.viewer)
        assertTrue(restored.state.value.selected.isEmpty())
        model.clearPrivateSelection()
        assertEquals(restored.state.value, model.state.value)
    }

    @Test fun collectionAndItsSourceSurviveViewerAndInstanceState() {
        val saved = SavedStateHandle()
        val model = NavigationViewModel(saved)
        model.openCollection(Collection.SCREENSHOTS)
        model.filterScreenshots("demo.source")
        model.openViewer("screenshot", ViewerChrome.VISIBLE)
        val restored = NavigationViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals(model.state.value, restored.state.value)
        assertTrue(restored.back())
        assertEquals("demo.source", restored.state.value.screenshotSource)
        assertTrue(restored.back())
        assertNull(restored.state.value.collection)
        assertNull(restored.state.value.screenshotSource)
        assertEquals(GalleryTab.ALBUMS, restored.state.value.tab)
    }

    @Test fun viewerRestoresTheSettledItemAndChromeBeforeReturningToTheSource() {
        val saved = SavedStateHandle()
        val model = NavigationViewModel(saved)
        model.openViewer("first", ViewerChrome.HIDDEN)
        assertEquals(ViewerChrome.HIDDEN, model.state.value.viewer?.chrome)
        model.viewMedia("second")
        model.toggleViewerChrome()
        val restored = NavigationViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals(ViewerState("second", ViewerChrome.VISIBLE), restored.state.value.viewer)
        assertTrue(restored.back())
        assertNull(restored.state.value.viewer)
        assertEquals(GalleryTab.PHOTOS, restored.state.value.tab)
        assertFalse(restored.back())
    }

    @Test fun backClearsSelectionThenAlbumThenAlbumsThenDelegatesToSystem() {
        val model = NavigationViewModel(SavedStateHandle())
        assertFalse(model.state.value.handlesBack)
        assertFalse(model.back())
        model.openAlbum("demo-album")
        model.select(setOf("demo-media"))
        assertTrue(model.back())
        assertTrue(model.state.value.selected.isEmpty())
        assertEquals("demo-album", model.state.value.albumId)
        assertTrue(model.back())
        assertNull(model.state.value.albumId)
        assertEquals(GalleryTab.ALBUMS, model.state.value.tab)
        assertTrue(model.back())
        assertEquals(GalleryTab.PHOTOS, model.state.value.tab)
        assertFalse(model.back())
    }

    @Test fun settingsAndClaimFoldersReturnToTheOriginatingTab() {
        val model = NavigationViewModel(SavedStateHandle())
        model.selectTab(GalleryTab.ALBUMS)
        model.open(GalleryScreen.SETTINGS)
        model.open(GalleryScreen.CLAIM_FOLDERS)
        model.back()
        assertEquals(GalleryScreen.SETTINGS, model.state.value.screen)
        model.back()
        assertEquals(GalleryScreen.GALLERY, model.state.value.screen)
        assertEquals(GalleryTab.ALBUMS, model.state.value.tab)
        model.open(GalleryScreen.CIEMNIA)
        model.back()
        assertEquals(GalleryTab.ALBUMS, model.state.value.tab)
    }

    @Test fun savedStateRestoresAllNavigationWithoutASecondStack() {
        val saved = SavedStateHandle()
        val first = NavigationViewModel(saved)
        first.openAlbum("demo-album")
        first.select(setOf("demo-media"))
        first.open(GalleryScreen.SETTINGS)
        val restored = NavigationViewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals(first.state.value, restored.state.value)
        restored.back()
        assertEquals(setOf("demo-media"), restored.state.value.selected)
        restored.back()
        assertEquals("demo-album", restored.state.value.albumId)
    }

    @Test fun tabGesturesCannotEscapeSelectionOrAnOpenScreen() {
        val model = NavigationViewModel(SavedStateHandle())
        model.select(setOf("demo-media"))
        model.selectTab(GalleryTab.ALBUMS)
        assertEquals(GalleryTab.PHOTOS, model.state.value.tab)
        model.back()
        model.open(GalleryScreen.SETTINGS)
        model.selectTab(GalleryTab.ALBUMS)
        assertEquals(GalleryTab.PHOTOS, model.state.value.tab)
        model.back()
        model.openAlbum("demo-album")
        model.selectTab(GalleryTab.PHOTOS)
        assertEquals(GalleryTab.ALBUMS, model.state.value.tab)
    }
}
