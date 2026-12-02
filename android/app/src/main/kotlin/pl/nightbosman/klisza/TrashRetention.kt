package pl.nightbosman.klisza

import java.util.concurrent.TimeUnit
import pl.nightbosman.klisza.core.data.TrashExpiryItem
import pl.nightbosman.klisza.core.model.trashPathFor

internal val trashDayMs = if (BuildConfig.DEBUG) TimeUnit.MINUTES.toMillis(4) else TimeUnit.DAYS.toMillis(1)
internal val trashRetentionOptions = listOf(1, 3, 7, 14, 30, 60, 90)

internal class TrashRetention(private val directory: String = trashPathFor(BuildConfig.APPLICATION_ID),
    val dayMs: Long = trashDayMs) {
    fun deadline(path: String, trashedAt: Long, days: Int?): Long? =
        days?.takeIf { path.startsWith(directory) }?.let { trashedAt + it * dayMs }

    private fun deadline(entry: TrashExpiryItem, days: Int?) =
        deadline(entry.trashedPath, entry.retentionStartedAtMs ?: entry.trashedAtMs, days)

    fun newlyDue(entries: List<TrashExpiryItem>, current: Int?, proposed: Int?, now: Long): Int = entries.count {
        !it.isExpiryHeld && (deadline(it, current) ?: Long.MAX_VALUE) > now &&
            (deadline(it, proposed) ?: Long.MAX_VALUE) <= now
    }

    fun window(entries: List<TrashExpiryItem>, days: Int?, now: Long): TrashExpiryWindow {
        val lead = if (days == 1) dayMs / 2 else dayMs
        val upcoming = mutableListOf<TrashExpiryItem>()
        var held = 0
        var next: Long? = null
        for (entry in entries) {
            if (entry.isExpiryHeld) {
                held++
                continue
            }
            val expiry = deadline(entry, days)?.takeIf { it > now } ?: continue
            val warning = expiry - lead
            val wakeAt = if (warning > now) warning else expiry.also { upcoming += entry }
            if (next == null || wakeAt < next) next = wakeAt
        }
        return TrashExpiryWindow(upcoming, held, next)
    }
}

internal data class TrashExpiryWindow(val upcoming: List<TrashExpiryItem>, val held: Int, val nextAt: Long?) {
    val sizeBytes get() = upcoming.fold(0L) { sum, item -> sum + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - sum) }
}
