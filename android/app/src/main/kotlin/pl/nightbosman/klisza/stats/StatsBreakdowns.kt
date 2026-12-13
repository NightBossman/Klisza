package pl.nightbosman.klisza.stats

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.StatsGalleryMedia
import pl.nightbosman.klisza.core.model.MediaType

internal data class StatsCount<T>(val key: T, val count: Int)
internal data class StatsResolution(val width: Int, val height: Int)
internal data class StatsSource(val packageName: String, val label: String?)
internal data class StatsFolder(val name: String, val path: String, val count: Int, val sizeBytes: Long)
internal data class StatsAnalysis(val completed: Int, val total: Int) {
    val fraction get() = if (total == 0) 1f else completed.toFloat() / total
}

internal data class StatsTime(
    val years: Map<Int, Int>,
    val months: Map<YearMonth, Int>,
    val weekdays: List<StatsCount<DayOfWeek>>,
    val hours: List<StatsCount<Int>>,
    val mostActivePhotoDay: StatsCount<LocalDate>?,
)

internal data class StatsBreakdowns(
    val formats: List<StatsCount<String?>>,
    val videoResolutions: List<StatsCount<StatsResolution?>>,
    val frameRates: List<StatsCount<Int?>>,
    val frameRateAnalysis: StatsAnalysis,
    val cameras: List<StatsCount<String?>>,
    val cameraAnalysis: StatsAnalysis,
    val time: StatsTime,
    val foldersByCount: List<StatsFolder>,
    val foldersBySize: List<StatsFolder>,
    val screenshotSources: List<StatsCount<StatsSource?>>,
)

internal fun statsBreakdowns(rows: List<StatsGalleryMedia>, zone: ZoneId): StatsBreakdowns {
    val formats = HashMap<String?, IntCounter>()
    val videoResolutions = HashMap<StatsResolution?, IntCounter>()
    val frameRates = HashMap<Int?, IntCounter>()
    val cameras = HashMap<String?, IntCounter>()
    val screenshotSources = HashMap<StatsSource?, IntCounter>()
    val folders = HashMap<String, FolderAccumulator>()
    val time = StatsTimeAccumulator(zone)
    var photoAnalyzable = 0
    var photoPending = 0
    var videoAnalyzable = 0
    var videoPending = 0
    for (row in rows) {
        val item = row.record.item
        formats.increment(item.detectedFormat)
        val canAnalyze = item.mediaStoreId != null && !row.isMissing
        val pending = canAnalyze && row.enrichmentVersion < MediaEnrichmentStore.STATS_VERSION
        if (item.mediaType == MediaType.IMAGE) {
            if (canAnalyze) photoAnalyzable++
            if (pending) photoPending++ else cameras.increment(row.cameraModel)
        } else {
            if (canAnalyze) videoAnalyzable++
            if (pending) videoPending++ else frameRates.increment(row.videoFrameRate)
            videoResolutions.increment(orientedResolution(item.width, item.height, row.record.rotationDegrees % 180 != 0))
        }
        val albumId = row.record.albumId
        if (albumId != null) {
            val acc = folders.getOrPut(albumId) { FolderAccumulator(row.folderName.orEmpty(), row.folderPath.orEmpty()) }
            acc.count++
            acc.sizeBytes = addNonNegative(acc.sizeBytes, item.sizeBytes)
        }
        if (row.screenshot) screenshotSources.increment(row.sourceApp?.let { StatsSource(it, row.sourceLabel) })
        if (!row.record.isSuspiciousDate) {
            item.takenAt?.let { time.record(it, row.takenAtHasTime, item.mediaType == MediaType.IMAGE) }
        }
    }
    return buildStatsBreakdowns(formats, videoResolutions, frameRates,
        StatsAnalysis(videoAnalyzable - videoPending, videoAnalyzable), cameras,
        StatsAnalysis(photoAnalyzable - photoPending, photoAnalyzable), time.build(), folders.values, screenshotSources)
}

internal class IntCounter(var value: Int = 0)

internal class FolderAccumulator(val name: String, val path: String, var count: Int = 0, var sizeBytes: Long = 0L)

internal fun <T> HashMap<T, IntCounter>.increment(key: T) {
    val existing = this[key]
    if (existing != null) existing.value++ else put(key, IntCounter(1))
}

internal fun orientedResolution(width: Int, height: Int, swapped: Boolean): StatsResolution? {
    val w = if (swapped) height else width
    val h = if (swapped) width else height
    return if (w > 0 && h > 0) StatsResolution(w, h) else null
}

internal fun buildStatsBreakdowns(
    formats: Map<String?, IntCounter>,
    videoResolutions: Map<StatsResolution?, IntCounter>,
    frameRates: Map<Int?, IntCounter>,
    frameRateAnalysis: StatsAnalysis,
    cameras: Map<String?, IntCounter>,
    cameraAnalysis: StatsAnalysis,
    time: StatsTime,
    folderAccumulators: Collection<FolderAccumulator>,
    screenshotSources: Map<StatsSource?, IntCounter>,
): StatsBreakdowns {
    val folders = folderAccumulators.map { StatsFolder(it.name, it.path, it.count, it.sizeBytes) }
    val folderOrder = compareBy<StatsFolder> { it.name }.thenBy { it.path }
    return StatsBreakdowns(
        formats = formats.toStatsCounts(),
        videoResolutions = videoResolutions.toStatsCounts(),
        frameRates = frameRates.toStatsCounts(),
        frameRateAnalysis = frameRateAnalysis,
        cameras = cameras.toStatsCounts(),
        cameraAnalysis = cameraAnalysis,
        time = time,
        foldersByCount = folders.sortedWith(compareByDescending<StatsFolder> { it.count }.then(folderOrder)).take(5),
        foldersBySize = folders.sortedWith(compareByDescending<StatsFolder> { it.sizeBytes }.then(folderOrder)).take(5),
        screenshotSources = screenshotSources.toStatsCounts(),
    )
}

private fun <T> Map<T, IntCounter>.toStatsCounts(): List<StatsCount<T>> =
    entries.map { StatsCount(it.key, it.value.value) }
        .sortedWith(compareByDescending<StatsCount<T>> { it.count }.thenBy { it.key == null }.thenBy { it.key.toString() })

/** Caches the current local-day bounds to avoid repeated Instant.atZone conversions across clustered timestamps. */
internal class StatsTimeAccumulator(private val zone: ZoneId) {
    private val years = HashMap<Int, IntCounter>()
    private val months = HashMap<YearMonth, IntCounter>()
    private val photoDays = HashMap<LocalDate, IntCounter>()
    private val weekdays = IntArray(7)
    private val hours = IntArray(24)
    private var dayStartMs = Long.MIN_VALUE
    private var dayEndMs = Long.MIN_VALUE
    private var dayIs24h = false
    private var dayYear = 0
    private var dayMonth: YearMonth? = null
    private var dayDate: LocalDate? = null
    private var dayOfWeekOrdinal = 0

    fun record(takenAt: Long, hasTime: Boolean, isPhoto: Boolean) {
        if (takenAt >= dayStartMs && takenAt < dayEndMs) {
            years.increment(dayYear)
            months.increment(dayMonth!!)
            weekdays[dayOfWeekOrdinal]++
            if (hasTime) {
                val hour = if (dayIs24h) ((takenAt - dayStartMs) / 3_600_000L).toInt()
                else Instant.ofEpochMilli(takenAt).atZone(zone).hour
                hours[hour]++
            }
            if (isPhoto) photoDays.increment(dayDate!!)
            return
        }
        val local = Instant.ofEpochMilli(takenAt).atZone(zone)
        val date = local.toLocalDate()
        val year = local.year
        val month = YearMonth.of(year, local.monthValue)
        val weekday = local.dayOfWeek.ordinal
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        dayStartMs = start
        dayEndMs = end
        dayIs24h = end - start == 86_400_000L
        dayYear = year
        dayMonth = month
        dayDate = date
        dayOfWeekOrdinal = weekday
        years.increment(year)
        months.increment(month)
        weekdays[weekday]++
        if (hasTime) hours[local.hour]++
        if (isPhoto) photoDays.increment(date)
    }

    fun build(): StatsTime {
        var busiestDate: LocalDate? = null
        var busiestCount = 0
        for ((date, counter) in photoDays) {
            val c = counter.value
            if (busiestDate == null || c > busiestCount || (c == busiestCount && date > busiestDate)) {
                busiestDate = date; busiestCount = c
            }
        }
        return StatsTime(
            years.mapValues { it.value.value },
            months.mapValues { it.value.value },
            DayOfWeek.entries.map { StatsCount(it, weekdays[it.ordinal]) },
            hours.mapIndexed { hour, count -> StatsCount(hour, count) },
            busiestDate?.let { StatsCount(it, busiestCount) },
        )
    }
}
