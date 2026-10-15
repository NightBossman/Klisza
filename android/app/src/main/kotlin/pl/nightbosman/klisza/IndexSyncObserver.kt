package pl.nightbosman.klisza

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce

@OptIn(FlowPreview::class)
suspend fun IndexSync.observe(changes: Flow<Unit>) {
    changes.conflate().debounce(300).catch { reportFailure() }.collect { synchronize() }
}
