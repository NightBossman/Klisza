package pl.nightbosman.klisza.stats

import pl.nightbosman.klisza.TrashRetention
import pl.nightbosman.klisza.core.data.StatsMedia
import pl.nightbosman.klisza.core.data.StatsTrashEntry
import pl.nightbosman.klisza.core.model.MediaType

internal enum class StatsRecordKind {
    OLDEST, NEWEST, LARGEST, SMALLEST, HIGHEST_RESOLUTION, LOWEST_RESOLUTION, LONGEST, SHORTEST,
}

internal data class StatsRecord(val kind: StatsRecordKind, val media: StatsMedia)

internal data class Stats(
    val photos: Int,
    val videos: Int,
    val sizeBytes: Long,
    val averageBytes: Long,
    val photoRecords: List<StatsRecord>,
    val videoRecords: List<StatsRecord>,
    val videoDurationMs: Long,
    val suspiciousDates: Int,
)

internal data class StatsTrash(val count: Int, val sizeBytes: Long, val nextDeletionMs: Long?)

internal fun stats(media: List<StatsMedia>): Stats {
    val (images, videos) = media.partition { it.item.mediaType == MediaType.IMAGE }
    val size = media.sumNonNegative { it.item.sizeBytes }
    return Stats(images.size, videos.size, size,
        if (media.isEmpty()) 0 else size / media.size,
        records(images), records(videos, includeDuration = true), videos.sumNonNegative { it.item.durationMs ?: 0 },
        media.count { it.isSuspiciousDate })
}

internal fun statsTrash(entries: List<StatsTrashEntry>, days: Int?, retention: TrashRetention = TrashRetention()) =
    StatsTrash(entries.size, entries.sumNonNegative { it.sizeBytes }, entries.asSequence()
        .filterNot { it.isExpiryHeld }
        .mapNotNull { retention.deadline(it.trashedPath, it.retentionStartedAtMs ?: it.trashedAtMs, days) }.minOrNull())

private fun records(media: List<StatsMedia>, includeDuration: Boolean = false): List<StatsRecord> = buildList {
    fun addRecord(kind: StatsRecordKind, order: Comparator<StatsMedia>, accept: (StatsMedia) -> Boolean) {
        val winner = media.asSequence().filter(accept).minWithOrNull(order
            .thenByDescending { validDate(it) }.thenBy { it.item.mediaId })
        if (winner != null) add(StatsRecord(kind, winner))
    }

    val date = compareBy<StatsMedia> { validDate(it) }
    val size = compareBy<StatsMedia> { it.item.sizeBytes }
    val pixels = compareBy<StatsMedia> { it.item.pixelArea }.thenBy { it.item.width }
    val duration = compareBy<StatsMedia> { it.item.durationMs }
    val hasDate: (StatsMedia) -> Boolean = { validDate(it) != null }
    val hasSize: (StatsMedia) -> Boolean = { it.item.sizeBytes > 0 }
    val hasDimensions: (StatsMedia) -> Boolean = { it.item.width > 0 && it.item.height > 0 }
    addRecord(StatsRecordKind.OLDEST, date, hasDate)
    addRecord(StatsRecordKind.NEWEST, date.reversed(), hasDate)
    addRecord(StatsRecordKind.LARGEST, size.reversed(), hasSize)
    addRecord(StatsRecordKind.SMALLEST, size, hasSize)
    addRecord(StatsRecordKind.HIGHEST_RESOLUTION, pixels.reversed(), hasDimensions)
    addRecord(StatsRecordKind.LOWEST_RESOLUTION, pixels, hasDimensions)
    if (includeDuration) {
        val hasDuration: (StatsMedia) -> Boolean = { (it.item.durationMs ?: 0) > 0 }
        addRecord(StatsRecordKind.LONGEST, duration.reversed(), hasDuration)
        addRecord(StatsRecordKind.SHORTEST, duration, hasDuration)
    }
}

private fun validDate(media: StatsMedia) = media.item.takenAt.takeUnless { media.isSuspiciousDate }

internal inline fun <T> List<T>.sumNonNegative(value: (T) -> Long): Long =
    fold(0L) { total, item -> total + value(item).coerceIn(0L, Long.MAX_VALUE - total) }
