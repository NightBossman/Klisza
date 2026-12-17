package pl.nightbosman.klisza

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.nightbosman.klisza.core.model.DateSource
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.viewer.DetailsDate
import pl.nightbosman.klisza.viewer.datesDisagree
import pl.nightbosman.klisza.viewer.formatDetailsBitrate
import pl.nightbosman.klisza.viewer.formatDetailsFrameRate
import pl.nightbosman.klisza.viewer.multiShareMimeType

class DetailsDatesTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val time = Instant.parse("2026-11-20T22:59:30Z").toEpochMilli()

    @Test fun comparesTheMostDistantKnownTimestampsWithAStrictMinuteThreshold() {
        val exif = DetailsDate(DateSource.EXIF, time)
        val store = DetailsDate(DateSource.MEDIA_STORE, time + 60_000)
        val absent = DetailsDate(DateSource.FILE_NAME, null)
        assertFalse(datesDisagree(listOf(exif, store, absent), zone))
        val modified = DetailsDate(DateSource.MODIFIED, time - 1)
        assertTrue(datesDisagree(listOf(exif, store, absent, modified), zone))
    }

    @Test fun aSourceWithoutTimeOnlyDisagreesAcrossLocalCalendarDays() {
        val name = DetailsDate(DateSource.FILE_NAME, time - 40_000_000, hasTime = false)
        val exif = DetailsDate(DateSource.EXIF, time)
        assertFalse(datesDisagree(listOf(name, exif), zone))
        assertTrue(datesDisagree(listOf(name, exif.copy(millis = time + 30_000)), zone))
    }

    @Test fun formatsVideoFrameRateAndBitrateAndMultiShareMimeType() {
        assertEquals("60", formatDetailsFrameRate(60.0))
        assertEquals("60", formatDetailsFrameRate(59.995))
        assertEquals("29,97", formatDetailsFrameRate(29.97))
        assertEquals("59,94", formatDetailsFrameRate(59.94))
        assertEquals("18,4\u00a0Mb/s", formatDetailsBitrate(18_400_000))
        assertEquals("128\u00a0kb/s", formatDetailsBitrate(128_000))
        assertEquals("512\u00a0b/s", formatDetailsBitrate(512))
        assertEquals("image/*", multiShareMimeType(listOf(MediaType.IMAGE, MediaType.IMAGE)))
        assertEquals("video/*", multiShareMimeType(listOf(MediaType.VIDEO)))
        assertEquals("*/*", multiShareMimeType(listOf(MediaType.IMAGE, MediaType.VIDEO)))
    }
}
