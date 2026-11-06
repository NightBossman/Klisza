package pl.nightbosman.klisza

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.photos.*

class SortingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var sort by mutableStateOf(MediaSort())
    private var density by mutableStateOf(GridDensity.COLS_4)
    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private var selected by mutableStateOf(emptySet<String>())
    private var tab by mutableStateOf(GalleryTab.PHOTOS)
    private lateinit var grid: LazyGridState
    private var rows by mutableStateOf((0 until 1200).map { index ->
        val name = when (index) { 0 -> "IMG_10.png"; 1 -> "IMG_2.png"; 2 -> "Ł_1.png"; 3 -> "L_1.png"; else -> "Z_$index.png" }
        GridMediaItem("demo-$index", "demo", index.toLong(), "demo.png", name,
            if (index == 0) MediaType.VIDEO else MediaType.IMAGE,
            (index + 1) * 1000L, 1, 1, 1_790_000_000_000L - index * 86_400_000L,
            if (index == 0) 1000 else null, width = 30, height = 40)
    })
    private fun render(shell: Boolean = false, scale: Float = 1f, load: suspend (ThumbnailRequest) -> Bitmap? = { null }) {
        compose.runOnUiThread { compose.activity.setContent {
            val units = LocalDensity.current
            val sorted = remember(sort, rows) { sort.sorted(rows) }
            CompositionLocalProvider(LocalDensity provides Density(units.density, scale), LocalKliszaAnimationsEnabled provides false) {
                KliszaTheme(theme) { Surface(Modifier.systemBarsPadding()) {
                    val content: @Composable () -> Unit = {
                        val state = rememberLazyGridState()
                        SideEffect { grid = state }
                        MediaGrid(sorted, true, load, {}, grid = state, density = density,
                            onDensityChange = { density = it }, dateHeaders = sort.field == SortField.DATE,
                            sort = sort, selected = selected, onSelection = { selected = it })
                    }
                    if (shell) GalleryShell(tab, { tab = it }, {}, {}, content, {}, sort = sort, onSort = { sort = it })
                    else content()
                } }
            }
        } }
        compose.waitForIdle()
    }
    private fun openSort() {
        compose.onNodeWithContentDescription(PolishFormats.text(compose.activity.getString(R.string.gallery_menu))).performClick()
        compose.onNodeWithText("Sortuj").performClick()
    }
    private fun reveal() {
        compose.onNodeWithTag("photos_content").performScrollToIndex(80)
        compose.waitUntil(5000) { compose.onAllNodesWithTag("photos_fast_scroll_handle").fetchSemanticsNodes().isNotEmpty() }
    }
    private fun seek(value: Float) {
        compose.onNodeWithTag("photos_fast_scroll_handle").performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(value)) }
        compose.waitForIdle()
    }
    private fun capture(name: String) {
        if (name.contains("picker")) compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        File(compose.activity.cacheDir, name).outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    @Test fun menuAppliesOrCancelsAndNaturalOrderHasNoDateHeaders() {
        render(shell = true)
        openSort()
        compose.onNodeWithTag("sort_NAME").performScrollTo().performClick()
        compose.onNodeWithText("Anuluj").performClick()
        assertEquals(MediaSort(), sort)
        openSort()
        compose.onNodeWithTag("sort_NAME").performScrollTo().performClick()
        compose.onNodeWithTag("sort_ASCENDING").performScrollTo().performClick()
        compose.onNodeWithTag("sort_apply").performClick()
        compose.onNode(isHeading()).assertDoesNotExist()
        val two = compose.onNodeWithTag("tile_demo-1").getUnclippedBoundsInRoot()
        val ten = compose.onNodeWithTag("tile_demo-0").getUnclippedBoundsInRoot()
        assertEquals(two.top.value, ten.top.value, .5f)
        assertTrue(two.left < ten.left)
        openSort()
        compose.onNodeWithTag("sort_NAME").assertIsSelected()
        compose.onNodeWithTag("sort_ASCENDING").performScrollTo().assertIsSelected()
    }

    @Test fun flatHandleUsesEverySortValueAndSeeksBothEndsAtAllDensities() {
        render(scale = 2f)
        for (level in GridDensity.entries) for (field in SortField.entries.filter { it != SortField.DATE }) {
            compose.runOnIdle { density = level; sort = MediaSort(field, SortDirection.ASCENDING) }
            compose.waitUntil(5000) { grid.layoutInfo.maxSpan == level.columns }
            reveal(); seek(0f)
            val label = compose.onNodeWithTag("photos_fast_scroll_bubble").onChild()
            label.assertTextEquals(when (field) {
                SortField.NAME -> "IMG_2.png"
                SortField.SIZE -> "1\u00a0KB"
                SortField.PIXEL_AREA -> "1\u00a0200\u00a0px"
                else -> "0:01"
            })
            compose.onNode(isHeading()).assertDoesNotExist()
            compose.onAllNodes(SemanticsMatcher("year") {
                it.config.getOrElse(SemanticsProperties.TestTag) { "" }.startsWith("photos_year_")
            }).assertCountEquals(0)
            seek(1f)
            assertFalse(grid.canScrollForward)
            if (field == SortField.DURATION) label.assertTextEquals("Brak długości")
            seek(0f)
            assertFalse(grid.canScrollBackward)
        }
    }

    @Test fun changingSortRestartsAtTheBeginningKeepsSelectedIdsAndDateHeadersReturn() {
        render()
        compose.onNodeWithTag("tile_demo-0").performSemanticsAction(SemanticsActions.OnLongClick)
        assertEquals(setOf("demo-0"), selected)
        compose.onNodeWithTag("photos_content").performScrollToIndex(300)
        compose.runOnIdle { sort = MediaSort(SortField.NAME, SortDirection.ASCENDING) }
        compose.waitUntil(5000) { grid.firstVisibleItemIndex == 0 }
        compose.onNodeWithTag("tile_demo-0").assertIsSelected()
        assertEquals(setOf("demo-0"), selected)
        compose.runOnIdle { sort = MediaSort(SortField.DATE, SortDirection.ASCENDING) }
        compose.onAllNodes(isHeading()).onFirst().assertIsDisplayed()
        assertEquals(setOf("demo-0"), selected)
    }

    @Test fun pickerAndFlatBubblesFitBothThemesWithDoubleTextAndLiteralFileNames() {
        val literal = "A i \"123 456\" ... " + "Długa nazwa demonstracyjna ".repeat(3) + ".png"
        rows = rows.map { if (it.mediaId == "demo-1") it.copy(displayName = literal) else it }
        val source = runBlocking { SyntheticMediaSource.create(compose.activity) }
        val loader = ThumbnailLoader(compose.activity)
        render(scale = 2f, load = { request ->
            val index = request.mediaId.removePrefix("demo-").toInt()
            loader.load(request.copy(uri = source.uri(source.items[index]).toString()))
        })
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (level in GridDensity.entries) {
            compose.runOnIdle { theme = mode; density = level; sort = MediaSort(SortField.NAME, SortDirection.ASCENDING) }
            compose.waitUntil(5000) { grid.layoutInfo.maxSpan == level.columns }
            reveal(); seek(0f)
            compose.onNodeWithTag("photos_fast_scroll_bubble").onChild().assertTextEquals(literal)
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithTag("photos_fast_scroll_bubble").onChild()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            assertTrue(layouts.single().lineCount <= 3)
            val bubble = compose.onNodeWithTag("photos_fast_scroll_bubble").getUnclippedBoundsInRoot()
            val root = compose.onRoot().getUnclippedBoundsInRoot()
            assertTrue(bubble.left >= root.left && bubble.right <= root.right && bubble.bottom <= root.bottom)
            compose.waitUntil(10_000) { compose.onAllNodes(tileImage("thumbnail")).fetchSemanticsNodes().isNotEmpty() }
            capture("c6-flat-${mode.name}-${level.columns}.png")
        }
        compose.runOnUiThread { compose.activity.setContent {
            val units = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(units.density, 2f), LocalKliszaAnimationsEnabled provides false) {
                KliszaTheme(theme) { MediaSortDialog(sort, {}, { sort = it }) }
            }
        } }
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            compose.runOnIdle { theme = mode }
            for (field in SortField.entries) {
                compose.onNodeWithTag("sort_${field.name}").performScrollTo().performClick().assertIsSelected()
                val size = compose.onNodeWithTag("sort_${field.name}").getUnclippedBoundsInRoot()
                assertTrue((size.bottom - size.top).value >= 48f)
            }
            compose.onNodeWithTag("sort_ASCENDING").performScrollTo().performClick().assertIsSelected()
            compose.onNodeWithTag("sort_apply").assertIsDisplayed()
            capture("c6-picker-${mode.name}.png")
            compose.onNodeWithTag("sort_DATE").performScrollTo().assertIsDisplayed()
            capture("c6-picker-${mode.name}-top.png")
        }
    }
}
