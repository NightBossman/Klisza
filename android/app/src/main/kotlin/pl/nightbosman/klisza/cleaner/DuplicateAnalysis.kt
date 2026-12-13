package pl.nightbosman.klisza.cleaner

import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.GridMediaItem

internal data class ExactDuplicateGroup(val keeper: GridMediaItem, val duplicates: List<GridMediaItem>)

internal class DuplicateAnalysis(database: MediaIndex, private val readHash: suspend (MediaItemEntity) -> String,
    private val requireAccess: () -> Unit) {
    private val dao = database.media()
    private val store = MediaEnrichmentStore(database)

    fun observeGroups(albumId: String? = null) = dao.observeExactDuplicates(albumId).map(::toExactGroups)

    suspend fun groups(albumId: String? = null): List<ExactDuplicateGroup> = toExactGroups(dao.exactDuplicates(albumId))

    private fun toExactGroups(rows: List<pl.nightbosman.klisza.core.data.ExactDuplicate>) =
        rows.groupBy({ it.item.sizeBytes to it.contentHash }, { it.item }).values.map { items ->
            ExactDuplicateGroup(items.first(), items.drop(1))
        }

    suspend fun drain(): Boolean {
        var complete = true
        val pending = ArrayList<Pair<MediaItemEntity, String>>(HASH_BATCH_SIZE)
        suspend fun flush() {
            if (pending.isEmpty()) return
            if (!store.applyContentHashes(pending)) complete = false
            pending.clear()
        }
        try {
            for (candidate in dao.pendingContentHashes()) {
                currentCoroutineContext().ensureActive()
                requireAccess()
                val item = dao.contentHashCandidate(candidate.mediaId, candidate.sizeBytes) ?: continue
                val hash = try {
                    readHash(item)
                } catch (_: IOException) {
                    complete = false
                    continue
                } catch (_: SecurityException) {
                    requireAccess()
                    continue
                } catch (_: UnsupportedOperationException) {
                    continue
                }
                requireAccess()
                pending.add(item to hash)
                if (pending.size >= HASH_BATCH_SIZE) flush()
            }
            flush()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            if (pending.isNotEmpty()) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    try { store.applyContentHashes(pending) } catch (_: Exception) { }
                }
            }
            throw cancelled
        }
        return complete
    }

    private companion object {
        const val HASH_BATCH_SIZE = 16
    }
}
