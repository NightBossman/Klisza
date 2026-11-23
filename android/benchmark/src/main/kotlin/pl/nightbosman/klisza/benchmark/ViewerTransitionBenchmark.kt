package pl.nightbosman.klisza.benchmark

import android.graphics.Rect
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.traceprocessor.TraceProcessor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ViewerTransitionBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun openViewer() = measure(closing = false)
    @Test fun closeViewer() = measure(closing = true)

    @OptIn(ExperimentalMetricApi::class)
    private fun measure(closing: Boolean) {
        val photo = By.res(Pattern.compile("tile_.+")).descContains("demo-00000.png")
        lateinit var tileBounds: Rect
        lateinit var pageId: String
        rule.measureRepeated(
            packageName = targetAppId(),
            metrics = listOf(FrameTimingMetric(), ViewerTransitionMetric(if (closing) "ViewerClose" else "ViewerOpen")),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            iterations = 3,
            setupBlock = {
                prepareGrid()
                val tile = requireNotNull(device.findObject(photo)) { "The reference photo must be visible" }
                tileBounds = tile.visibleBounds
                pageId = "viewer_page_" + tile.resourceName.substringAfterLast('/').removePrefix("tile_")
                if (closing) {
                    tile.click()
                    assertTrue("The reference photo must finish opening before timing",
                        device.wait(Until.hasObject(By.res(pageId).clickable(true)), 5_000))
                }
            },
        ) {
            if (closing) {
                device.pressBack()
                assertTrue("The Viewer must close", device.wait(Until.gone(By.res("viewer")), 5_000))
                val tile = requireNotNull(device.wait(Until.findObject(photo), 5_000))
                assertEquals("Closing must return to the same tile position", tileBounds, tile.visibleBounds)
            } else {
                assertTrue("The reference tile must receive a real tap",
                    device.click(tileBounds.centerX(), tileBounds.centerY()))
                assertTrue("The reference photo must finish opening",
                    device.wait(Until.hasObject(By.res(pageId).clickable(true)), 5_000))
            }
        }
    }
}

@OptIn(ExperimentalMetricApi::class)
private class ViewerTransitionMetric(private val section: String) : TraceMetric() {
    override fun getMeasurements(
        captureInfo: CaptureInfo,
        traceSession: TraceProcessor.Session,
    ): List<Measurement> {
        val transition = traceSession.query(
            """
            INCLUDE PERFETTO MODULE slices.with_context;
            WITH markers AS (
                SELECT
                    track_id,
                    MIN(CASE WHEN name = '${section}Input' THEN ts END) AS input,
                    MIN(CASE WHEN name = '${section}Draw' THEN ts END) AS first_draw,
                    MIN(CASE WHEN name = '${section}Motion' THEN ts END) AS motion,
                    MIN(CASE WHEN name = '${section}Settled' THEN ts END) AS settled
                FROM thread_slice
                WHERE process_name = '${captureInfo.targetPackageName}' AND name GLOB '$section*'
                GROUP BY track_id
            )
            SELECT
                (first_draw - input) / 1e6 AS draw_ms,
                (motion - input) / 1e6 AS motion_ms,
                (settled - input) / 1e6 AS settled_ms,
                COUNT(*) AS motion_frame
            FROM markers AS m JOIN slice AS frame USING (track_id)
            WHERE input <= first_draw AND first_draw <= motion AND motion <= settled
                AND (frame.name = 'Choreographer#doFrame' OR frame.name GLOB 'Choreographer#doFrame [0-9]*')
                AND frame.ts + frame.dur > input AND frame.ts <= motion
            GROUP BY m.track_id
            HAVING MAX(frame.ts + frame.dur) > motion
            """.trimIndent(),
        ).singleOrNull()
        checkNotNull(transition) { "The trace must contain one complete animated transition for $section" }
        return listOf(
            Measurement("actionToFirstDrawMs", transition.double("draw_ms")),
            Measurement("actionToMotionMs", transition.double("motion_ms")),
            Measurement("actionToSettledMs", transition.double("settled_ms")),
            Measurement("motionFrame", transition.long("motion_frame").toDouble()),
        )
    }
}
