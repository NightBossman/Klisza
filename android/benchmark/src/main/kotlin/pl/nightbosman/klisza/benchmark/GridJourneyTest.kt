package pl.nightbosman.klisza.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GridJourneyTest {
    @Test fun repeatedGesturesReachBothEndsAtBothDensities() {
        val scope = MacrobenchmarkScope(targetAppId(), launchWithClearTask = true)
        with(scope) {
            repeat(2) {
                prepareGrid(4)
                swipeGrid()
                dragFastScroll()
                pinchGrid()
                prepareGrid(12)
                swipeGrid()
                dragFastScroll()
            }
        }
    }
}
