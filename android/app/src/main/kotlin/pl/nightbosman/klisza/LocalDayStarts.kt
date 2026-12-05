package pl.nightbosman.klisza

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import pl.nightbosman.klisza.core.model.LocalDays

/** Start of the current local day in epoch ms. It wakes at midnight and at least once a minute,
 *  so a manual clock or time zone change is picked up without a broadcast receiver. */
internal fun localDayStarts(clock: () -> Instant = Instant::now, zone: () -> ZoneId = ZoneId::systemDefault,
    checkMs: Long = 60_000): Flow<Long> = flow {
    while (true) {
        val now = clock()
        val currentZone = zone()
        emit(LocalDays.start(now, currentZone).toEpochMilli())
        delay(Duration.between(now, LocalDays.next(now, currentZone)).toMillis().coerceIn(1, checkMs))
    }
}.distinctUntilChanged()
