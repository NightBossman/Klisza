package pl.nightbosman.klisza

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.InitialIndexState

data class EnrichmentPass(val completed: Int, val failed: Int, val pending: Int, val duplicatesPending: Boolean = false)

class MediaEnrichmentQueue(private val database: MediaIndex,
    private val enrich: suspend (MediaItemEntity) -> Boolean,
    private val requireAccess: () -> Unit = {},
    private val pause: suspend () -> Unit = { delay(10) },
    private val analyzeDuplicates: suspend () -> Boolean = { true }) {
    private val mutex = Mutex()
    private val visible = MutableStateFlow<List<String>>(emptyList())
    fun setVisible(mediaIds: List<String>) { visible.value = mediaIds.distinct().take(256) }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun observe(index: StateFlow<InitialIndexState>) = withContext(EnrichmentDispatcher.io) {
        var lastScannedRevision = 0L
        var allEnriched = false
        try {
            merge(index.filterIsInstance<InitialIndexState.Ready>().map { 1L }, visible.drop(1).map { 0L })
                .runningFold(0L, Long::plus).drop(1).conflate().collect { revision ->
                val scannedAgain = revision != lastScannedRevision
                if (!scannedAgain && allEnriched) return@collect
                try {
                    val pass = drain(includeDuplicates = scannedAgain)
                    lastScannedRevision = revision
                    allEnriched = pass.pending == 0 && pass.failed == 0 && !pass.duplicatesPending
                } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { allEnriched = false }
            }
        } finally { setVisible(emptyList()) }
    }

    suspend fun drain(includeDuplicates: Boolean = true): EnrichmentPass = withContext(EnrichmentDispatcher.io) {
        mutex.withLock {
            val dao = database.media()
            val version = MediaEnrichmentStore.VERSION
            val attempted = HashSet<String>()
            var page = emptyList<PendingEnrichment>()
            var pageIndex = 0
            var cursor: PendingEnrichment? = null
            var exhausted = false
            var completed = 0
            var failed = 0
            var lastCheckedVisible: List<String>? = null
            var readyVisible = emptySet<String>()
            while (true) {
                currentCoroutineContext().ensureActive()
                requireAccess()
                val visibleIds = visible.value
                if (visibleIds !== lastCheckedVisible) {
                    lastCheckedVisible = visibleIds
                    readyVisible = if (visibleIds.isEmpty()) emptySet()
                    else dao.pendingVisibleEnrichment(version, visibleIds).toHashSet()
                }
                var next: String? = null
                if (readyVisible.isNotEmpty()) {
                    for (id in visibleIds) {
                        if (id in readyVisible && id !in attempted) {
                            next = id
                            break
                        }
                    }
                    if (next == null) readyVisible = emptySet()
                }
                if (next == null) {
                    while (pageIndex >= page.size && !exhausted) {
                        val fetched = dao.pendingEnrichmentPage(version, cursor?.sortTime, cursor?.mediaId ?: "")
                        exhausted = fetched.isEmpty()
                        fetched.lastOrNull()?.let { cursor = it }
                        page = if (attempted.isEmpty()) fetched else fetched.filter { it.mediaId !in attempted }
                        pageIndex = 0
                    }
                    if (pageIndex >= page.size) break
                    next = page[pageIndex++].mediaId
                }
                if (!attempted.add(next)) continue
                val snapshot = dao.item(next) ?: continue
                if (snapshot.enrichmentVersion >= version || snapshot.isMissing || snapshot.isPrivate ||
                    database.metadata().trash(next) != null) continue
                try {
                    if (enrich(snapshot)) completed++
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (denied: SecurityException) {
                    throw denied
                } catch (_: Exception) { failed++ }
                pause()
            }
            val duplicatesPending = includeDuplicates && !analyzeDuplicates()
            EnrichmentPass(completed, failed, dao.pendingEnrichmentCount(version), duplicatesPending)
        }
    }
}
