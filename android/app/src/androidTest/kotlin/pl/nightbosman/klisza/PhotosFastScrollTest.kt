package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.*

class PhotosFastScrollTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val zone = ZoneId.of("Europe/Warsaw")
    private var density by mutableStateOf(GridDensity.COLS_4)
    private var active by mutableStateOf(true)
    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private var rows by mutableStateOf((0 until 1200).map { id ->
        GridMediaItem("demo-$id", "demo", id.toLong(), "demo.png", "demo.png", MediaType.IMAGE,
            100, 1, 1000, if (id >= 1150) null else LocalDate.of(2026 - id / 200, 10, 18)
                .atStartOfDay(zone).toInstant().toEpochMilli(), null)
    })
    private lateinit var grid: LazyGridState
    private fun render(scale: Float = 1f, load: suspend (ThumbnailRequest) -> android.graphics.Bitmap? = { null }) {
        compose.runOnUiThread { compose.activity.setContent {
            val device = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(device.density, scale), LocalKliszaAnimationsEnabled provides false) {
                KliszaTheme(theme) { Surface {
                    val state = rememberLazyGridState()
                    SideEffect { grid = state }
                    MediaGrid(rows, active, load, {}, grid = state, density = density, onDensityChange = { density = it },
                        dateHeaders = true, zone = zone)
                } }
            }
        } }
        compose.waitForIdle()
    }
    private fun reveal() {
        compose.waitUntil(5000) { grid.layoutInfo.maxSpan == density.columns }
        val index = if (grid.firstVisibleItemIndex < 60) 90 else 30
        compose.onNodeWithTag("photos_content").performScrollToIndex(index)
        compose.waitUntil(5000) { compose.onAllNodesWithTag("photos_fast_scroll_handle").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("photos_fast_scroll_handle").assertIsDisplayed()
    }
    private fun seek(value: Float) {
        compose.onNodeWithTag("photos_fast_scroll_handle").performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(value)) }
        compose.waitForIdle()
    }
    private fun capture(name: String) {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir(null), name).outputStream().use {
            check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun handleAppearsAfterScrollingSeeksBothEndsAndUsesUndatedBubble() {
        render()
        compose.onNodeWithTag("photos_fast_scroll_handle").assertDoesNotExist()
        reveal()
        val bounds = compose.onNodeWithTag("photos_fast_scroll_handle").getUnclippedBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= 48 && (bounds.bottom - bounds.top).value >= 48)
        val thumb = compose.onNodeWithTag("photos_fast_scroll_thumb").getUnclippedBoundsInRoot()
        assertEquals(12f, (thumb.right - thumb.left).value, .5f)
        assertEquals(44f, (thumb.bottom - thumb.top).value, .5f)
        assertEquals(4f, (bounds.right - thumb.right).value, .5f)
        seek(1f)
        compose.onNodeWithTag("tile_demo-1199").assertIsDisplayed()
        compose.onNodeWithTag("photos_fast_scroll_bubble").onChild().assertTextEquals("Bez daty")
        assertFalse(grid.canScrollForward)
        seek(0f)
        compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
        compose.onNodeWithTag("photos_fast_scroll_bubble").onChild().assertTextEquals("Październik 2026")
        assertFalse(grid.canScrollBackward)
        reveal()
        seek(0f)
        compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
        assertFalse(grid.canScrollBackward)
        compose.onNodeWithTag("photos_fast_scroll_handle").performSemanticsAction(SemanticsActions.SetProgress) { assertFalse(it(Float.NaN)) }
    }

    @Test fun dragMovesThroughYearsAndReleasesPendingThumbnailReads() {
        val started = ConcurrentHashMap.newKeySet<String>()
        val cancelled = ConcurrentHashMap.newKeySet<String>()
        render(load = { request -> started += request.mediaId
            try { awaitCancellation() } finally { cancelled += request.mediaId }
        })
        reveal()
        val before = grid.firstVisibleItemIndex
        compose.onNodeWithTag("photos_fast_scroll_handle").performTouchInput { down(center); moveBy(Offset(0f, 150f)) }
        compose.waitUntil(5000) { cancelled.containsAll(started) }
        compose.onNodeWithTag("photos_fast_scroll_bubble").assertIsDisplayed()
        val activeThumb = compose.onNodeWithTag("photos_fast_scroll_thumb").getUnclippedBoundsInRoot()
        assertEquals(22f, (activeThumb.right - activeThumb.left).value, .5f)
        assertEquals(52f, (activeThumb.bottom - activeThumb.top).value, .5f)
        assertTrue(grid.firstVisibleItemIndex > before)
        compose.mainClock.advanceTimeBy(2000)
        compose.onNodeWithTag("photos_fast_scroll_handle").assertIsDisplayed()
        val firstMove = grid.firstVisibleItemIndex
        compose.runOnIdle { rows = rows.map { it.copy(generationModified = it.generationModified + 1) } }
        compose.onNodeWithTag("photos_fast_scroll_handle").performTouchInput { moveBy(Offset(0f, 180f)) }
        compose.runOnIdle { assertTrue("The held drag stopped after an index update", grid.firstVisibleItemIndex > firstMove) }
        val secondMove = grid.firstVisibleItemIndex
        compose.runOnIdle { rows = rows.map { it.copy(thumbHash = byteArrayOf(1)) } }
        compose.onNodeWithTag("photos_fast_scroll_handle").performTouchInput { moveBy(Offset(0f, 180f)) }
        compose.runOnIdle { assertTrue("The held drag stopped after enrichment", grid.firstVisibleItemIndex > secondMove) }
        val thirdMove = grid.firstVisibleItemIndex
        compose.onNodeWithTag("photos_fast_scroll_handle").performTouchInput { moveBy(Offset(0f, -200f)) }
        compose.runOnIdle { assertTrue("The held drag did not reverse", grid.firstVisibleItemIndex < thirdMove) }
        compose.onNodeWithTag("photos_fast_scroll_handle").performTouchInput { up() }
        val releasedThumb = compose.onNodeWithTag("photos_fast_scroll_thumb").getUnclippedBoundsInRoot()
        assertEquals(12f, (releasedThumb.right - releasedThumb.left).value, .5f)
        assertEquals(44f, (releasedThumb.bottom - releasedThumb.top).value, .5f)
        compose.runOnIdle { active = false }
        compose.onNodeWithTag("photos_fast_scroll_handle").assertDoesNotExist()
    }

    @Test fun twelveColumnsShowNonOverlappingYearMarkersAndOtherDensitiesDoNot() {
        density = GridDensity.COLS_12
        render(scale = 2f)
        reveal()
        val markers = compose.onAllNodes(SemanticsMatcher("year marker") {
            it.config.getOrElse(SemanticsProperties.TestTag) { "" }.startsWith("photos_year_")
        }).fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
        assertTrue(markers.size >= 2)
        assertTrue(markers.zipWithNext().all { (a, b) -> a.boundsInRoot.bottom <= b.boundsInRoot.top })
        compose.onNodeWithTag("photos_year_2026").assertIsDisplayed()
        capture("years-c4-LIGHT.png")
        compose.runOnIdle { theme = ThemeMode.DARK }
        reveal()
        compose.onNodeWithTag("photos_year_2026").assertIsDisplayed()
        capture("years-c4-DARK.png")
        compose.runOnIdle { density = GridDensity.COLS_8 }
        reveal()
        compose.onNodeWithTag("photos_year_2026").assertDoesNotExist()
    }

    @Test fun noHandleForShortEmptyOrInactiveContentAndItHidesAfterIdle() {
        render()
        reveal()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("photos_fast_scroll_handle").fetchSemanticsNodes().isEmpty() }
        compose.runOnIdle { rows = rows.take(1) }
        compose.onNodeWithTag("photos_fast_scroll_handle").assertDoesNotExist()
        compose.runOnIdle { rows = emptyList() }
        compose.onNodeWithTag("photos_fast_scroll_handle").assertDoesNotExist()
    }

    @Test fun doubleTextBubblesStayOnScreenInBothThemesWithSyntheticThumbnails() {
        val source = kotlinx.coroutines.runBlocking { SyntheticMediaSource.create(compose.activity) }
        val loader = ThumbnailLoader(compose.activity)
        render(scale = 2f, load = { request ->
            val index = request.mediaId.removePrefix("demo-").toInt()
            loader.load(request.copy(uri = source.uri(source.items[index]).toString()))
        })
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (level in GridDensity.entries) {
            compose.runOnIdle { theme = mode; density = level }
            reveal()
            seek(.5f)
            compose.waitUntil(10_000) { compose.onAllNodes(tileImage("thumbnail")).fetchSemanticsNodes().isNotEmpty() }
            val bounds = compose.onNodeWithTag("photos_fast_scroll_bubble").getUnclippedBoundsInRoot()
            val screen = compose.onRoot().getUnclippedBoundsInRoot()
            assertTrue(bounds.left >= screen.left && bounds.right <= screen.right && bounds.bottom <= screen.bottom)
            capture("fast-scroll-c4-${mode.name}-${level.columns}.png")
        }
    }
}
