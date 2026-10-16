package pl.nightbosman.klisza.core.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.nightbosman.klisza.core.model.SourceAppInfo
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class SourceAppRepository(private val database: MediaIndex,
    private val lookup: suspend (String) -> SourceAppInfo?,
    private val fallbackLabel: (String) -> String,
    private val now: () -> Long = System::currentTimeMillis) {
    private val mutex = Mutex()

    suspend fun resolve(sourceApp: String, refresh: Boolean = false): SourceAppEntity = mutex.withLock {
        require(SourceAppPolicy.isPackageName(sourceApp))
        val cached = database.metadata().sourceApp(sourceApp)
        if (cached != null && !refresh) return@withLock cached
        val installed = lookup(sourceApp)
        if (installed == null && cached != null) return@withLock cached
        val entry = SourceAppEntity(sourceApp, installed?.label ?: fallbackLabel(sourceApp),
            installed?.icon ?: cached?.icon, now())
        database.metadata().putSourceApp(entry)
        entry
    }
}
