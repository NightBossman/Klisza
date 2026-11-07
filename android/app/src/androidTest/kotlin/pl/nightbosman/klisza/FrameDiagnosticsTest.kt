package pl.nightbosman.klisza

import android.os.SystemClock
import android.view.Choreographer
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class FrameDiagnosticsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun recordsRealSlowFramesAndStopsWithTheWindow() {
        val warnings = CopyOnWriteArrayList<FrameWarning>()
        lateinit var diagnostics: FrameDiagnostics
        compose.runOnUiThread { diagnostics = FrameDiagnostics(compose.activity.window, warnings::add); diagnostics.start() }
        repeat(3) {
            compose.runOnUiThread {
                Choreographer.getInstance().postFrameCallback {
                    compose.activity.window.decorView.invalidate()
                    SystemClock.sleep(70)
                }
            }
            compose.waitForIdle()
        }
        compose.runOnUiThread { diagnostics.stop() }
        compose.waitUntil(3000) { warnings.isNotEmpty() }
        assertTrue(warnings.any { it.overBudget > 0 && it.maxTotalNanos >= 60_000_000 })
        val count = warnings.size
        compose.runOnUiThread { compose.activity.window.decorView.invalidate() }
        compose.waitForIdle()
        compose.runOnUiThread { diagnostics.stop() }
        assertEquals(count, warnings.size)
    }
}
