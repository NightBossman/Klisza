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
    val byId = HashMap<String, StatsMedia>(media.size * 2)
    val photoTracker = StatsRecordTracker(includeDuration = false)
    val videoTracker = StatsRecordTracker(includeDuration = true)
    var photos = 0
    var videos = 0
    var size = 0L
    var videoDuration = 0L
    var suspicious = 0
    for (entry in media) {
        val item = entry.item
        byId[item.mediaId] = entry
        size = addNonNegative(size, item.sizeBytes)
        if (entry.isSuspiciousDate) suspicious++
        val validDate = validDate(entry)
        if (item.mediaType == MediaType.IMAGE) {
            photos++
            photoTracker.record(item.mediaId, validDate, item.sizeBytes, item.width, item.height, null)
        } else {
            videos++
            videoDuration = addNonNegative(videoDuration, item.durationMs ?: 0L)
            videoTracker.record(item.mediaId, validDate, item.sizeBytes, item.width, item.height, item.durationMs)
        }
    }
    return Stats(photos, videos, size, if (media.isEmpty()) 0 else size / media.size,
        photoTracker.buildRecords(byId::get), videoTracker.buildRecords(byId::get), videoDuration, suspicious)
}

internal fun statsTrash(entries: List<StatsTrashEntry>, days: Int?, retention: TrashRetention = TrashRetention()) =
    StatsTrash(entries.size, entries.sumNonNegative { it.sizeBytes }, entries.asSequence()
        .filterNot { it.isExpiryHeld }
        .mapNotNull { retention.deadline(it.trashedPath, it.retentionStartedAtMs ?: it.trashedAtMs, days) }.minOrNull())

internal class StatsRecordTracker(private val includeDuration: Boolean) {
    private var oldestId: String? = null
    private var oldestDate = 0L
    private var newestId: String? = null
    private var newestDate = 0L
    private var largestId: String? = null
    private var largestSize = 0L
    private var largestDate: Long? = null
    private var smallestId: String? = null
    private var smallestSize = 0L
    private var smallestDate: Long? = null
    private var highResId: String? = null
    private var highResArea = 0L
    private var highResWidth = 0
    private var highResDate: Long? = null
    private var lowResId: String? = null
    private var lowResArea = 0L
    private var lowResWidth = 0
    private var lowResDate: Long? = null
    private var longestId: String? = null
    private var longestDuration = 0L
    private var longestDate: Long? = null
    private var shortestId: String? = null
    private var shortestDuration = 0L
    private var shortestDate: Long? = null

    fun record(id: String, validDate: Long?, sizeBytes: Long, width: Int, height: Int, durationMs: Long?) {
        if (validDate != null) {
            if (oldestId == null || validDate < oldestDate || (validDate == oldestDate && id < oldestId!!)) {
                oldestId = id; oldestDate = validDate
            }
            if (newestId == null || validDate > newestDate || (validDate == newestDate && id < newestId!!)) {
                newestId = id; newestDate = validDate
            }
        }
        if (sizeBytes > 0L) {
            if (largestId == null || sizeBytes > largestSize ||
                (sizeBytes == largestSize && betterTie(validDate, id, largestDate, largestId!!))) {
                largestId = id; largestSize = sizeBytes; largestDate = validDate
            }
            if (smallestId == null || sizeBytes < smallestSize ||
                (sizeBytes == smallestSize && betterTie(validDate, id, smallestDate, smallestId!!))) {
                smallestId = id; smallestSize = sizeBytes; smallestDate = validDate
            }
        }
        if (width > 0 && height > 0) {
            val area = width.toLong() * height
            if (highResId == null || area > highResArea ||
                (area == highResArea && (width > highResWidth ||
                    (width == highResWidth && betterTie(validDate, id, highResDate, highResId!!))))) {
                highResId = id; highResArea = area; highResWidth = width; highResDate = validDate
            }
            if (lowResId == null || area < lowResArea ||
                (area == lowResArea && (width < lowResWidth ||
                    (width == lowResWidth && betterTie(validDate, id, lowResDate, lowResId!!))))) {
                lowResId = id; lowResArea = area; lowResWidth = width; lowResDate = validDate
            }
        }
        if (includeDuration && durationMs != null && durationMs > 0L) {
            if (longestId == null || durationMs > longestDuration ||
                (durationMs == longestDuration && betterTie(validDate, id, longestDate, longestId!!))) {
                longestId = id; longestDuration = durationMs; longestDate = validDate
            }
            if (shortestId == null || durationMs < shortestDuration ||
                (durationMs == shortestDuration && betterTie(validDate, id, shortestDate, shortestId!!))) {
                shortestId = id; shortestDuration = durationMs; shortestDate = validDate
            }
        }
    }

    fun collectWinnerIds(target: MutableSet<String>) {
        oldestId?.let(target::add)
        newestId?.let(target::add)
        largestId?.let(target::add)
        smallestId?.let(target::add)
        highResId?.let(target::add)
        lowResId?.let(target::add)
        if (includeDuration) {
            longestId?.let(target::add)
            shortestId?.let(target::add)
        }
    }

    fun buildRecords(lookup: (String) -> StatsMedia?): List<StatsRecord> = buildList(if (includeDuration) 8 else 6) {
        fun put(kind: StatsRecordKind, id: String?) { id?.let(lookup)?.let { add(StatsRecord(kind, it)) } }
        put(StatsRecordKind.OLDEST, oldestId)
        put(StatsRecordKind.NEWEST, newestId)
        put(StatsRecordKind.LARGEST, largestId)
        put(StatsRecordKind.SMALLEST, smallestId)
        put(StatsRecordKind.HIGHEST_RESOLUTION, highResId)
        put(StatsRecordKind.LOWEST_RESOLUTION, lowResId)
        if (includeDuration) {
            put(StatsRecordKind.LONGEST, longestId)
            put(StatsRecordKind.SHORTEST, shortestId)
        }
    }
}

private fun betterTie(aDate: Long?, aId: String, bDate: Long?, bId: String): Boolean = when {
    aDate == bDate -> aId < bId
    aDate == null -> false
    bDate == null -> true
    else -> aDate > bDate
}

private fun validDate(media: StatsMedia) = media.item.takenAt.takeUnless { media.isSuspiciousDate }

internal fun addNonNegative(total: Long, value: Long): Long = total + value.coerceIn(0L, Long.MAX_VALUE - total)

internal inline fun <T> List<T>.sumNonNegative(value: (T) -> Long): Long =
    fold(0L) { total, item -> addNonNegative(total, value(item)) }
