package pl.nightbosman.klisza.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    private fun measure(columns: Int, revealHandle: Boolean = false, journey: MacrobenchmarkScope.() -> Unit) =
        rule.measureRepeated(packageName = targetAppId(), metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require), iterations = 3,
            setupBlock = { prepareGrid(columns); if (revealHandle) swipeGrid(500) }, measureBlock = journey)
}
