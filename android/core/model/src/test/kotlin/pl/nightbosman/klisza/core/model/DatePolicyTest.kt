package pl.nightbosman.klisza.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class DatePolicyTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val now = Instant.parse("2026-10-26T12:00:00Z")
    private val policy = DatePolicy(now, zone)
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()
    private val name = FileNameParser.parse("IMG_20260901_121314.jpg")

    @Test fun sourcesFallBackInTheRequiredOrder() {
        val exif = ms("2026-08-01T10:00:00Z")
        val store = ms("2026-08-02T10:00:00Z")
        val modified = ms("2026-08-03T10:00:00Z")
        assertEquals(ResolvedDate(exif, DateSource.EXIF, true), policy.resolve(exif, store, name, modified))
        assertEquals(ResolvedDate(store, DateSource.MEDIA_STORE, true), policy.resolve(0, store, name, modified))
        assertEquals(DateSource.FILE_NAME, policy.resolve(0, 0, name, modified).source)
        assertEquals(ResolvedDate(modified, DateSource.MODIFIED, true), policy.resolve(0, 0, modifiedAtMs = modified))
    }

    @Test fun appSavedFilesAreDatedWhenTheyReachedThePhone() {
        val origin = ms("2026-10-20T10:00:00Z")
        val added = ms("2026-10-25T21:30:00Z")
        val reddit = DatePolicy.downloadedAtMs("Download/demo.mp4", "demo.mp4", "com.reddit.frontpage", added, added)
        assertEquals(ResolvedDate(added, DateSource.DOWNLOADED, true), policy.resolve(origin, origin, modifiedAtMs = added,
            downloadedAtMs = reddit))
        assertEquals(added, DatePolicy.downloadedAtMs("Pictures/Reddit/demo.jpg", "demo.jpg", "com.reddit.frontpage", added, added))
        // A restore keeps the old mtime while MediaStore adds the file again.
        assertEquals(origin, DatePolicy.downloadedAtMs("Download/demo.jpg", "demo.jpg", "org.mozilla.firefox", added, origin))
        listOf(
            DatePolicy.downloadedAtMs("DCIM/Camera/demo.jpg", "demo.jpg", "com.android.camera", added, added),
            DatePolicy.downloadedAtMs("Pictures/demo.jpg", "demo.jpg", "com.google.android.GoogleCamera", added, added),
            DatePolicy.downloadedAtMs("DCIM/Screenshots/demo.jpg", "demo.jpg", "com.miui.gallery", added, added),
            DatePolicy.downloadedAtMs("Pictures/Demo/demo.jpg", "demo.jpg", "pl.nightbosman.klisza", added, added),
            DatePolicy.downloadedAtMs("Pictures/Gallery/demo.jpg", "demo.jpg", null, added, added),
            DatePolicy.downloadedAtMs("Download/IMG_20260901_121314.jpg", "IMG_20260901_121314.jpg", "org.mozilla.firefox",
                added, added),
            DatePolicy.downloadedAtMs("Pictures/WhatsApp/IMG-20260901-WA0001.jpg", "IMG-20260901-WA0001.jpg", "com.whatsapp",
                added, added),
        ).forEach { assertNull(it) }
        assertEquals(DateSource.EXIF, policy.resolve(origin, origin, modifiedAtMs = added, downloadedAtMs = 0).source)
    }

    @Test fun suspiciousValuesFallThroughAndAllMissingOrRejectedMeansUndated() {
        val rejected = listOf(0L, ms("1980-01-01T00:00:00Z"), ms("2099-01-01T00:00:00Z"), Long.MIN_VALUE, Long.MAX_VALUE)
        rejected.forEach {
            assertTrue(policy.isSuspiciousDate(it))
            assertEquals(DateSource.FILE_NAME, policy.resolve(it, it, name, it).source)
            val result = policy.resolve(it, it, modifiedAtMs = it)
            assertTrue(result.undated)
            assertTrue(result.isSuspiciousDate)
            assertFalse(result.hasTime)
            assertNull(result.source)
        }
        assertTrue(policy.resolve().undated)
    }

    @Test fun lowerCalendarBoundaryAndFutureToleranceAreInclusive() {
        val earliest = LocalDate.of(1990, 1, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val latest = now.plusSeconds(86_400).toEpochMilli()
        assertTrue(policy.isSuspiciousDate(earliest - 1))
        assertFalse(policy.isSuspiciousDate(earliest))
        assertFalse(policy.isSuspiciousDate(latest))
        assertTrue(policy.isSuspiciousDate(latest + 1))
    }

    @Test fun dateOnlyUsesLocalNoonWithoutInventingAKnownHour() {
        listOf("Europe/Warsaw", "Pacific/Kiritimati", "America/Adak").forEach { id ->
            val localZone = ZoneId.of(id)
            val result = DatePolicy(now, localZone).resolve(fileName = FileNameParser.parse("IMG-20261025-WA0001.jpg"))
            val local = Instant.ofEpochMilli(result.takenAt!!).atZone(localZone)
            assertEquals(LocalDate.of(2026, 10, 25), local.toLocalDate())
            assertEquals(12, local.hour)
            assertFalse(result.hasTime)
        }
    }

    @Test fun repeatedHourUsesUtcFromMediaStoreAndMillisecondsFromTheName() {
        val screenshot = FileNameParser.parse("Screenshot_2026-10-25-02-30-00-785_com.instagram.android.jpg")
        val first = policy.resolve(mediaStoreTakenAtMs = ms("2026-10-25T00:30:00Z"), fileName = screenshot)
        val second = policy.resolve(mediaStoreTakenAtMs = ms("2026-10-25T01:30:00Z"), fileName = screenshot)
        assertEquals(ms("2026-10-25T00:30:00.785Z"), first.takenAt)
        assertEquals(ms("2026-10-25T01:30:00.785Z"), second.takenAt)
        assertEquals(3_600_000L, second.takenAt!! - first.takenAt!!)
        assertEquals(DateSource.MEDIA_STORE, second.source)
        assertEquals(first.takenAt, policy.resolve(fileName = screenshot).takenAt)
    }

    @Test fun existingStorePrecisionIsPreservedAndMillisecondsOrderEqualSeconds() {
        fun screenshot(fraction: String) = FileNameParser.parse("Screenshot_2026-10-25-02-30-00-${fraction}_com.app.jpg")
        val store = ms("2026-10-25T01:30:00Z")
        assertEquals(store + 123, policy.resolve(mediaStoreTakenAtMs = store + 123, fileName = screenshot("785")).takenAt)
        assertTrue(policy.resolve(mediaStoreTakenAtMs = store, fileName = screenshot("100")).takenAt!! <
            policy.resolve(mediaStoreTakenAtMs = store, fileName = screenshot("900")).takenAt!!)
        assertEquals(store, policy.resolve(mediaStoreTakenAtMs = store, fileName = name).takenAt)
    }

    @Test fun springGapIsRejectedAndUtcStillWorks() {
        val gap = FileNameParser.parse("IMG_20260329_023000.jpg")
        assertNull(policy.fileNameTakenAtMs(gap))
        assertTrue(policy.resolve(fileName = gap).undated)
        val store = ms("2026-03-29T01:30:00Z")
        assertEquals(store, policy.resolve(mediaStoreTakenAtMs = store, fileName = gap).takenAt)
    }
}
