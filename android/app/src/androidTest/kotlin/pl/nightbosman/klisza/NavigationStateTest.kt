package pl.nightbosman.klisza

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.navigation.*

class NavigationStateTest {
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
