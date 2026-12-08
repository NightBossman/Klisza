package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.albums.AlbumsTab
import pl.nightbosman.klisza.photos.*

class MediaGridTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val rows = SyntheticMediaCatalog(300).map { item ->
        GridMediaItem("demo-${item.id}", "external_primary", item.id, item.relativePath,
            item.relativePath.substringAfterLast('/'), if (item.durationMs == null) MediaType.IMAGE else MediaType.VIDEO,
            100, 1, item.takenAt, item.takenAt, item.durationMs)
    }
    private val visible = mutableStateOf<List<String>>(emptyList())
    private val tab = mutableStateOf(GalleryTab.PHOTOS)
    private val gridDensity = mutableStateOf(GridDensity.COLS_4)

    private fun render(load: suspend (ThumbnailRequest) -> android.graphics.Bitmap? = { null }, scale: Float = 1f,
        theme: ThemeMode = ThemeMode.LIGHT) {
        compose.runOnUiThread {
            compose.activity.setContent {
                var settings by remember { mutableStateOf(false) }
                val screens = rememberSaveableStateHolder()
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    KliszaTheme(theme) { Surface {
                        if (settings) SettingsScreen(AppSettings(), false, false, { settings = false }, {}, {}, {}, {})
                        else screens.SaveableStateProvider("gallery") {
                            GalleryShell(tab.value, { tab.value = it }, { settings = true }, {}, photos = {
                                PhotosTab(PhotosState(rows, loading = false), tab.value == GalleryTab.PHOTOS,
                                    load, { visible.value = it }, density = gridDensity.value,
                                    onDensityChange = { gridDensity.value = it }, dateHeaders = false)
                            }, albums = { AlbumsTab() })
                        }
                    } }
                }
            }
        }
        compose.waitUntil(5000) { visible.value.size >= 4 }
    }

    @Test fun fourColumnsHaveSquareTilesTwoDpGapsAndAccessibleDescriptions() {
        render()
        val bounds = (1..5).map { compose.onNodeWithTag("tile_demo-$it").getUnclippedBoundsInRoot() }
        bounds.take(4).forEach { assertEquals((it.right - it.left).value, (it.bottom - it.top).value, 0.1f); assertEquals(bounds[0].top, it.top) }
        assertEquals(2f, (bounds[1].left - bounds[0].right).value, 0.5f)
        assertEquals(2f, (bounds[4].top - bounds[0].bottom).value, 0.5f)
        compose.onNodeWithTag("tile_demo-1").assertContentDescriptionEquals("Zdjęcie, demo-00000.png, 3 października 2026")
        compose.onNodeWithTag("tile_demo-10").assertContentDescriptionEquals("Film, demo-00009.mp4, 0:02, 3 października 2026")
    }

    @Test fun accessibleFileNamesKeepTheirLiteralPunctuationAndSpaces() {
        val name = "w albumie \"demo\" 1 000...png"
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            MediaGrid(listOf(rows[0].copy(displayName = name)), true, { null }, {})
        } } } }
        compose.onNodeWithTag("tile_demo-1").assertContentDescriptionEquals("Zdjęcie, $name, 3 października 2026")
    }

    @Test fun densityChangesLayoutAndThumbnailRequestsTogether() {
        val density = mutableStateOf(GridDensity.COLS_4)
        val requests = ConcurrentHashMap.newKeySet<ThumbnailRequest>()
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            MediaGrid(rows, true, { request -> requests += request; null }, {}, density = density.value)
        } } } }
        for (level in GridDensity.entries) {
            compose.runOnIdle { density.value = level }
            compose.waitUntil(5000) { requests.any { it.density == level } }
            val bounds = (1..level.columns + 1).map { compose.onNodeWithTag("tile_demo-$it").getUnclippedBoundsInRoot() }
            bounds.take(level.columns).forEach { assertEquals(bounds[0].top, it.top) }
            assertEquals(2f, (bounds[1].left - bounds[0].right).value, .5f)
            assertEquals(2f, (bounds.last().top - bounds[0].bottom).value, .5f)
            assertEquals(1080 / level.columns, requests.first { it.density == level }.edgePx)
        }
    }

    @Test fun scrollingCancelsRequestsOutsideViewportAndDoesNotFetchComposedPrefetchTiles() {
        val started = ConcurrentHashMap.newKeySet<String>()
        val cancelled = ConcurrentHashMap.newKeySet<String>()
        render(load = { request ->
            started += request.mediaId
            try { awaitCancellation() } finally { cancelled += request.mediaId }
        })
        compose.waitUntil(5000) { started.containsAll(visible.value) }
        compose.runOnIdle { assertEquals(visible.value.toSet(), started.toSet()) }
        val before = visible.value.toSet()
        compose.onNodeWithTag("photos_content").performScrollToIndex(160)
        compose.waitUntil(5000) { visible.value.firstOrNull() == "demo-161" && cancelled.containsAll(before) }
        compose.onNodeWithTag("tile_demo-161").assertIsDisplayed()
        compose.runOnIdle { tab.value = GalleryTab.ALBUMS }
        compose.waitUntil(5000) { visible.value.isEmpty() && cancelled.containsAll(started) }
    }

    @Test fun settingsAndTabRoundTripsRestoreGridPosition() {
        render()
        compose.onNodeWithTag("photos_content").performScrollToIndex(200)
        compose.waitUntil(5000) { visible.value.firstOrNull() == "demo-201" }
        compose.runOnIdle { tab.value = GalleryTab.ALBUMS }
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
        compose.runOnIdle { tab.value = GalleryTab.PHOTOS }
        compose.waitUntil(5000) { visible.value.firstOrNull() == "demo-201" }
        compose.onNodeWithContentDescription(PolishFormats.text(compose.activity.getString(R.string.gallery_menu))).performClick()
        compose.onAllNodesWithText(compose.activity.getString(R.string.settings_title)).onLast().performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.settings_appearance)).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.navigation_back)).performClick()
        compose.waitUntil(5000) { visible.value.firstOrNull() == "demo-201" }
        compose.onNodeWithTag("tile_demo-201").assertIsDisplayed()
    }

    @Test fun removingAnItemDoesNotReuseItsOldImageForTheNextStableKey() {
        val items = mutableStateOf(rows.take(8))
        val calls = ConcurrentHashMap.newKeySet<String>()
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            MediaGrid(items.value, true, { request -> calls += request.mediaId; null }, {})
        } } } }
        compose.waitUntil(5000) { calls.size == 8 }
        compose.runOnIdle { items.value = rows.drop(1).take(8) }
        compose.waitUntil(5000) { "demo-9" in calls }
        compose.onNodeWithTag("tile_demo-1").assertDoesNotExist()
        compose.onNodeWithTag("tile_demo-2").assertIsDisplayed()
    }

    @Test fun thumbHashAppearsBeforeThumbnailAndMalformedHashKeepsNeutralSurface() {
        val hash = ThumbHashCodec.encode(1, 1, byteArrayOf(30, 60, 90, -1))
        val ready = kotlinx.coroutines.CompletableDeferred<android.graphics.Bitmap?>()
        val items = mutableStateOf(listOf(rows[0].copy(thumbHash = hash), rows[1].copy(thumbHash = byteArrayOf(1))))
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            MediaGrid(items.value, true, { ready.await() }, {})
        } } } }
        compose.waitUntil(5000) { compose.onAllNodes(tileImage("thumbhash", "demo-1")).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(tileImage("thumbhash", "demo-2")).assertCountEquals(0)
        compose.runOnIdle { items.value = listOf(rows[0], items.value[1]) }
        compose.onAllNodes(tileImage("thumbhash", "demo-1")).assertCountEquals(0)
        compose.runOnIdle { items.value = listOf(rows[0].copy(thumbHash = hash), items.value[1]) }
        compose.waitUntil(5000) { compose.onAllNodes(tileImage("thumbhash", "demo-1")).fetchSemanticsNodes().isNotEmpty() }
        ready.complete(android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888))
        compose.waitUntil(5000) { compose.onAllNodes(tileImage("thumbnail", "demo-1")).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(tileImage("thumbhash", "demo-1")).assertCountEquals(0)
    }

    @Test fun realGridMotionPausesDuringFastScrollAndResumesAfterStopping() {
        val observed = java.util.concurrent.CopyOnWriteArrayList<GridMotion>()
        var scroll: (() -> Unit)? = null
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            val grid = rememberLazyGridState()
            val scope = rememberCoroutineScope()
            val motion = rememberGridMotion(grid, GridDensity.COLS_4, true)
            SideEffect { observed += motion; scroll = { scope.launch { grid.animateScrollBy(4000f, tween(800)) }; Unit } }
            MediaGrid(rows, true, { null }, {}, grid = grid)
        } } } }
        compose.waitForIdle()
        compose.runOnIdle { requireNotNull(scroll).invoke() }
        compose.waitUntil(5000) { observed.any { it.paused && it.direction == 1 } }
        compose.waitForIdle()
        assertFalse(observed.last().paused)
        assertEquals(1, observed.last().direction)
    }

    @Test fun loadedThumbnailsStaySharpDuringFastScrollUpAndDown() {
        val hash = ThumbHashCodec.encode(1, 1, byteArrayOf(30, 60, 90, -1))
        val hashed = rows.map { it.copy(thumbHash = hash) }
        val cache = ConcurrentHashMap<String, android.graphics.Bitmap>()
        val bitmap = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        var scroll: ((Float, Int) -> Unit)? = null
        val observed = java.util.concurrent.CopyOnWriteArrayList<GridMotion>()
        var sawBlurWhilePaused = false
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            val grid = rememberLazyGridState()
            val scope = rememberCoroutineScope()
            val motion = rememberGridMotion(grid, GridDensity.COLS_4, true)
            SideEffect {
                observed += motion
                scroll = { px, ms -> scope.launch { grid.animateScrollBy(px, tween(ms)) }; Unit }
            }
            MediaGrid(hashed, true, { req -> cache.computeIfAbsent(req.mediaId) { bitmap } }, {},
                grid = grid, peekThumbnail = { req -> cache[req.mediaId] })
        } } } }
        compose.waitUntil(5000) { compose.onAllNodes(tileImage("thumbnail", "demo-1")).fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle { requireNotNull(scroll).invoke(3500f, 350) }
        compose.waitUntil(5000) {
            if (observed.any { it.paused } && compose.onAllNodes(tileImage("thumbhash", "demo-1")).fetchSemanticsNodes().isNotEmpty()) {
                sawBlurWhilePaused = true
            }
            observed.any { it.paused }
        }
        compose.waitForIdle()
        compose.runOnIdle { requireNotNull(scroll).invoke(-3500f, 350) }
        compose.waitForIdle()
        assertFalse("Already loaded tile must never revert to ThumbHash on scroll", sawBlurWhilePaused)
        compose.onAllNodes(tileImage("thumbnail", "demo-1")).assertCountEquals(1)
        compose.onAllNodes(tileImage("thumbhash", "demo-1")).assertCountEquals(0)
    }

    @Test fun bothThemesAndDoubleTextRenderRealSyntheticThumbnails() {
        val source = kotlinx.coroutines.runBlocking { SyntheticMediaSource.create(compose.activity) }
        val loader = ThumbnailLoader(compose.activity)
        val decoded = ConcurrentHashMap.newKeySet<String>()
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            render(load = { request ->
                val id = request.mediaId.removePrefix("demo-").toInt() - 1
                loader.load(request.copy(uri = source.uri(source.items[id]).toString())).also {
                    if (it != null) decoded += "${request.density}:${request.mediaId}"
                }
            }, scale = 2f, theme = theme)
            for (level in GridDensity.entries) {
            compose.runOnIdle { gridDensity.value = level }
            compose.waitUntil(10_000) { decoded.containsAll(visible.value.map { "$level:$it" }) }
            compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
            compose.onNodeWithText(compose.activity.getString(R.string.albums_title)).assertIsDisplayed()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(compose.activity.getExternalFilesDir(null), "grid-c3-${theme.name}-${level.columns}.png").outputStream().use {
                check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
            }
        }
    }
}

internal fun tileImage(kind: String, id: String? = null) = SemanticsMatcher("tile $id showing $kind") {
    it.config.getOrElseNullable(TileImage) { null } == kind &&
        (id == null || it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { "" } == "tile_$id")
}
