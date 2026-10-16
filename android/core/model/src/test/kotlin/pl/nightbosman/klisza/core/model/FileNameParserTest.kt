package pl.nightbosman.klisza.core.model

import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class FileNameParserTest {
    @Test fun realMiuiNamePreservesPackageAndMilliseconds() {
        val parsed = FileNameParser.parse("Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg")
        assertEquals(FileNameKind.SCREENSHOT, parsed.kind)
        assertEquals("com.instagram.android", parsed.sourceApp)
        assertEquals(LocalDateTime.of(2026, 10, 3, 3, 50, 9, 785_000_000), parsed.localDateTime)
        assertTrue(parsed.hasTime)
    }

    @Test fun cameraImagesAndVideosAcceptSuffixes() {
        listOf("IMG_20260901_121314.jpg", "VID_20260901_121314_001.MP4", "IMG_20260901_121314_rotated.jpeg").forEach {
            val parsed = FileNameParser.parse(it)
            assertEquals(FileNameKind.CAMERA, parsed.kind)
            assertEquals(LocalDateTime.of(2026, 9, 1, 12, 13, 14), parsed.localDateTime)
            assertTrue(parsed.hasTime)
        }
    }

    @Test fun whatsappImagesAndVideosHaveOnlyADateAtNoon() {
        listOf("IMG-20260920-WA0001.jpg", "VID-20260920-WA0099_copy.mp4").forEach {
            val parsed = FileNameParser.parse(it)
            assertEquals(FileNameKind.WHATSAPP, parsed.kind)
            assertEquals(LocalDateTime.of(2026, 9, 20, 12, 0), parsed.localDateTime)
            assertFalse(parsed.hasTime)
        }
    }

    @Test fun screenRecordingSupportsTheSpecifiedProvisionalPattern() {
        val parsed = FileNameParser.parse("Screenrecorder-2026-10-03-03-50-09-785_copy.mp4")
        assertEquals(FileNameKind.SCREEN_RECORDING, parsed.kind)
        assertEquals(785_000_000, parsed.localDateTime!!.nano)
        assertTrue(parsed.hasTime)
    }

    @Test fun invalidPackageNeverBecomesASourceButScreenshotRetainsItsDate() {
        listOf("instagram", "com.1app", "1com.app", "com..app", "com.app-bad", "com.app.more.bad!", "com._app").forEach {
            val parsed = FileNameParser.parse("Screenshot_2026-10-03-03-50-09-785_$it.jpg")
            assertEquals(FileNameKind.SCREENSHOT, parsed.kind)
            assertNotNull(parsed.localDateTime)
            assertNull(parsed.sourceApp)
        }
        assertEquals("com.App_2", FileNameParser.parse("Screenshot_2026-10-03-03-50-09-785_com.App_2.jpg").sourceApp)
        assertEquals(FileNameKind.SCREENSHOT, FileNameParser.parse("Screenshot_unknown.jpg").kind)
    }

    @Test fun invalidCalendarAndTimeValuesAreRejectedStrictly() {
        listOf("IMG_20260229_121314.jpg", "VID_20261301_121314.mp4", "IMG_20260101_240000.jpg",
            "IMG_20260101_126000.jpg", "VID-20260230-WA0001.mp4",
            "Screenshot_2026-10-03-03-50-60-785_com.app.jpg",
            "Screenrecorder-2026-02-30-03-50-09-785.mp4").forEach {
            assertNull(it, FileNameParser.parse(it).localDateTime)
        }
        assertNotNull(FileNameParser.parse("IMG_20240229_235959.jpg").localDateTime)
    }

    @Test fun unrelatedNamesPathsAndMalformedPatternsDoNotInventDates() {
        listOf("holiday.jpg", "copy_IMG_20260901_121314.jpg", "IMG_20260901_1213.jpg", "IMG-20260920-WA001.jpg",
            "IMG_20260901_121314", "Pictures/IMG_20260901_121314.jpg", "Pictures\\IMG_20260901_121314.jpg",
            "IMG_20260901_121314\n.jpg").forEach { assertNull(it, FileNameParser.parse(it).localDateTime) }
    }
}
