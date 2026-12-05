package pl.nightbosman.klisza.core.model

import java.time.Instant
import java.time.ZoneId

/** Calendar days on the phone clock. Days around a clock change last 23 or 25 hours, so they are never 24 h steps. */
object LocalDays {
    fun start(instant: Instant, zone: ZoneId): Instant = instant.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()

    fun next(instant: Instant, zone: ZoneId): Instant =
        instant.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
}
