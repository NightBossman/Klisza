package pl.nightbosman.klisza

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.photos.*

class SelectionScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var selected by mutableStateOf(emptySet<String>())
    private var density by mutableStateOf(GridDensity.COLS_4)
    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private val zone = ZoneId.of("Europe/Warsaw")
    private val day = LocalDate.of(2026, 10, 3)
    private var rows by mutableStateOf((0 until 500).map { index ->
        GridMediaItem("demo-$index", "demo", index.toLong(), "demo.png", "demo.png", MediaType.IMAGE,
            100, 1, 1, day.minusDays(if (index < 10) 0 else 1).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
            null, isOnPc = index == 0)
    })
    private val haptics = mutableListOf<HapticFeedbackType>()
    private var peakSelected = 0
    private fun render(headers: Boolean = false, scale: Float = 1f) {
        compose.runOnUiThread { compose.activity.setContent {
            val physical = LocalDensity.current
            val feedback = remember { object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { haptics += hapticFeedbackType }
            } }
            CompositionLocalProvider(LocalDensity provides Density(physical.density, scale),
                LocalHapticFeedback provides feedback) {
                KliszaTheme(theme) { Surface {
                    GalleryShell(GalleryTab.PHOTOS, {}, {}, {}, photos = {
                        MediaGrid(rows, true, { null }, {}, density = density,
                            onDensityChange = { density = it }, dateHeaders = headers, zone = zone,
                            selected = selected, onSelection = { selected = it; peakSelected = maxOf(peakSelected, it.size) })
                    }, albums = {}, selection = SelectionSummary.from(rows, selected).takeIf { it.count > 0 },
                        onClearSelection = { selected = emptySet() })
                } }
            }
        } }
        compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
    }
    private fun point(id: Int): Offset {
        val grid = compose.onNodeWithTag("photos_content").fetchSemanticsNode().boundsInRoot
        return compose.onNodeWithTag("tile_demo-$id").fetchSemanticsNode().boundsInRoot.center - grid.topLeft
    }
    @Test fun longPressAndTapUpdateCounterPcHapticsAndBackOrDoneRestoreTabs() {
        render()
        compose.onNodeWithTag("tile_demo-0").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(setOf("demo-0"), selected); assertTrue(haptics.isNotEmpty()) }
        compose.onNodeWithTag("tile_demo-0").assertIsSelected()
        compose.onNodeWithTag("selection_count").assertTextContains("Zaznaczono 1", substring = true)
        compose.onNodeWithTag("selection_count").assertTextContains("1 na PC", substring = true)
        compose.onNodeWithTag("tab_PHOTOS").assertDoesNotExist()
        compose.onNodeWithTag("tile_demo-1").performClick()
        compose.runOnIdle { assertEquals(2, selected.size) }
        compose.onNodeWithTag("selection_close").performClick()
        compose.onNodeWithTag("tab_PHOTOS").assertIsDisplayed()
        compose.onNodeWithTag("tile_demo-0").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithTag("tile_demo-0").assertIsSelected()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("tab_PHOTOS").assertIsDisplayed()
    }
    @Test fun oneHeldDragSelectsRangeAcrossRowsAndReversesAfterEnrichment() {
        render()
        val start = point(0)
        val end = point(7)
        compose.onNodeWithTag("photos_content").performTouchInput { down(start) }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("photos_content").performTouchInput { moveTo(end, delayMillis = 50) }
        compose.runOnIdle { assertEquals((0..7).map { "demo-$it" }.toSet(), selected) }
        compose.runOnIdle { rows = rows.map { it.copy(generationModified = 2) } }
        val retreat = point(2)
        compose.onNodeWithTag("photos_content").performTouchInput { moveTo(retreat, delayMillis = 50) }
        compose.runOnIdle { assertEquals((0..2).map { "demo-$it" }.toSet(), selected) }
        compose.onNodeWithTag("photos_content").performTouchInput { up() }
        compose.runOnIdle { assertTrue(haptics.size >= 3) }
    }
    @Test fun holdingAtBothEdgesScrollsAndExtendsRangeWithoutFurtherFingerMoves() {
        render()
        val bounds = compose.onNodeWithTag("photos_content").fetchSemanticsNode().boundsInRoot
        val start = compose.onNodeWithTag("tile_demo-0").fetchSemanticsNode().boundsInRoot.center
        val downTime = android.os.SystemClock.uptimeMillis()
        fun event(action: Int, point: Offset) {
            compose.runOnUiThread {
                val event = android.view.MotionEvent.obtain(downTime, android.os.SystemClock.uptimeMillis(), action, point.x, point.y, 0)
                event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                try { compose.activity.window.decorView.dispatchTouchEvent(event) } finally { event.recycle() }
            }
        }
        // Synchronization waits for a stationary UI, while this gesture intentionally keeps it moving.
        compose.mainClock.autoAdvance = false
        try {
            event(android.view.MotionEvent.ACTION_DOWN, start)
            compose.mainClock.advanceTimeBy(700)
            event(android.view.MotionEvent.ACTION_MOVE, Offset(bounds.center.x, bounds.bottom - 2))
            compose.mainClock.advanceTimeBy(1600)
            event(android.view.MotionEvent.ACTION_MOVE, Offset(bounds.center.x, bounds.top + 2))
            compose.mainClock.advanceTimeBy(2400)
        } finally {
            event(android.view.MotionEvent.ACTION_UP, start)
            compose.mainClock.advanceTimeBy(1000)
            compose.mainClock.autoAdvance = true
        }
        compose.runOnIdle { assertTrue("Range did not grow at the lower edge: $peakSelected", peakSelected > 32) }
        compose.onNodeWithTag("tile_demo-0").assertIsDisplayed()
    }
    @Test fun headersToggleDaysMonthsAndUndatedWithoutIncludingOtherGroups() {
        render(headers = true)
        compose.onNodeWithTag("date_header_${day.toEpochDay()}").performClick()
        compose.runOnIdle { assertEquals(10, selected.size) }
        compose.onNodeWithTag("date_header_${day.toEpochDay()}").performClick()
        compose.runOnIdle { assertTrue(selected.isEmpty()); density = GridDensity.COLS_8 }
        compose.onNodeWithTag("date_header_${day.withDayOfMonth(1).toEpochDay()}").performClick()
        compose.runOnIdle { assertEquals(500, selected.size); rows = rows.take(2).map { it.copy(takenAt = null) } }
        compose.onNodeWithTag("date_header_${Long.MIN_VALUE}").performClick()
        compose.runOnIdle { assertTrue(selected.isEmpty()) }
    }
    @Test fun selectionSurvivesDensityChangesAndRemovesItemsThatLeaveTheGrid() {
        render()
        compose.onNodeWithTag("tile_demo-0").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.runOnIdle { density = GridDensity.COLS_12 }
        compose.onNodeWithTag("tile_demo-0").assertIsSelected()
        compose.runOnIdle { rows = rows.drop(1) }
        compose.runOnIdle { assertTrue(selected.isEmpty()) }
        compose.onNodeWithTag("tab_PHOTOS").assertIsDisplayed()
    }
    @Test fun doubleTextCounterAndSelectedTilesFitBothThemesAndEveryDensity() {
        render(scale = 2f)
        compose.runOnIdle { selected = rows.take(10).mapTo(HashSet()) { it.mediaId } }
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (level in GridDensity.entries) {
            compose.runOnIdle { theme = mode; density = level }
            compose.onNodeWithTag("selection_count").assertIsDisplayed()
            compose.onNodeWithTag("selection_close").assertIsDisplayed()
            compose.onNodeWithTag("tile_demo-0").assertIsSelected()
            File(compose.activity.cacheDir, "c5-selection-${mode.name}-${level.columns}.png").outputStream().use {
                compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
