package pl.nightbosman.klisza.stats

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.TrashRetention
import pl.nightbosman.klisza.core.data.StatsMedia
import pl.nightbosman.klisza.core.data.StatsGalleryMedia
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.StatsTrashEntry
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType

class StatsTest {
    @Test fun countsAndRecordsUseKnownValuesAndPreferNewerTies() {
        val stats = stats(listOf(
            media("old", 10, 400, 40, 20), media("new", 20, 400, 20, 40),
            media("larger", 30, 800, 40, 40), media("same", 30, 800, 40, 40),
            media("suspicious", 1, 100, 0, 40, suspicious = true),
            media("clip-a", 60, 200, 20, 40, duration = 3_000),
            media("clip-b", 70, 300, 20, 40, duration = 3_000),
            media("clip-c", 80, 0, 0, 0, duration = 0),
        ))

        assertEquals(5, stats.photos)
        assertEquals(3, stats.videos)
        assertEquals(3_000L, stats.sizeBytes)
        assertEquals(375L, stats.averageBytes)
        assertEquals(6_000L, stats.videoDurationMs)
        assertEquals(1, stats.suspiciousDates)
        val photos = stats.photoRecords.associate { it.kind to it.media.item.mediaId }
        assertEquals("old", photos[StatsRecordKind.OLDEST])
        assertEquals("larger", photos[StatsRecordKind.NEWEST])
        assertEquals("larger", photos[StatsRecordKind.LARGEST])
        assertEquals("suspicious", photos[StatsRecordKind.SMALLEST])
        assertEquals("larger", photos[StatsRecordKind.HIGHEST_RESOLUTION])
        assertEquals("new", photos[StatsRecordKind.LOWEST_RESOLUTION])
        val videos = stats.videoRecords.associate { it.kind to it.media.item.mediaId }
        assertEquals("clip-b", videos[StatsRecordKind.LONGEST])
        assertEquals("clip-b", videos[StatsRecordKind.SHORTEST])
        assertEquals("clip-b", videos[StatsRecordKind.LOWEST_RESOLUTION])
    }

    @Test fun emptyAndUnknownMediaHaveNoRecords() {
        val empty = stats(emptyList())
        assertEquals(0L, empty.averageBytes)
        assertTrue(empty.photoRecords.isEmpty())
        assertTrue(empty.videoRecords.isEmpty())
        val unknown = stats(listOf(media("unknown", null, 0, 0, 0, duration = 0)))
        assertEquals(1, unknown.videos)
        assertTrue(unknown.videoRecords.isEmpty())
    }

    @Test fun trashUsesCurrentRetentionAndSkipsHeldAndLegacyDeadlines() {
        val retention = TrashRetention("Trash/", dayMs = 100)
        val entries = listOf(StatsTrashEntry(2, "Trash/one", 20, false),
            StatsTrashEntry(3, "Trash/two", 0, true), StatsTrashEntry(4, "OldTrash/three", 1, false))
        assertEquals(StatsTrash(3, 9, 220), statsTrash(entries, 2, retention))
        assertEquals(StatsTrash(3, 9, null), statsTrash(entries, null, retention))
    }

    @Test fun calendarUsesLocalDatesAndOnlyKnownHours() {
        val rows = listOf(
            breakdown("night", "2024-12-31T23:05:00Z"),
            breakdown("date-only", "2025-01-01T23:00:00Z").copy(takenAtHasTime = false),
            breakdown("video", "2025-01-02T12:00:00Z", duration = 1_000),
            breakdown("suspicious", "2025-01-02T12:00:00Z", suspicious = true),
            breakdown("undated", null),
        )
        val time = statsBreakdowns(rows, ZoneId.of("Europe/Warsaw")).time
        assertEquals(mapOf(2025 to 3), time.years)
        assertEquals(mapOf(YearMonth.of(2025, 1) to 3), time.months)
        assertEquals(StatsCount(LocalDate.of(2025, 1, 2), 1), time.mostActivePhotoDay)
        assertEquals(StatsCount(DayOfWeek.THURSDAY, 2), time.weekdays[3])
        assertEquals(StatsCount(0, 1), time.hours[0])
        assertEquals(StatsCount(13, 1), time.hours[13])
        assertEquals(2, time.hours.sumOf { it.count })
    }

    @Test fun breakdownsKeepUnknownsSeparateFromPendingAndRankFolders() {
        val first = breakdown("camera", null).copy(cameraModel = "Demo", folderName = "First")
        val pending = breakdown("pending", null).copy(enrichmentVersion = 2, folderName = "First")
        val detached = breakdown("detached", null).let {
            it.copy(record = it.record.copy(item = it.record.item.copy(mediaStoreId = null)), isMissing = true, enrichmentVersion = 2)
        }
        val video = breakdown("clip", null, duration = 1_000).let {
            it.copy(record = it.record.copy(albumId = "clips", rotationDegrees = 90,
                item = it.record.item.copy(sizeBytes = 50_000, detectedFormat = "MP4")),
                videoFrameRate = 24, screenshot = true, sourceApp = "demo.source", sourceLabel = "Demo", folderName = "Clips")
        }
        val stats = statsBreakdowns(listOf(first, pending, detached, video), ZoneId.of("UTC"))
        assertEquals(StatsAnalysis(1, 2), stats.cameraAnalysis)
        assertEquals(listOf(StatsCount("Demo", 1), StatsCount(null, 1)), stats.cameras)
        assertEquals(StatsAnalysis(1, 1), stats.frameRateAnalysis)
        assertEquals(listOf(StatsCount(24, 1)), stats.frameRates)
        assertEquals(listOf(StatsCount(StatsResolution(180, 320), 1)), stats.videoResolutions)
        assertEquals(listOf(StatsCount(null, 3), StatsCount("MP4", 1)), stats.formats)
        assertEquals(listOf(StatsCount(StatsSource("demo.source", "Demo"), 1)), stats.screenshotSources)
        assertEquals("First", stats.foldersByCount.first().name)
        assertEquals("Clips", stats.foldersBySize.first().name)
    }

    private fun breakdown(id: String, instant: String?, duration: Long? = null, suspicious: Boolean = false) =
        StatsGalleryMedia(media(id, instant?.let { Instant.parse(it).toEpochMilli() }, 100, 320, 180, duration, suspicious),
            takenAtHasTime = true, cameraModel = null, videoFrameRate = null, enrichmentVersion = MediaEnrichmentStore.STATS_VERSION,
            isMissing = false, folderName = "Demo", folderPath = "Pictures/Demo/", sourceApp = null,
            sourceLabel = null, screenshot = false)

    private fun media(id: String, takenAt: Long?, size: Long, width: Int, height: Int,
        duration: Long? = null, suspicious: Boolean = false) = StatsMedia(
        GridMediaItem(id, "external_primary", 1, "Pictures/Demo/$id", id,
            if (duration == null) MediaType.IMAGE else MediaType.VIDEO, size, 1, 1, takenAt,
            duration, width = width, height = height), "demo", 0, suspicious)
}
