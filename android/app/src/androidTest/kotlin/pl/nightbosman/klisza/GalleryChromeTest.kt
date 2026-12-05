package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.albums.AlbumsState
import pl.nightbosman.klisza.albums.AlbumsTab
import pl.nightbosman.klisza.ciemnia.DarkroomStatusCard
import pl.nightbosman.klisza.core.designsystem.KliszaTheme
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.navigation.GalleryTab
import pl.nightbosman.klisza.navigation.GalleryShell

class GalleryChromeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = PolishFormats.text(compose.activity.getString(id))

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface { content() } } } }
        compose.waitForIdle()
    }

    @Test fun darkroomButtonsShareOneRowAlignedWithTheText() {
        var diagnosed = 0
        var disconnected = 0
        show { DarkroomStatusCard("NIGHT-PC", null, false, { diagnosed++ }, onDisconnect = { disconnected++ }) }
        val name = compose.onNodeWithText("NIGHT-PC").getBoundsInRoot()
        val diagnose = compose.onNodeWithTag("ciemnia_diagnose").assertTextEquals(text(R.string.ciemnia_diagnostics_title))
        val disconnect = compose.onNodeWithTag("ciemnia_disconnect").assertTextEquals(text(R.string.ciemnia_disconnect))
        val left = diagnose.getBoundsInRoot()
        val right = disconnect.getBoundsInRoot()
        assertEquals(name.left.value, left.left.value, 1f)
        assertEquals(left.top.value, right.top.value, 1f)
        assertTrue(right.left >= left.right)
        diagnose.performClick()
        disconnect.performClick()
        compose.runOnIdle {
            assertEquals(1, diagnosed)
            assertEquals(1, disconnected)
        }
    }

    @Test fun videosAndScreenshotsJoinTheCameraSection() {
        show { AlbumsTab(AlbumsState(loading = false)) }
        compose.onNodeWithText(text(R.string.albums_capture)).assertIsDisplayed()
        val row = hasAnyAncestor(hasTestTag("album_collections"))
        for (tag in listOf("collection_VIDEOS", "collection_SCREENSHOTS")) {
            compose.onNodeWithTag(tag).assertIsDisplayed()
            compose.onNode(hasTestTag(tag) and row).assertDoesNotExist()
        }
        compose.onNode(hasTestTag("collection_FAVORITES") and row).assertExists()
        compose.onNodeWithText(text(R.string.new_album)).assertDoesNotExist()
    }

    @Test fun newAlbumIsTheRightmostActionOnlyOnAlbums() {
        var tab by mutableStateOf(GalleryTab.ALBUMS)
        var created = 0
        show { GalleryShell(tab, { tab = it }, {}, {}, photos = {}, albums = {}, onNewAlbum = { created++ }) }
        val menu = compose.onNodeWithContentDescription(text(R.string.gallery_menu)).getBoundsInRoot()
        val newAlbum = compose.onNodeWithTag("albums_new").assertContentDescriptionEquals(text(R.string.new_album))
        assertTrue(newAlbum.getBoundsInRoot().left >= menu.right - 1.dp)
        newAlbum.performClick()
        compose.runOnIdle { assertEquals(1, created) }
        compose.onNodeWithTag("tab_PHOTOS").performClick()
        compose.onNodeWithTag("albums_new").assertDoesNotExist()
    }

    @Test fun backArrowSitsInTheHeadingLine() {
        var backs = 0
        show { BackTitle("Centrum Ciemni", { backs++ }) }
        compose.onNodeWithText(text(R.string.navigation_back)).assertDoesNotExist()
        val arrow = compose.onNodeWithContentDescription(text(R.string.navigation_back))
        val title = compose.onNodeWithText("Centrum Ciemni").assertIsDisplayed().getBoundsInRoot()
        val bounds = arrow.getBoundsInRoot()
        assertEquals((title.top + title.bottom).value / 2, (bounds.top + bounds.bottom).value / 2, 1f)
        assertTrue(bounds.right <= title.left)
        arrow.performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }
}
