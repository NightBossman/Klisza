package pl.nightbosman.klisza

internal data class FrameWarning(val frames: Int, val overBudget: Int, val missedDeadline: Int,
    val maxCpuNanos: Long, val maxTotalNanos: Long)

internal class FrameWarnings {
    private var start: Long? = null
    private var frames = 0
    private var overBudget = 0
    private var missedDeadline = 0
    private var maxCpu = 0L
    private var maxTotal = 0L

    fun add(time: Long, cpu: Long, total: Long, missed: Boolean): FrameWarning? {
        if (start == null) start = time
        frames++
        if (total > 8_300_000) overBudget++
        if (missed) missedDeadline++
        maxCpu = maxOf(maxCpu, cpu)
        maxTotal = maxOf(maxTotal, total)
        return if (time - requireNotNull(start) >= 1_000_000_000) flush() else null
    }

    fun flush(): FrameWarning? {
        val warning = if (overBudget > 0 || missedDeadline > 0)
            FrameWarning(frames, overBudget, missedDeadline, maxCpu, maxTotal) else null
        start = null
        frames = 0
        overBudget = 0
        missedDeadline = 0
        maxCpu = 0
        maxTotal = 0
        return warning
    }
}
