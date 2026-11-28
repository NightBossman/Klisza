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
    suspend fun observe(index: StateFlow<InitialIndexState>) {
        var lastScannedRevision = 0L
        try {
            merge(index.filterIsInstance<InitialIndexState.Ready>().map { 1L }, visible.drop(1).map { 0L })
                .runningFold(0L, Long::plus).drop(1).conflate().collect { revision ->
                try {
                    drain(includeDuplicates = revision != lastScannedRevision)
                    lastScannedRevision = revision
                } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { }
            }
        } finally { setVisible(emptyList()) }
    }

    suspend fun drain(includeDuplicates: Boolean = true): EnrichmentPass = mutex.withLock {
        val dao = database.media()
        val version = MediaEnrichmentStore.VERSION
        val attempted = HashSet<String>()
        var page = emptyList<PendingEnrichment>()
        var cursor: PendingEnrichment? = null
        var exhausted = false
        var completed = 0
        var failed = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            requireAccess()
            val visibleIds = visible.value
            val readyVisible = if (visibleIds.isEmpty()) emptySet() else
                dao.pendingVisibleEnrichment(version, visibleIds).toSet()
            var next = visibleIds.firstOrNull { it in readyVisible && it !in attempted }
            if (next == null) {
                while (page.isEmpty() && !exhausted) {
                    page = dao.pendingEnrichmentPage(version, cursor?.sortTime, cursor?.mediaId ?: "")
                    exhausted = page.isEmpty()
                    page.lastOrNull()?.let { cursor = it }
                    page = page.filter { it.mediaId !in attempted }
                }
                next = page.firstOrNull()?.mediaId ?: break
                page = page.drop(1)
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
