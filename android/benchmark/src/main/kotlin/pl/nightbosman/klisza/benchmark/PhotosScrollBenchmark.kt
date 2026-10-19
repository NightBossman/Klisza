package pl.nightbosman.klisza.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotosScrollBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun heldFastScroll() = rule.measureRepeated(
        packageName = targetAppId(), metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Full(), iterations = 3,
        setupBlock = { prepareGrid(); swipeGrid(500) },
    ) {
        val handle = requireNotNull(device.findObject(By.desc("Szybkie przewijanie"))).visibleBounds
        device.executeShellCommand("input swipe ${handle.centerX()} ${handle.centerY()} ${handle.centerX()} ${device.displayHeight - 180} 3500")
        val bottom = requireNotNull(device.findObject(By.desc("Szybkie przewijanie"))).visibleBounds
        assertTrue("The held gesture must reach the lower track", bottom.centerY() > device.displayHeight * .7)
        device.executeShellCommand("input swipe ${bottom.centerX()} ${bottom.centerY()} ${bottom.centerX()} 160 3500")
        val top = requireNotNull(device.findObject(By.desc("Szybkie przewijanie"))).visibleBounds
        assertTrue("The reverse gesture must reach the upper track", top.centerY() < device.displayHeight * .3)
    }

    @Test fun ordinaryScroll() = rule.measureRepeated(
        packageName = targetAppId(), metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Full(), iterations = 3,
        setupBlock = { prepareGrid() },
    ) { repeat(3) { swipeGrid(1600) } }

    private fun MacrobenchmarkScope.prepareGrid() {
        killProcess()
        startActivityAndWait()
        check(device.wait(Until.hasObject(By.descContains("Zdjęcie")), 15_000))
    }

    private fun MacrobenchmarkScope.swipeGrid(duration: Int) {
        device.executeShellCommand("input swipe 133 ${device.displayHeight - 313} 133 493 $duration")
    }
}
