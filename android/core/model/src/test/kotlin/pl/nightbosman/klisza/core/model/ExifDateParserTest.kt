package pl.nightbosman.klisza.core.model

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ExifDateParserTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()

    @Test fun explicitOffsetDisambiguatesBothOccurrencesOfRepeatedHour() {
        assertEquals(ms("2026-10-25T00:30:00.785Z"), ExifDateParser.parse("2026:10:25 02:30:00", "+02:00", "785", zone))
        assertEquals(ms("2026-10-25T01:30:00.785Z"), ExifDateParser.parse("2026:10:25 02:30:00", "+01:00", "785", zone))
        assertEquals(ms("2026-10-25T00:30:00Z"), ExifDateParser.parse("2026:10:25 02:30:00", zone = zone))
    }

    @Test fun fractionalSecondsArePaddedOrTruncatedToMilliseconds() {
        listOf("7" to 700, "78" to 780, "785" to 785, "785123" to 785, " 007 " to 7, "bad" to 0).forEach { (text, fraction) ->
            assertEquals(ms("2026-09-01T10:13:14Z") + fraction,
                ExifDateParser.parse(" 2026:09:01 12:13:14 ", subSecTimeOriginal = text, zone = zone))
        }
    }

    @Test fun offsetsAreHonoredIndependentlyOfDeviceZone() {
        assertEquals(ms("2026-09-01T06:43:14Z"), ExifDateParser.parse("2026:09:01 12:13:14", "+05:30", zone = zone))
        assertEquals(ms("2026-09-01T15:43:14Z"), ExifDateParser.parse("2026:09:01 12:13:14", "-03:30", zone = zone))
        assertEquals(ms("2026-03-29T01:30:00Z"), ExifDateParser.parse("2026:03:29 02:30:00", "+01:00", zone = zone))
        assertNull(ExifDateParser.parse("2026:03:29 02:30:00", zone = zone))
    }

    @Test fun malformedFieldsNeverNormalizeAnInvalidDate() {
        listOf(null, "", "0000:00:00 00:00:00", "2026:02:29 12:00:00", "2026:09:01 24:00:00",
            "2026-09-01 12:13:14", "2026:09:01 12:13").forEach { assertNull(ExifDateParser.parse(it, zone = zone)) }
        listOf("bad", "+25:00", "+02", "Z").forEach {
            assertNull(ExifDateParser.parse("2026:09:01 12:13:14", it, zone = zone))
        }
    }

    @Test fun policyRejectsWellFormedButSuspiciousExif() {
        val policy = DatePolicy(Instant.parse("2026-10-26T12:00:00Z"), zone)
        listOf("1970:01:01 00:00:00", "1980:01:01 00:00:00", "2099:01:01 00:00:00").forEach {
            assertTrue(policy.resolve(exifTakenAtMs = ExifDateParser.parse(it, zone = zone)).undated)
        }
    }
}
