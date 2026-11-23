package pl.nightbosman.klisza.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotosScrollBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun ordinaryScroll() = measure(4) { repeat(3) { swipeGrid() } }
    @Test fun ordinaryScroll12() = measure(12) { repeat(3) { swipeGrid() } }
    @Test fun heldFastScroll() = measure(4, revealHandle = true) { dragFastScroll() }
    @Test fun heldFastScroll12() = measure(12, revealHandle = true) { dragFastScroll() }
    @Test fun pinchDensity() = measure(4) { pinchGrid() }

    @Test fun albumScroll() = rule.measureRepeated(packageName = targetAppId(), metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require), iterations = 3, setupBlock = {
            prepareGrid()
            requireNotNull(device.findObject(By.res("tab_ALBUMS"))).click()
            val card = By.res(Pattern.compile("album_card_.+"))
            assertTrue("Album cards must be available", device.wait(Until.hasObject(card), 30_000))
            // The pager can report a partly visible card while the tab animation still moves its tap target.
            SystemClock.sleep(750)
            device.waitForIdle()
            val album = requireNotNull(device.findObject(card))
            album.click()
            assertTrue("The benchmark must open a physical album", device.wait(Until.hasObject(By.res("album_detail")), 10_000))
            awaitGrid()
        }, measureBlock = {
            val firstTile = requireNotNull(device.findObject(By.res(Pattern.compile("tile_.+")))).resourceName
            repeat(3) { swipeGrid() }
            assertTrue("The swipes must scroll past the first tile", device.wait(Until.gone(By.res(firstTile)), 5_000))
        })

    private fun measure(columns: Int, revealHandle: Boolean = false, journey: MacrobenchmarkScope.() -> Unit) =
        rule.measureRepeated(packageName = targetAppId(), metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require), iterations = 3,
            setupBlock = { prepareGrid(columns); if (revealHandle) swipeGrid(500) }, measureBlock = journey)
}
