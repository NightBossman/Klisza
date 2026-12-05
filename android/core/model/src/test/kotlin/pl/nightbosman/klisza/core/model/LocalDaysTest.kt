package pl.nightbosman.klisza.core.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalDaysTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")
    private fun at(text: String, zone: ZoneId = warsaw) = LocalDateTime.parse(text).atZone(zone).toInstant()

    @Test fun springForwardDayLastsTwentyThreeHours() {
        val afternoon = at("2026-03-29T15:00")
        assertEquals(at("2026-03-29T00:00"), LocalDays.start(afternoon, warsaw))
        assertEquals(at("2026-03-30T00:00"), LocalDays.next(afternoon, warsaw))
        assertEquals(Duration.ofHours(23), Duration.between(LocalDays.start(afternoon, warsaw), LocalDays.next(afternoon, warsaw)))
    }

    @Test fun fallBackDayLastsTwentyFiveHoursAndTheRepeatedHourStaysInIt() {
        val repeated = Instant.parse("2026-10-25T01:30:00Z")
        assertEquals(at("2026-10-25T00:00"), LocalDays.start(repeated, warsaw))
        assertEquals(Duration.ofHours(25), Duration.between(LocalDays.start(repeated, warsaw), LocalDays.next(repeated, warsaw)))
    }

    @Test fun midnightBelongsToTheNewDay() {
        val midnight = at("2026-12-06T00:00")
        assertEquals(midnight, LocalDays.start(midnight, warsaw))
        assertEquals(midnight, LocalDays.next(midnight.minusMillis(1), warsaw))
    }

    @Test fun aSkippedMidnightStartsTheDayAtTheFirstValidTime() {
        val santiago = ZoneId.of("America/Santiago")
        val morning = at("2019-09-08T10:00", santiago)
        assertEquals(at("2019-09-08T01:00", santiago), LocalDays.start(morning, santiago))
        assertEquals(Instant.parse("2019-09-08T04:00:00Z"), LocalDays.start(morning, santiago))
    }
}
