package pl.nightbosman.klisza

import android.util.Log
import android.view.Window
import androidx.metrics.performance.FrameDataApi31
import androidx.metrics.performance.JankStats

internal class FrameDiagnostics(window: Window, private val warn: (FrameWarning) -> Unit = {
    Log.w("KliszaJank", "frames=${it.frames} overBudget=${it.overBudget} missedDeadline=${it.missedDeadline} " +
        "maxCpuNs=${it.maxCpuNanos} maxTotalNs=${it.maxTotalNanos}")
}) {
    private val warnings = FrameWarnings()
    private var tracking = false
    private val stats = JankStats.createAndTrack(window) { frame ->
        val timing = frame as FrameDataApi31
        synchronized(warnings) {
            if (tracking) warnings.add(frame.frameStartNanos, timing.frameDurationCpuNanos,
                timing.frameDurationTotalNanos, timing.frameOverrunNanos > 0)?.let(warn)
        }
    }.apply { isTrackingEnabled = false }

    fun start() {
        synchronized(warnings) { tracking = true }
        stats.isTrackingEnabled = true
    }
    fun stop() {
        stats.isTrackingEnabled = false
        synchronized(warnings) { tracking = false; warnings.flush()?.let(warn) }
    }
}
