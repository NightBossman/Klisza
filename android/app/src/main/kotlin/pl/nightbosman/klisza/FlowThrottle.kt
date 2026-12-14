package pl.nightbosman.klisza

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withTimeoutOrNull

/** Breaks throttleLatest cooldowns immediately when the user initiates a direct write (favorite, rename, trash, hide). */
internal object UserMutationBus {
    private val lastMutationUptimeMs = AtomicLong(0L)
    val pulse = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun mark() {
        lastMutationUptimeMs.set(SystemClock.uptimeMillis())
        pulse.tryEmit(Unit)
    }

    fun recent(): Boolean {
        val at = lastMutationUptimeMs.get()
        return at > 0L && SystemClock.uptimeMillis() - at <= USER_MUTATION_WINDOW_MS
    }
}

// Holding the upstream lets Room merge a burst of writes into one query; user mutations pass immediately.
internal fun <T> Flow<T>.throttleLatest(periodMs: Long): Flow<T> = transform { value ->
    emit(value)
    if (!UserMutationBus.recent()) {
        withTimeoutOrNull(periodMs) { UserMutationBus.pulse.first() }
    }
}

internal const val INDEX_UPDATE_PERIOD_MS = 500L
private const val USER_MUTATION_WINDOW_MS = 750L
