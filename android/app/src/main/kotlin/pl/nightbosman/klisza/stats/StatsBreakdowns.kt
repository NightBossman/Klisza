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
    val (photos, videos) = rows.partition { it.record.item.mediaType == MediaType.IMAGE }
    val folders = rows.filter { it.record.albumId != null }.groupBy { it.record.albumId }.values.map { members ->
        val first = members.first()
        StatsFolder(first.folderName.orEmpty(), first.folderPath.orEmpty(), members.size, members.sumNonNegative { it.record.item.sizeBytes })
    }
    val folderOrder = compareBy<StatsFolder> { it.name }.thenBy { it.path }
    return StatsBreakdowns(
        formats = rows.counts { it.record.item.detectedFormat },
        videoResolutions = videos.counts { it.videoResolution() },
        frameRates = videos.filterNot { it.analysisPending() }.counts { it.videoFrameRate },
        frameRateAnalysis = videos.analysis(),
        cameras = photos.filterNot { it.analysisPending() }.counts { it.cameraModel },
        cameraAnalysis = photos.analysis(),
        time = statsTime(rows, zone),
        foldersByCount = folders.sortedWith(compareByDescending<StatsFolder> { it.count }.then(folderOrder)).take(5),
        foldersBySize = folders.sortedWith(compareByDescending<StatsFolder> { it.sizeBytes }.then(folderOrder)).take(5),
        screenshotSources = rows.filter { it.screenshot }.counts { row -> row.sourceApp?.let { StatsSource(it, row.sourceLabel) } },
    )
}

private fun StatsGalleryMedia.videoResolution(): StatsResolution? {
    val (width, height) = if (record.rotationDegrees % 180 == 0) record.item.width to record.item.height
        else record.item.height to record.item.width
    return StatsResolution(width, height).takeIf { width > 0 && height > 0 }
}

private fun StatsGalleryMedia.canAnalyze() = record.item.mediaStoreId != null && !isMissing
private fun StatsGalleryMedia.analysisPending() = canAnalyze() && enrichmentVersion < MediaEnrichmentStore.STATS_VERSION

private fun List<StatsGalleryMedia>.analysis(): StatsAnalysis {
    val total = count { it.canAnalyze() }
    return StatsAnalysis(total - count { it.analysisPending() }, total)
}

private fun <T> List<StatsGalleryMedia>.counts(key: (StatsGalleryMedia) -> T): List<StatsCount<T>> =
    groupingBy(key).eachCount().map { StatsCount(it.key, it.value) }
        .sortedWith(compareByDescending<StatsCount<T>> { it.count }.thenBy { it.key == null }.thenBy { it.key.toString() })

private fun statsTime(rows: List<StatsGalleryMedia>, zone: ZoneId): StatsTime {
    val years = mutableMapOf<Int, Int>()
    val months = mutableMapOf<YearMonth, Int>()
    val photoDays = mutableMapOf<LocalDate, Int>()
    val weekdays = IntArray(7)
    val hours = IntArray(24)
    for (row in rows) {
        val takenAt = row.record.item.takenAt ?: continue
        if (row.record.isSuspiciousDate) continue
        val local = Instant.ofEpochMilli(takenAt).atZone(zone)
        years.merge(local.year, 1, Int::plus)
        months.merge(YearMonth.from(local), 1, Int::plus)
        weekdays[local.dayOfWeek.ordinal]++
        if (row.takenAtHasTime) hours[local.hour]++
        if (row.record.item.mediaType == MediaType.IMAGE) photoDays.merge(local.toLocalDate(), 1, Int::plus)
    }
    val busiest = photoDays.entries.maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
    return StatsTime(years, months, DayOfWeek.entries.map { StatsCount(it, weekdays[it.ordinal]) },
        hours.mapIndexed { hour, count -> StatsCount(hour, count) }, busiest?.let { StatsCount(it.key, it.value) })
}
