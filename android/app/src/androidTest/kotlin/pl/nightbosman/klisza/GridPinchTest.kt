package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.albums.AlbumsTab
import pl.nightbosman.klisza.photos.*

class GridPinchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val rows = (0 until 2000).map { index ->
        GridMediaItem("demo-$index", "external_primary", index.toLong(), "demo-$index.png", "demo-$index.png",
            MediaType.IMAGE, 100, 1, 1000, 1000, null)
    }
    private var density by mutableStateOf(GridDensity.COLS_4)
    private var tab by mutableStateOf(GalleryTab.PHOTOS)
    private var enabled by mutableStateOf(true)
    private var active by mutableStateOf(true)
    private var settings by mutableStateOf(false)
    private var changes = 0
    private lateinit var grid: LazyGridState

    private fun render(animations: Boolean = false, count: Int = rows.size) {
        compose.runOnUiThread { compose.activity.setContent {
            KliszaTheme { CompositionLocalProvider(LocalKliszaAnimationsEnabled provides animations) { Surface {
                val holder = rememberSaveableStateHolder()
                if (settings) SettingsScreen(AppSettings(gridDensity = density), false, false, { settings = false }, {}, {}, {}, {})
                else holder.SaveableStateProvider("gallery") {
                    GalleryShell(tab, { tab = it }, { settings = true }, {}, photos = {
                        val state = rememberLazyGridState()
                        SideEffect { grid = state }
                        MediaGrid(rows.take(count), active && tab == GalleryTab.PHOTOS, { null }, {}, grid = state,
                            density = density, densityEnabled = enabled, onDensityChange = { density = it; changes++ })
                    }, albums = { AlbumsTab() })
                }
            } } }
        } }
        compose.waitUntil(5000) { ::grid.isInitialized && grid.layoutInfo.visibleItemsInfo.isNotEmpty() }
    }

    private fun focus(): Pair<String, Offset> {
        var result: Pair<String, Offset>? = null
        compose.runOnIdle {
            val topPad = grid.layoutInfo.beforeContentPadding
            val center = Offset(grid.layoutInfo.viewportSize.width / 2f, grid.layoutInfo.viewportSize.height / 2f)
            val tile = grid.layoutInfo.visibleItemsInfo.filter { it.key is String }.minBy {
                (Offset(it.offset.x + it.size.width / 2f, it.offset.y + topPad + it.size.height / 2f) - center).getDistanceSquared()
            }
            result = tile.key as String to Offset(tile.offset.x + tile.size.width / 2f, tile.offset.y + topPad + tile.size.height / 2f)
        }
        return result!!
    }

    private fun pinch(point: Offset, scale: Float, finish: Boolean = true) {
        compose.onNodeWithTag("photos_content").performTouchInput {
            val radius = 160f
            down(0, point - Offset(radius, 0f)); down(1, point + Offset(radius, 0f))
            for (step in 1..12) {
                val distance = radius * (1f + (scale - 1f) * step / 12)
                updatePointerTo(0, point - Offset(distance, 0f))
                updatePointerTo(1, point + Offset(distance, 0f))
                move(20)
            }
            if (finish) { up(0); up(1) }
        }
    }

    private fun assertAnchor(id: String, point: Offset) {
        compose.runOnIdle {
            val topPad = grid.layoutInfo.beforeContentPadding
            val tile = grid.layoutInfo.visibleItemsInfo.single { it.key == id }
            val tileTop = tile.offset.y + topPad
            val gap = compose.activity.resources.displayMetrics.density * 2f
            assertTrue("anchor x $point in (${tile.offset.x}, $tileTop), ${tile.size}, gap $gap",
                point.x >= tile.offset.x - gap && point.x <= tile.offset.x + tile.size.width + gap)
            assertTrue("anchor y $point in (${tile.offset.x}, $tileTop), ${tile.size}",
                point.y >= tileTop - 1 && point.y <= tileTop + tile.size.height + 1)
            assertEquals(point.y, tileTop + tile.size.height / 2f, 1.1f)
        }
        compose.onNodeWithTag("tile_$id").assertIsDisplayed()
    }

    @Test fun allFourTransitionsKeepTheTouchedItemUnderFingers() {
        render()
        compose.onNodeWithTag("photos_content").performScrollToIndex(800)
        for ((expected, scale) in listOf(GridDensity.COLS_8 to .6f, GridDensity.COLS_12 to .6f,
            GridDensity.COLS_8 to 1.5f, GridDensity.COLS_4 to 1.5f)) {
            val (id, point) = focus()
            pinch(point, scale)
            compose.runOnIdle { assertEquals(expected, density); assertEquals(GalleryTab.PHOTOS, tab) }
            assertAnchor(id, point)
        }
        assertEquals(4, changes)
    }

    @Test fun oneGestureChangesAtMostOneLevelAndSmallGesturesDoNothing() {
        render()
        pinch(focus().second, .9f)
        assertEquals(0, changes)
        pinch(focus().second, .25f)
        compose.runOnIdle { assertEquals(GridDensity.COLS_8, density); assertEquals(1, changes) }
        pinch(focus().second, .25f)
        compose.runOnIdle { assertEquals(GridDensity.COLS_12, density); assertEquals(2, changes) }
        pinch(focus().second, .5f)
        assertEquals(2, changes)
    }

    @Test fun cancelledPinchAndSingleFingerStillAllowScrollAndPageSwipe() {
        render()
        pinch(focus().second, .95f, finish = false)
        compose.onNodeWithTag("photos_content").performTouchInput { cancel() }
        assertEquals(0, changes)
        compose.onNodeWithTag("photos_content").performTouchInput { swipeUp() }
        compose.runOnIdle { assertTrue(grid.firstVisibleItemIndex > 0) }
        compose.onNodeWithTag("photos_content").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
    }

    @Test fun completedPinchPreservesReflowAcrossSettingsAndTabs() {
        render()
        compose.onNodeWithTag("photos_content").performScrollToIndex(800)
        val (id, point) = focus()
        pinch(point, .6f)
        assertAnchor(id, point)
        compose.runOnIdle { settings = true }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.navigation_back)).performClick()
        assertAnchor(id, point)
        compose.runOnIdle { tab = GalleryTab.ALBUMS }
        compose.runOnIdle { tab = GalleryTab.PHOTOS }
        assertAnchor(id, point)
    }

    @Test fun disabledAndInactiveGridCannotChangePersistedDensity() {
        render()
        compose.runOnIdle { enabled = false }
        pinch(focus().second, .6f)
        assertEquals(0, changes)
        compose.runOnIdle { enabled = true; active = false }
        pinch(focus().second, .6f)
        assertEquals(0, changes)
        compose.runOnIdle { active = true }
        pinch(focus().second, .6f)
        compose.runOnIdle { assertEquals(1, changes) }
    }

    @Test fun animatedTransitionSettlesOnTheSameAnchorAndStops() {
        render(animations = true)
        compose.onNodeWithTag("photos_content").performScrollToIndex(800)
        val (id, point) = focus()
        compose.mainClock.autoAdvance = false
        pinch(point, .6f)
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("grid_zoom_transition").assertExists()
        compose.mainClock.advanceTimeBy(2000)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("grid_zoom_transition").assertDoesNotExist()
        assertAnchor(id, point)
        compose.onNodeWithTag("photos_content").performTouchInput { swipeUp() }
        compose.runOnIdle { assertTrue(grid.firstVisibleItemIndex > 800) }
    }

    @Test fun shortAndEndOfListRemainReachableAtEveryDensity() {
        render(count = 7)
        for (level in GridDensity.entries) {
            compose.runOnIdle { density = level }
            compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
            compose.onNodeWithTag("tile_demo-6").assertIsDisplayed()
        }
    }

    @Test fun pinchingAtTheEndNeverHidesTheFirstOrLastItem() {
        render()
        compose.onNodeWithTag("photos_content").performScrollToIndex(1999)
        for (expected in listOf(GridDensity.COLS_8, GridDensity.COLS_12)) {
            pinch(focus().second, .6f)
            compose.runOnIdle { assertEquals(expected, density) }
            compose.onNodeWithTag("tile_demo-1999").assertIsDisplayed()
        }
        compose.onNodeWithTag("photos_content").performScrollToIndex(0)
        compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
        compose.runOnIdle {
            val keys = grid.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String }
            assertEquals("demo-0", keys.first())
            assertEquals(keys.distinct(), keys)
        }
    }
}
