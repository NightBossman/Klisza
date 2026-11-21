package pl.nightbosman.klisza

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.nightbosman.klisza.core.model.DateSource
import pl.nightbosman.klisza.viewer.DetailsDate
import pl.nightbosman.klisza.viewer.datesDisagree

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
}
