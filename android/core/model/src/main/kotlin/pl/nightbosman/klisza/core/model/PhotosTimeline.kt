package pl.nightbosman.klisza.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class DateHeader { DAY, MONTH }

data class PhotosTimelineGroup(val date: LocalDate?, val start: Int, val endExclusive: Int) {
    val key: Long get() = date?.toEpochDay() ?: Long.MIN_VALUE
}

data class PhotosTimelineEntry(val mediaIndex: Int?, val groupIndex: Int, val row: Int)

class PhotosTimeline private constructor(val header: DateHeader, val groups: List<PhotosTimelineGroup>,
    val entries: List<PhotosTimelineEntry>, private val positions: IntArray) {
    fun mediaIndex(gridIndex: Int): Int? = entries.getOrNull(gridIndex)?.mediaIndex
    fun gridIndex(mediaIndex: Int): Int = positions[mediaIndex]
    fun groupStart(mediaIndex: Int): Int = groups[entries[gridIndex(mediaIndex)].groupIndex].start

    fun groupForMonth(month: YearMonth): PhotosTimelineGroup? =
        groups.asSequence().filter { it.date != null }.minByOrNull {
            abs(ChronoUnit.MONTHS.between(month, YearMonth.from(it.date)))
        }

    fun prefetch(visible: List<Int>, direction: Int): List<Int> {
        if (visible.isEmpty() || direction == 0) return emptyList()
        val edge = if (direction > 0) visible.max() else visible.min()
        val row = entries[edge].row
        val result = mutableListOf<Int>()
        var index = edge + direction
        while (index in entries.indices && (entries[index].row - row) * direction <= 3) {
            entries[index].mediaIndex?.let { result += it }
            index += direction
        }
        return result
    }

    companion object {
        fun create(items: List<GridMediaItem>, density: GridDensity, zone: ZoneId): PhotosTimeline {
            val header = if (density == GridDensity.COLS_4) DateHeader.DAY else DateHeader.MONTH
            val groups = ArrayList<PhotosTimelineGroup>()
            var hasGroup = false
            var groupDate: LocalDate? = null
            var groupStart = 0
            var bucketDate: LocalDate? = null
            var bucketStartMs = 0L
            var bucketEndMs = 0L
            for (index in items.indices) {
                val takenAt = items[index].takenAt
                // Chronological rows mostly share a day or month; cached zone bounds avoid per-item Instant conversion.
                val date = if (takenAt == null) null
                else if (bucketDate != null && takenAt >= bucketStartMs && takenAt < bucketEndMs) bucketDate
                else {
                    val local = Instant.ofEpochMilli(takenAt).atZone(zone).toLocalDate()
                    val bucket = if (header == DateHeader.MONTH) local.withDayOfMonth(1) else local
                    bucketStartMs = bucket.atStartOfDay(zone).toInstant().toEpochMilli()
                    bucketEndMs = (if (header == DateHeader.MONTH) bucket.plusMonths(1) else bucket.plusDays(1))
                        .atStartOfDay(zone).toInstant().toEpochMilli()
                    bucketDate = bucket
                    bucket
                }
                if (!hasGroup) {
                    hasGroup = true; groupDate = date; groupStart = index
                } else if (groupDate != date) {
                    groups += PhotosTimelineGroup(groupDate, groupStart, index)
                    groupDate = date; groupStart = index
                }
            }
            if (hasGroup) groups += PhotosTimelineGroup(groupDate, groupStart, items.size)
            val entries = ArrayList<PhotosTimelineEntry>(items.size + groups.size)
            val positions = IntArray(items.size)
            var row = 0
            groups.forEachIndexed { groupIndex, group ->
                entries += PhotosTimelineEntry(null, groupIndex, row++)
                for (index in group.start until group.endExclusive) {
                    positions[index] = entries.size
                    entries += PhotosTimelineEntry(index, groupIndex, row + (index - group.start) / density.columns)
                }
                row += (group.endExclusive - group.start + density.columns - 1) / density.columns
            }
            return PhotosTimeline(header, groups, entries, positions)
        }
    }
}
