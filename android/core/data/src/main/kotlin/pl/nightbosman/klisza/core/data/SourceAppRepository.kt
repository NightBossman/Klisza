package pl.nightbosman.klisza.core.data

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.nightbosman.klisza.core.model.SourceAppInfo
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class SourceAppRepository(private val database: MediaIndex,
    private val lookup: suspend (String) -> SourceAppInfo?,
    private val fallbackLabel: (String) -> String,
    private val now: () -> Long = System::currentTimeMillis) {
    private val mutex = Mutex()
    private val memory = ConcurrentHashMap<String, SourceAppEntity>()

    suspend fun resolve(sourceApp: String, refresh: Boolean = false): SourceAppEntity {
        require(SourceAppPolicy.isPackageName(sourceApp))
        if (!refresh) memory[sourceApp]?.let { return it }
        return mutex.withLock {
            if (!refresh) memory[sourceApp]?.let { return@withLock it }
            val cached = database.metadata().sourceApp(sourceApp)
            if (cached != null && !refresh) {
                memory[sourceApp] = cached
                return@withLock cached
            }
            val installed = lookup(sourceApp)
            if (installed == null && cached != null) {
                memory[sourceApp] = cached
                return@withLock cached
            }
            val entry = SourceAppEntity(sourceApp, installed?.label ?: fallbackLabel(sourceApp),
                installed?.icon ?: cached?.icon, now())
            database.metadata().putSourceApp(entry)
            memory[sourceApp] = entry
            entry
        }
    }
}
