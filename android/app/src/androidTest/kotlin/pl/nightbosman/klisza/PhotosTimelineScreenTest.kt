package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.*

class PhotosTimelineScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val today = LocalDate.of(2026, 10, 18)
    private val zone = ZoneId.of("Europe/Warsaw")
    private var density by mutableStateOf(GridDensity.COLS_4)
    private var active by mutableStateOf(true)
    private var settings by mutableStateOf(false)
    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private var rows by mutableStateOf(listOf(item(0, today), item(1, today), item(2, today.minusDays(1)),
        item(3, LocalDate.of(2026, 10, 3)), item(4, LocalDate.of(2026, 9, 3)),
        item(5, LocalDate.of(2025, 10, 3)), item(6, null)))
    private val visible = mutableStateOf<List<String>>(emptyList())
    private lateinit var grid: LazyGridState

    private fun item(id: Int, date: LocalDate?) = GridMediaItem("demo-$id", "external_primary", id.toLong(),
        "demo-$id.png", "demo-$id.png", MediaType.IMAGE, 100, 1, 1000,
        date?.atTime(12, 0)?.atZone(zone)?.toInstant()?.toEpochMilli(), null)

    private fun timeline() = PhotosTimeline.create(rows, density, zone)
    private fun render(scale: Float = 1f, load: suspend (ThumbnailRequest) -> android.graphics.Bitmap? = { null }) {
        compose.runOnUiThread { compose.activity.setContent {
            val device = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(device.density, scale), LocalKliszaAnimationsEnabled provides false) {
                KliszaTheme(theme) { Surface {
                    val holder = rememberSaveableStateHolder()
                    if (settings) Text("Demo") else holder.SaveableStateProvider("photos") {
                        val state = rememberLazyGridState()
                        SideEffect { grid = state }
                        MediaGrid(rows, active, load, { visible.value = it }, grid = state, density = density,
                            onDensityChange = { density = it }, dateHeaders = true, today = today, zone = zone)
                    }
                } }
            }
        } }
        compose.waitUntil(5000) { ::grid.isInitialized && visible.value.isNotEmpty() }
    }

    private fun showGroup(mediaIndex: Int) {
        compose.onNodeWithTag("photos_content").performScrollToIndex(timeline().gridIndex(mediaIndex) - 1)
    }

    @Test fun dayHeadersUseRelativeLabelsYearsAndLeavePartialRowsAtTheLeft() {
        render()
        compose.onNodeWithText("Dziś").assertIsDisplayed().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        val first = compose.onNodeWithTag("tile_demo-0").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithTag("tile_demo-1").getUnclippedBoundsInRoot()
        val next = compose.onNodeWithTag("tile_demo-2").getUnclippedBoundsInRoot()
        assertEquals(first.top, second.top)
        assertEquals(first.left, next.left)
        assertTrue(next.top > first.bottom)
        val labels = listOf(2 to "Wczoraj", 3 to "Sobota, 3 października", 4 to "Czwartek, 3 września",
            5 to "Piątek, 3 października 2025", 6 to "Bez daty")
        for ((index, label) in labels) {
            showGroup(index)
            compose.onNodeWithText(label).assertIsDisplayed()
            assertEquals(first.left, compose.onNodeWithTag("tile_demo-$index").getUnclippedBoundsInRoot().left)
        }
        assertEquals(Long.MIN_VALUE, timeline().groups.last().key)
    }

    @Test fun eightAndTwelveColumnsMergeDaysAndKeepMonthHeadersOnTheirOwnRows() {
        render()
        for (level in listOf(GridDensity.COLS_8, GridDensity.COLS_12)) {
            compose.runOnIdle { density = level }
            showGroup(0)
            compose.onNodeWithText("Październik 2026").assertIsDisplayed()
            compose.onNodeWithText("Dziś").assertDoesNotExist()
            val first = compose.onNodeWithTag("tile_demo-0").getUnclippedBoundsInRoot()
            val fourth = compose.onNodeWithTag("tile_demo-3").getUnclippedBoundsInRoot()
            val september = compose.onNodeWithTag("tile_demo-4").getUnclippedBoundsInRoot()
            assertEquals(first.top, fourth.top)
            assertEquals(first.left, september.left)
            assertTrue(september.top > first.bottom)
            showGroup(5)
            compose.onNodeWithText("Październik 2025").assertIsDisplayed()
            showGroup(6)
            compose.onNodeWithText("Bez daty").assertIsDisplayed()
            compose.onNodeWithTag("tile_demo-6").assertIsDisplayed()
        }
    }

    @Test fun headerIndicesNeverLoadThumbnailsOrEnterVisibleEnrichmentIds() {
        rows = (0 until 180).map { item(it, today.minusDays((it / 3).toLong())) }
        val started = ConcurrentHashMap.newKeySet<String>()
        val cancelled = ConcurrentHashMap.newKeySet<String>()
        render(load = { request -> started += request.mediaId
            try { awaitCancellation() } finally { cancelled += request.mediaId }
        })
        compose.waitUntil(5000) { started.containsAll(visible.value) }
        compose.runOnIdle { assertEquals(visible.value.toSet(), started.toSet()) }
        val old = visible.value.toSet()
        showGroup(90)
        compose.waitUntil(5000) { "demo-90" in visible.value && cancelled.containsAll(old) }
        compose.runOnIdle {
            assertTrue(visible.value.all { it in rows.map { row -> row.mediaId } })
            active = false
        }
        compose.waitUntil(5000) { visible.value.isEmpty() && cancelled.containsAll(started) }
    }

    @Test fun variableHeightHeadersDoNotPauseSlowScrollButFastScrollStillPauses() {
        rows = (0 until 180).map { item(it, today.minusDays((it / 3).toLong())) }
        val observed = java.util.concurrent.CopyOnWriteArrayList<GridMotion>()
        var scroll: ((Float, Int) -> Unit)? = null
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            val state = rememberLazyGridState()
            val scope = rememberCoroutineScope()
            val motion = rememberGridMotion(state, GridDensity.COLS_4, true)
            SideEffect { observed += motion; scroll = { pixels, millis -> scope.launch { state.animateScrollBy(pixels, tween(millis)) }; Unit } }
            MediaGrid(rows, true, { null }, {}, grid = state, dateHeaders = true, today = today, zone = zone)
        } } } }
        compose.waitForIdle()
        compose.runOnIdle { requireNotNull(scroll).invoke(300f, 1600) }
        compose.waitForIdle()
        assertTrue(observed.any { it.direction == 1 })
        assertFalse(observed.any { it.paused })
        compose.runOnIdle { observed.clear(); requireNotNull(scroll).invoke(4000f, 800) }
        compose.waitUntil(5000) { observed.any { it.paused && it.direction == 1 } }
        compose.waitForIdle()
        assertFalse(observed.last().paused)
    }

    @Test fun pinchKeepsTheSameVerticalAnchorAcrossAllGroupedDensities() {
        rows = (0 until 2000).map { item(it, today.minusDays((it / 47).toLong())) }
        render()
        compose.onNodeWithTag("photos_content").performScrollToIndex(timeline().gridIndex(800))
        for ((expected, scale) in listOf(GridDensity.COLS_8 to .6f, GridDensity.COLS_12 to .6f,
            GridDensity.COLS_8 to 1.5f, GridDensity.COLS_4 to 1.5f)) {
            lateinit var id: String
            var point = Offset.Zero
            compose.runOnIdle {
                val center = Offset(grid.layoutInfo.viewportSize.width / 2f, grid.layoutInfo.viewportSize.height / 2f)
                val tile = grid.layoutInfo.visibleItemsInfo.filter { it.key is String }.minBy {
                    (Offset(it.offset.x + it.size.width / 2f, it.offset.y + it.size.height / 2f) - center).getDistanceSquared()
                }
                id = tile.key as String
                point = Offset(tile.offset.x + tile.size.width / 2f, tile.offset.y + tile.size.height / 2f)
            }
            compose.onNodeWithTag("photos_content").performTouchInput {
                val radius = 120f
                down(0, point - Offset(radius, 0f)); down(1, point + Offset(radius, 0f))
                for (step in 1..12) {
                    val distance = radius * (1f + (scale - 1f) * step / 12)
                    updatePointerTo(0, point - Offset(distance, 0f)); updatePointerTo(1, point + Offset(distance, 0f)); move(20)
                }
                up(0); up(1)
            }
            compose.runOnIdle {
                assertEquals(expected, density)
                val tile = grid.layoutInfo.visibleItemsInfo.single { it.key == id }
                assertEquals(point.y, tile.offset.y + tile.size.height / 2f, 1.1f)
            }
            compose.onNodeWithTag("tile_$id").assertIsDisplayed()
        }
    }

    @Test fun densityFromSettingsAndLeavingTheScreenPreserveTheVisibleMediaKey() {
        rows = (0 until 2000).map { item(it, today.minusDays((it / 47).toLong())) }
        render()
        compose.onNodeWithTag("photos_content").performScrollToIndex(timeline().gridIndex(800))
        val anchor = grid.layoutInfo.visibleItemsInfo.first { it.key is String }
        compose.runOnIdle { settings = true }
        compose.onNodeWithText("Demo").assertIsDisplayed()
        compose.runOnIdle { density = GridDensity.COLS_12 }
        compose.runOnIdle { settings = false }
        compose.runOnIdle { assertEquals(anchor.offset.y, grid.layoutInfo.visibleItemsInfo.single { it.key == anchor.key }.offset.y) }
        compose.runOnIdle { settings = true }
        compose.runOnIdle { settings = false }
        compose.runOnIdle { assertEquals(anchor.offset.y, grid.layoutInfo.visibleItemsInfo.single { it.key == anchor.key }.offset.y) }
    }

    @Test fun androidResourcesUseAllTwelvePolishMonthForms() {
        val nominatives = listOf("Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec", "Lipiec", "Sierpień",
            "Wrzesień", "Październik", "Listopad", "Grudzień")
        val genitives = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia",
            "września", "października", "listopada", "grudnia")
        for (month in 1..12) {
            val date = LocalDate.of(2026, month, 3)
            assertEquals("${nominatives[month - 1]} 2026",
                PolishFormats.dateTitle(compose.activity.getString(R.string.date_header_month_pattern), date))
            assertTrue(PolishFormats.dateTitle(compose.activity.getString(R.string.date_header_day_pattern), date)
                .endsWith("3 ${genitives[month - 1]}"))
        }
    }

    @Test fun photosTabEnablesHeadersForTheProductionEntryPoint() {
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface {
            PhotosTab(PhotosState(rows, loading = false), density = GridDensity.COLS_8)
        } } } }
        compose.onNodeWithText("Październik 2026").assertIsDisplayed()
        compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
    }

    @Test fun changedDateAndRemovedItemsRegroupWithoutStaleHeadersOrMediaKeys() {
        rows = listOf(item(0, today), item(1, today.minusDays(1)))
        render()
        compose.runOnIdle { rows = listOf(item(1, today.minusMonths(1))) }
        compose.onNodeWithText("Dziś").assertDoesNotExist()
        compose.onNodeWithText("Wczoraj").assertDoesNotExist()
        compose.onNodeWithTag("tile_demo-0").assertDoesNotExist()
        compose.onNodeWithText("Piątek, 18 września").assertIsDisplayed()
        compose.waitUntil(5000) { visible.value == listOf("demo-1") }
    }

    @Test fun bothThemesAndDoubleTextShowUnclippedHeadersWithRealSyntheticThumbnails() {
        val source = kotlinx.coroutines.runBlocking { SyntheticMediaSource.create(compose.activity) }
        val loader = ThumbnailLoader(compose.activity)
        rows = (0 until 12).map { item(it, when (it / 3) {
            0 -> today; 1 -> today.minusDays(1); 2 -> today.minusMonths(1); else -> null
        }).copy(mediaType = if (source.items[it].durationMs == null) MediaType.IMAGE else MediaType.VIDEO) }
        val decoded = ConcurrentHashMap.newKeySet<String>()
        val requested = ConcurrentHashMap.newKeySet<String>()
        val missing = ConcurrentHashMap.newKeySet<String>()
        render(scale = 2f, load = { request ->
            val index = request.mediaId.removePrefix("demo-").toInt()
            requested += "${request.density}:${request.mediaId}"
            loader.load(request.copy(uri = source.uri(source.items[index]).toString())).also {
                if (it != null) decoded += "${request.density}:${request.mediaId}"
                else missing += "${request.density}:${request.mediaId}"
            }
        })
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (level in GridDensity.entries) {
            compose.runOnIdle { theme = mode; density = level }
            showGroup(0)
            try { compose.waitUntil(10_000) { decoded.containsAll(visible.value.map { "$level:$it" }) } }
            catch (error: Throwable) { throw AssertionError("$mode/$level visible=${visible.value}, decoded=$decoded, requested=$requested, missing=$missing", error) }
            val label = if (level == GridDensity.COLS_4) "Dziś" else "Październik 2026"
            compose.onNodeWithText(label).assertIsDisplayed().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(compose.activity.getExternalFilesDir(null), "timeline-c4-${mode.name}-${level.columns}.png").outputStream().use {
                check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
    }
}
