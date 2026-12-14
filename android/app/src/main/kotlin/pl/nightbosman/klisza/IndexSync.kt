package pl.nightbosman.klisza

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class IndexSync(private val database: MediaIndex, private val source: MediaStoreSource,
    private val folderPresence: FolderPresence = FolderPresence { _, _ -> null },
    private val sourceApps: SourceAppRepository? = null, private val mutex: Mutex = Mutex(),
    private val recoverAlbumChanges: suspend () -> Set<String> = { emptySet() },
    private val refreshCacheSuggestions: suspend () -> Unit = {},
    private val onVolumesScanned: (Set<String>) -> Unit = {},
    private val mutableState: MutableStateFlow<InitialIndexState> = MutableStateFlow(InitialIndexState.Idle)) {
    private val store = IndexSyncStore(database)
    @Volatile private var refreshedSuggestions = false
    val state = mutableState.asStateFlow()

    fun reportFailure() { mutableState.value = InitialIndexState.Failed }

    suspend fun synchronize() {
        var shouldRefreshSuggestions = false
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val initialScan = mutableState.value !is InitialIndexState.Ready
                if (initialScan) mutableState.value = InitialIndexState.Scanning(0)
                var processed = 0
                var changed = false
                try {
                    val pendingVolumes = recoverAlbumChanges()
                    val volumes = source.volumes()
                    for (volume in database.media().syncedVolumes().filter { it !in volumes }) {
                        database.media().storeIds(volume).chunked(256).forEach { database.media().markMissing(volume, it) }
                        AlbumRepository(database).reconcile(volume, FolderPresence { _, _ -> false })
                        changed = true
                    }
                    val scanned = volumes - pendingVolumes
                    for (volume in scanned.sorted()) {
                        val start = source.version(volume)
                        val saved = database.media().sync(volume)
                        val reset = saved != null && saved.mediaStoreVersion != start.version
                        if (reset) {
                            store.resetVersion(volume)
                            changed = true
                        }
                        val after = if (reset) null else saved?.generation?.takeIf { it >= 0 }
                        if (after == null) database.media().putSync(IndexSyncEntity(volume, start.version, -1))
                        check(after == null || start.generation >= after) { "MediaStore generation regressed" }
                        source.readChanges(volume, after, start.generation) { records ->
                            currentCoroutineContext().ensureActive()
                            check(source.version(volume).version == start.version) { "MediaStore version changed" }
                            records.mapNotNull { SourceAppPolicy.sourceApp(it.displayName, it.ownerPackageName) }
                                .distinct().forEach { sourceApps?.resolve(it) }
                            store.apply(volume, records, trackArrivals = after != null, reconcile = false)
                            processed += records.size
                            if (initialScan || after == null) mutableState.value = InitialIndexState.Scanning(processed)
                        }
                        val present = source.presentIds(volume)
                        check(source.version(volume).version == start.version) { "MediaStore version changed" }
                        if (store.complete(IndexSyncEntity(volume, start.version, start.generation), present)) changed = true
                        AlbumRepository(database).reconcile(volume, folderPresence)
                    }
                    mutableState.value = InitialIndexState.Ready(database.media().visibleCount())
                    if (scanned.isNotEmpty()) onVolumesScanned(scanned)
                    shouldRefreshSuggestions = !refreshedSuggestions || processed > 0 || changed
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.value = InitialIndexState.Failed
                }
            }
        }
        if (shouldRefreshSuggestions) {
            withContext(Dispatchers.IO) {
                refreshedSuggestions = true
                refreshCacheSuggestions()
            }
        }
    }
}
