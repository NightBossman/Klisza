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
import java.util.regex.Pattern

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
        listOf("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO").forEach { permission ->
            device.executeShellCommand("pm grant ${targetAppId()} android.permission.$permission")
        }
        killProcess()
        startActivityAndWait()
        // Resetting compilation on Android 13 also clears this isolated app's onboarding.
        for (attempt in 0 until 40) {
            if (device.wait(Until.hasObject(By.descStartsWith("Zdjęcie")), 500)) return
            val confirmations = device.findObjects(By.descStartsWith("Potwierdź ustawienie"))
            if (confirmations.any { !it.isChecked }) {
                confirmations.filter { !it.isChecked }.forEach { it.click() }
            } else {
                val next = device.findObject(By.text(Pattern.compile("Dalej|Pomiń|Przejdź do Zdjęć")))
                if (next?.isEnabled == true) next.click()
            }
        }
        error("The isolated synthetic grid did not become ready")
    }

    private fun MacrobenchmarkScope.swipeGrid(duration: Int) {
        device.executeShellCommand("input swipe 133 ${device.displayHeight - 313} 133 493 $duration")
    }
}
