package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import java.util.UUID
import kotlinx.coroutines.flow.distinctUntilChanged
import pl.nightbosman.klisza.core.model.TransferState

internal data class TransferCandidate(val mediaId: String, val sizeBytes: Long, val isPrivate: Boolean)

sealed interface EnqueueResult {
    data class ReviewPrivate(val mediaIds: Set<String>) : EnqueueResult
    data class Added(val itemCount: Int) : EnqueueResult
    data object Empty : EnqueueResult
}

data class TransferSource(val item: MediaItemEntity, val trash: TrashEntity?, val album: AlbumEntity?)
data class QueueProgress(val total: Long, val completed: Long)

class TransferQueue(private val database: MediaIndex) {
    private val metadata = database.metadata()
    private val media = database.media()

    val hasPendingBatches = metadata.observePendingBatches().distinctUntilChanged()
    val hasUnpausedBatches = metadata.observeUnpausedBatches().distinctUntilChanged()
    val hasRequestedBatches = metadata.observeRequestedBatches().distinctUntilChanged()
    val hasFailedTransfers = metadata.observeFailedTransfers().distinctUntilChanged()
    val transferError = metadata.observeTransferError().distinctUntilChanged()
    fun hasRetryableBatches(ciemniaId: String) = metadata.observeRetryableBatches(ciemniaId).distinctUntilChanged()

    suspend fun enqueue(mediaIds: List<String>, approvedPrivate: Set<String> = emptySet(),
        omitPrivate: Boolean = false, now: Long = System.currentTimeMillis()): EnqueueResult = database.withTransaction {
        val ids = mediaIds.distinct()
        val candidates = ids.chunked(900).flatMap { media.transferCandidates(it) }.associateBy { it.mediaId }
        val selected = ids.mapNotNull(candidates::get).filterNot { omitPrivate && it.isPrivate }
        val privateIds = selected.filter { it.isPrivate }.mapTo(mutableSetOf()) { it.mediaId }
        if (!approvedPrivate.containsAll(privateIds)) return@withTransaction EnqueueResult.ReviewPrivate(privateIds)
        if (selected.isEmpty()) return@withTransaction EnqueueResult.Empty

        val batchId = UUID.randomUUID().toString()
        metadata.putBatch(BatchEntity(batchId, now, totalBytes = selected.sumOf { it.sizeBytes.coerceAtLeast(0) }))
        metadata.insertTransfers(selected.mapIndexed { position, item ->
            TransferQueueEntity(UUID.randomUUID().toString(), batchId, item.mediaId, position,
                privateApproved = item.isPrivate)
        })
        EnqueueResult.Added(selected.size)
    }

    suspend fun nextBatch(immediate: Boolean = true) = metadata.nextBatch(immediate)
    suspend fun transfers(batchId: String) = metadata.transfers(batchId)
    suspend fun putBatch(batch: BatchEntity) = metadata.putBatch(batch)
    suspend fun putTransfer(item: TransferQueueEntity) = metadata.putTransfer(item)
    suspend fun progress() = metadata.queueProgress()
    suspend fun requestPendingBatches(includePaused: Boolean = true) = metadata.requestPendingBatches(includePaused)
    suspend fun waitingTransferCount() = metadata.waitingTransferCount()
    suspend fun pauseBatch(batchId: String) = database.withTransaction {
        if (metadata.pauseBatch(batchId) != 0) metadata.resetInterruptedTransfers(batchId)
    }
    suspend fun retryFailedBatches(ciemniaId: String) = database.withTransaction {
        metadata.retryFailedTransfers(ciemniaId)
        metadata.retryFailedBatches(ciemniaId)
    }

    suspend fun recordReceipt(item: TransferQueueEntity, receipt: ReceiptEntity,
        updateTrashManifest: suspend (TrashEntity) -> Unit) = database.withTransaction {
        require(receipt.fileId == item.fileId && receipt.mediaId == item.mediaId)
        if (metadata.receipt(receipt.ciemniaId, receipt.fileId) == null) metadata.putReceipt(receipt)
        metadata.trash(item.mediaId)?.takeIf { it.isExpiryHeld }?.let {
            val released = it.copy(isExpiryHeld = false)
            updateTrashManifest(released)
            metadata.putTrash(released)
        }
        metadata.putTransfer(item.copy(state = TransferState.RECEIVED, errorCode = null, retryAtMs = null))
    }

    suspend fun failBatch(batch: BatchEntity, code: String) = database.withTransaction {
        metadata.failPendingTransfers(batch.batchId, code)
        metadata.putBatch(batch.copy(state = TransferState.FAILED, finishedAtMs = System.currentTimeMillis(),
            errorCode = code, retryAtMs = null))
    }

    suspend fun source(mediaId: String): TransferSource? = database.withTransaction {
        val item = media.item(mediaId)?.takeUnless { it.isMissing } ?: return@withTransaction null
        val trash = metadata.trash(mediaId)
        val albumId = if (trash != null) trash.originalAlbumId else item.albumId
        TransferSource(item, trash, albumId?.let { media.album(it) })
    }
}
