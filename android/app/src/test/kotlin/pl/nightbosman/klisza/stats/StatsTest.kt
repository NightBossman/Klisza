package pl.nightbosman.klisza.stats

import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.TrashRetention
import pl.nightbosman.klisza.core.data.StatsMedia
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

    private fun media(id: String, takenAt: Long?, size: Long, width: Int, height: Int,
        duration: Long? = null, suspicious: Boolean = false) = StatsMedia(
        GridMediaItem(id, "external_primary", 1, "Pictures/Demo/$id", id,
            if (duration == null) MediaType.IMAGE else MediaType.VIDEO, size, 1, 1, takenAt,
            duration, width = width, height = height), "demo", 0, suspicious)
}
