package pl.nightbosman.klisza

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transform

// Holding the upstream lets Room merge a burst of writes into one query; the first change is not delayed.
internal fun <T> Flow<T>.throttleLatest(periodMs: Long): Flow<T> = transform { value ->
    emit(value)
    delay(periodMs)
}

internal const val INDEX_UPDATE_PERIOD_MS = 500L
