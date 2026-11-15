package pl.nightbosman.klisza.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.FixMethodOrder
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() = rule.collect(
        packageName = targetAppId(),
        includeInStartupProfile = true,
        filterPredicate = ::productionRule,
    ) {
        pressHome()
        prepareGrid()
    }

    @Test
    fun grid() = rule.collect(packageName = targetAppId(), filterPredicate = ::productionRule) {
        prepareGrid(4)
        swipeGrid()
        dragFastScroll()
        pinchGrid()
        prepareGrid(12)
        swipeGrid()
        dragFastScroll()
    }
}

private fun productionRule(rule: String): Boolean = listOf("Synthetic", "BenchmarkMediaSetup",
    "ThumbnailCalibration", "FrameDiagnostics", "FrameWarnings", "FrameWarning;", "androidx/metrics/")
    .none(rule::contains)
