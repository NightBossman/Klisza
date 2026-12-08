package pl.nightbosman.klisza.core.model

import kotlin.math.abs
import kotlin.math.sign

data class GridMotion(val direction: Int = 0, val paused: Boolean = false)

class GridScroll(private val pauseRowsPerSecond: Double) {
    companion object {
        // Scale row thresholds with density so shorter 8/12-column rows do not pause normal drags.
        fun pauseRowsPerSecond(density: GridDensity): Double = when (density) {
            GridDensity.COLS_4 -> 10.0
            GridDensity.COLS_8 -> 16.0
            GridDensity.COLS_12 -> 20.0
        }
    }

    private var position = 0.0
    private var timestamp = 0L
    private var slowSince = 0L
    var motion = GridMotion()
        private set

    fun sample(rows: Double, nanos: Long, scrolling: Boolean): GridMotion {
        if (!scrolling || timestamp == 0L || nanos <= timestamp) {
            position = rows; timestamp = nanos; slowSince = 0L
            motion = motion.copy(paused = false)
            return motion
        }
        val elapsed = nanos - timestamp
        val delta = rows - position
        if (elapsed < 32_000_000L && abs(delta) < 3) return motion
        val speed = abs(delta) * 1_000_000_000.0 / elapsed
        val direction = if (abs(delta) > .01) delta.sign.toInt() else motion.direction
        var paused = motion.paused
        if (speed >= pauseRowsPerSecond) { paused = true; slowSince = 0L }
        else if (speed < pauseRowsPerSecond * .65) {
            if (slowSince == 0L) slowSince = nanos
            if (nanos - slowSince >= 120_000_000L) paused = false
        } else slowSince = 0L
        motion = GridMotion(direction, paused)
        position = rows; timestamp = nanos
        return motion
    }
}

fun gridPrefetch(visible: List<Int>, count: Int, columns: Int, direction: Int): List<Int> {
    if (visible.isEmpty() || direction == 0) return emptyList()
    val start = if (direction > 0) visible.max() + 1 else visible.min() - 1
    return (0 until columns * 3).map { start + it * direction }.filter { it in 0 until count }
}
