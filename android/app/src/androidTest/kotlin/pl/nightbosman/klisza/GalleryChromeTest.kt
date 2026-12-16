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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import java.text.Collator
import pl.nightbosman.klisza.albums.AlbumScreen
import pl.nightbosman.klisza.albums.AlbumsState
import pl.nightbosman.klisza.albums.AlbumsTab
import pl.nightbosman.klisza.core.data.AlbumCard
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.MediaSort
import pl.nightbosman.klisza.core.model.NewItemsPolicy
import pl.nightbosman.klisza.ciemnia.DarkroomStatusCard
import pl.nightbosman.klisza.core.designsystem.KliszaTheme
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.navigation.GalleryTab
import pl.nightbosman.klisza.stats.STATS_RESOLUTIONS_SHOWN
import pl.nightbosman.klisza.stats.StatsAnalysis
import pl.nightbosman.klisza.stats.StatsBreakdowns
import pl.nightbosman.klisza.stats.StatsCount
import pl.nightbosman.klisza.stats.StatsFormatsSection
import pl.nightbosman.klisza.stats.StatsResolution
import pl.nightbosman.klisza.stats.StatsTime
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import pl.nightbosman.klisza.navigation.GalleryShell

class GalleryChromeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = PolishFormats.text(compose.activity.getString(id))

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface { content() } } } }
        compose.waitForIdle()
    }

    @Test fun darkroomIconLeadsTheNameAndButtonsShareOneRowAlignedWithTheContent() {
        var diagnosed = 0
        var disconnected = 0
        show { DarkroomStatusCard("NIGHT-PC", null, false, { diagnosed++ }, onDisconnect = { disconnected++ }) }
        val name = compose.onNodeWithText("NIGHT-PC").getBoundsInRoot()
        val icon = compose.onNodeWithTag("darkroom_icon", useUnmergedTree = true).getBoundsInRoot()
        assertTrue(name.left >= icon.right)
        assertEquals((icon.top + icon.bottom).value / 2, (name.top + name.bottom).value / 2, 1f)
        val diagnose = compose.onNodeWithTag("ciemnia_diagnose").assertTextEquals(text(R.string.ciemnia_diagnostics_title))
        val disconnect = compose.onNodeWithTag("ciemnia_disconnect").assertTextEquals(text(R.string.ciemnia_disconnect))
        val left = diagnose.getBoundsInRoot()
        val right = disconnect.getBoundsInRoot()
        assertEquals(icon.left.value, left.left.value, 1f)
        assertEquals(left.top.value, right.top.value, 1f)
        assertTrue(right.left >= left.right)
        diagnose.performClick()
        disconnect.performClick()
        compose.runOnIdle {
            assertEquals(1, diagnosed)
            assertEquals(1, disconnected)
        }
    }

    @Test fun videoResolutionsShowTheTopTenUntilExpandedAndCollapseAgain() {
        val resolutions = (1..12).map { StatsCount<StatsResolution?>(StatsResolution(100 + it, 200), 13 - it) }
        val stats = StatsBreakdowns(emptyList(), resolutions, emptyList(), StatsAnalysis(0, 0), emptyList(),
            StatsAnalysis(0, 0), StatsTime(emptyMap(), emptyMap(), emptyList(), emptyList(), null),
            emptyList(), emptyList(), emptyList())
        show { Column(Modifier.verticalScroll(rememberScrollState())) { StatsFormatsSection(stats) } }
        fun shown() = compose.onAllNodes(hasText("×200", substring = true)).fetchSemanticsNodes().size
        assertEquals(STATS_RESOLUTIONS_SHOWN, shown())
        compose.onNodeWithTag("stats_resolutions_toggle").assertTextContains("12", substring = true).performClick()
        compose.waitForIdle()
        assertEquals(12, shown())
        compose.onNodeWithTag("stats_resolutions_toggle").assertTextEquals(text(R.string.stats_collapse)).performClick()
        compose.waitForIdle()
        assertEquals(STATS_RESOLUTIONS_SHOWN, shown())
    }

    @Test fun cameraSectionStandsApartAndTheThirdAlbumRowStartsBelowTheFold() {
        fun card(id: String, path: String, folderClass: FolderClass) =
            AlbumCard(id, id, path, folderClass, false, NewItemsPolicy.NONE, 12, 0, null, null)
        val own = (1..9).map { card("own$it", "Pictures/Own$it/", FolderClass.OWN) }
        val state = AlbumsState(listOf(card("camera", "DCIM/Camera/", FolderClass.SYSTEM)) + own, loading = false)
        show { GalleryShell(GalleryTab.ALBUMS, {}, {}, {}, photos = {}, albums = { AlbumsTab(state, onNewAlbum = {}) }) }
        compose.onNodeWithText(text(R.string.albums_capture)).assertDoesNotExist()
        val density = compose.activity.resources.displayMetrics.density
        fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()
        val shortcuts = bounds("album_collections")
        val camera = bounds("album_card_camera")
        val heading = compose.onNodeWithText(text(R.string.albums_own)).getBoundsInRoot()
        assertEquals(20f, (camera.top - shortcuts.bottom).value, 1f)
        assertEquals(40f, (heading.top - camera.bottom).value, 1f)
        val insets = androidx.core.view.ViewCompat.getRootWindowInsets(compose.activity.window.decorView)!!
        val navigation = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom / density
        val fold = compose.onRoot().getBoundsInRoot().bottom.value - navigation
        assertTrue("second row must fit", bounds("album_card_own6").bottom.value <= fold)
        assertTrue("third row must stay below", compose.onAllNodesWithTag("album_card_own7").fetchSemanticsNodes()
            .all { it.boundsInRoot.top / density >= fold })
    }

    @Test fun videosAndScreenshotsJoinTheCameraSection() {
        show { AlbumsTab(AlbumsState(loading = false)) }
        compose.onNodeWithText(text(R.string.albums_capture)).assertDoesNotExist()
        val row = hasAnyAncestor(hasTestTag("album_collections"))
        for (tag in listOf("collection_VIDEOS", "collection_SCREENSHOTS")) {
            compose.onNodeWithTag(tag).assertIsDisplayed()
            compose.onNode(hasTestTag(tag) and row).assertDoesNotExist()
        }
        compose.onNode(hasTestTag("collection_FAVORITES") and row).assertExists()
        compose.onNodeWithText(text(R.string.new_album)).assertDoesNotExist()
    }

    @Test fun addAlbumIsTheThirdOfFourEvenlySpacedShortcuts() {
        var created = 0
        show { AlbumsTab(AlbumsState(loading = false), onNewAlbum = { created++ }) }
        val tags = listOf("collection_FAVORITES", "collection_PRIVATE", "albums_new", "collection_TRASH")
        val bounds = tags.map { compose.onNodeWithTag(it).assertIsDisplayed().getBoundsInRoot() }
        assertEquals(tags, tags.sortedBy { tag -> bounds[tags.indexOf(tag)].left.value })
        val widths = bounds.map { (it.right - it.left).value }
        widths.forEach { assertEquals(widths.first(), it, 1f) }
        val gaps = bounds.zipWithNext { left, right -> (right.left - left.right).value }
        gaps.forEach { assertEquals(gaps.first(), it, 1f) }
        compose.onNodeWithTag("albums_new").assertTextEquals(text(R.string.albums_add)).performClick()
        compose.runOnIdle { assertEquals(1, created) }
        show { GalleryShell(GalleryTab.ALBUMS, {}, {}, {}, photos = {}, albums = {}) }
        compose.onNodeWithTag("albums_new").assertDoesNotExist()
    }

    @Test fun albumMenuIsAlphabeticalWithIconsAndDeleteBelowALine() {
        val album = AlbumEntity("a", "external_primary", "Pictures/Demo/", "Demo", FolderClass.OWN, archiveToCiemnia = true)
        show {
            AlbumScreen(album, null, null, {}, {}, MediaSort(), {}, {}, emptyList(), null, {}, null, onPickCover = {},
                onRename = {}, selectionActions = {}, onHide = {}, onDeleteAlbum = {}, onCleaner = {},
                onArchiveSettings = {}, onSendMissing = {}, onArchive = {}) {}
        }
        compose.onNodeWithContentDescription(PolishFormats.text(compose.activity.getString(R.string.claim_folder_menu, "Demo")))
            .performClick()
        compose.waitForIdle()
        val rows = compose.onAllNodes(hasClickAction() and hasAnyAncestor(isPopup())).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.top }
        val labels = rows.map { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }
        val collator = Collator.getInstance(PolishFormats.locale)
        assertEquals(text(R.string.album_delete_action), labels.last())
        assertEquals(labels.dropLast(1).sortedWith(collator), labels.dropLast(1))
        assertTrue(labels.size >= 9)
        val line = compose.onNodeWithTag("menu_divider", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(line.top >= rows[rows.size - 2].boundsInRoot.bottom - 1f)
        assertTrue(line.bottom <= rows.last().boundsInRoot.top + 1f)
    }

    @Test fun collectionsKeepAMenuNextToTheIndicator() {
        var sorted: MediaSort? = null
        show {
            AlbumScreen(null, Collection.VIDEOS, null, {}, {}, MediaSort(), { sorted = it }, {}, emptyList(), null, {}, null,
                onPickCover = null, onRename = null, selectionActions = {},
                ciemniaAction = { androidx.compose.foundation.layout.Spacer(Modifier.size(48.dp).testTag("indicator")) }) {}
        }
        val indicator = compose.onNodeWithTag("indicator").getBoundsInRoot()
        val menu = compose.onNodeWithTag("album_menu").assertIsDisplayed()
        assertTrue(menu.getBoundsInRoot().left >= indicator.right - 1.dp)
        menu.performClick()
        compose.onNode(hasText(text(R.string.sort_title)) and hasAnyAncestor(isPopup())).performClick()
        compose.onNode(isDialog()).assertExists()
        compose.runOnIdle { assertEquals(null, sorted) }
    }

    @Test fun openingAThreeDotMenuDimsTheScreenAndClosingRestoresIt() {
        show {
            GalleryShell(GalleryTab.PHOTOS, {}, {}, {}, photos = {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().testTag("photos_area"))
            }, albums = {})
        }
        fun brightness() = compose.onNodeWithTag("photos_area").captureToImage().asAndroidBitmap().let {
            val pixel = it.getPixel(it.width / 2, it.height / 2)
            (android.graphics.Color.red(pixel) + android.graphics.Color.green(pixel) + android.graphics.Color.blue(pixel)) / 3
        }
        val before = brightness()
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.waitForIdle()
        val open = brightness()
        assertTrue("$before -> $open", open < before * .7)
        compose.onNode(hasText(text(R.string.settings_title)) and hasAnyAncestor(isPopup())).performClick()
        compose.waitForIdle()
        assertEquals(before.toFloat(), brightness().toFloat(), 2f)
    }

    @Test fun albumContentStartsOneTouchTargetBelowTheStatusBar() {
        show {
            AlbumScreen(null, Collection.VIDEOS, null, {}, {}, MediaSort(), {}, {}, emptyList(), null, {}, null,
                onPickCover = null, onRename = null, selectionActions = {}) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().testTag("album_grid"))
            }
        }
        val density = compose.activity.resources.displayMetrics.density
        val insets = androidx.core.view.ViewCompat.getRootWindowInsets(compose.activity.window.decorView)!!
        val status = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top / density
        val grid = compose.onNodeWithTag("album_grid").getBoundsInRoot()
        assertEquals(status + 48f, grid.top.value, 1f)
        compose.onNodeWithContentDescription(text(R.string.navigation_back)).assertIsDisplayed()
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
