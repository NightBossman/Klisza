package pl.nightbosman.klisza

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalDayStartsTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")
    private fun at(text: String, zone: ZoneId = warsaw) = LocalDateTime.parse(text).atZone(zone).toInstant()

    @Test fun emitsOncePerDayAcrossTheAutumnClockChange() = runBlocking {
        val times = ArrayDeque(listOf(at("2026-10-24T23:59:59.990"), at("2026-10-25T00:00:00.001"),
            Instant.parse("2026-10-25T00:30:00Z"), Instant.parse("2026-10-25T01:30:00Z"), at("2026-10-26T00:00")))
        var now = times.first()
        val days = withTimeout(5_000) {
            localDayStarts({ times.removeFirstOrNull()?.also { now = it } ?: now }, { warsaw }, checkMs = 5).take(3).toList()
        }
        assertEquals(listOf("2026-10-24T00:00", "2026-10-25T00:00", "2026-10-26T00:00").map { at(it).toEpochMilli() }, days)
    }

    @Test fun aTimeZoneChangeMovesTheDayWithoutWaitingForMidnight() = runBlocking {
        val instant = Instant.parse("2026-12-05T23:30:00Z")
        val zones = ArrayDeque(listOf(ZoneId.of("UTC"), ZoneId.of("UTC"), warsaw))
        var zone = zones.first()
        val days = withTimeout(5_000) {
            localDayStarts({ instant }, { zones.removeFirstOrNull()?.also { zone = it } ?: zone }, checkMs = 5).take(2).toList()
        }
        assertEquals(listOf(at("2026-12-05T00:00", ZoneId.of("UTC")).toEpochMilli(), at("2026-12-06T00:00").toEpochMilli()), days)
    }
}
