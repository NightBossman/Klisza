package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import java.util.UUID
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.core.model.ReceiptVia

internal data class TransferCandidate(val mediaId: String, val sizeBytes: Long, val isPrivate: Boolean)

sealed interface EnqueueResult {
    data class ReviewPrivate(val mediaIds: Set<String>) : EnqueueResult
    /** [queuedBehind]: an earlier unpaused Paczka is still unfinished, so this one waits in the queue. */
    data class Added(val itemCount: Int, val queuedBehind: Boolean = false) : EnqueueResult
    data object Empty : EnqueueResult
}

data class TransferSource(val item: MediaItemEntity, val trash: TrashEntity?, val album: AlbumEntity?)
data class TransferBatchSummary(val totalBytes: Long, val videoCount: Int)
data class QueueProgress(val total: Long, val completed: Long)
data class DiscardedTransfers(val ciemniaId: String?, val files: List<UUID>, val closed: Boolean)
data class MissingTransferCandidate(val mediaId: String, val volumeName: String, val path: String)
data class RecoveredReceipt(val source: MediaItemEntity, val hash: String, val savedPath: String)

private val pendingStates = setOf(TransferState.QUEUED, TransferState.SENDING, TransferState.VERIFYING)
private val EVENT_ERROR_CODE = Regex("E-[NSCFAX][1-6]")
private const val AUTOMATIC_ARCHIVE_INTERVAL_MS = 10 * 60 * 1000L

class TransferQueue(private val database: MediaIndex) {
    private val metadata = database.metadata()
    private val media = database.media()

    val hasPendingBatches = metadata.observePendingBatches().distinctUntilChanged()
    val hasUnpausedBatches = metadata.observeUnpausedBatches().distinctUntilChanged()
    val hasRequestedBatches = metadata.observeRequestedBatches().distinctUntilChanged()
    val hasFailedTransfers = metadata.observeFailedTransfers().distinctUntilChanged()
    val transferError = metadata.observeTransferError().distinctUntilChanged()
    val hubBatches = metadata.observeHubBatches().distinctUntilChanged()
    val hubErrors = metadata.observeHubErrors().distinctUntilChanged()
    val eventLog = metadata.observeTransferEvents().distinctUntilChanged()
    val hasAutomaticArchivePending = media.observeAutomaticArchivePending().distinctUntilChanged()
    fun hubEntries(batchId: String, limit: Int = -1, errorCode: String? = null) =
        media.observeHubEntries(batchId, limit, errorCode).distinctUntilChanged()
    suspend fun hubGridTarget(mediaId: String) = media.observeStatsItem(mediaId, includeHidden = true).first()
    fun hasRetryableBatches(ciemniaId: String) = metadata.observeRetryableBatches(ciemniaId).distinctUntilChanged()

    suspend fun enqueue(mediaIds: List<String>, approvedPrivate: Set<String> = emptySet(),
        omitPrivate: Boolean = false, now: Long = System.currentTimeMillis()): EnqueueResult = database.withTransaction {
        val ids = mediaIds.distinct()
        val candidates = ids.chunked(900).flatMap { media.transferCandidates(it) }.associateBy { it.mediaId }
        val selected = ids.mapNotNull(candidates::get).filterNot { omitPrivate && it.isPrivate }
        val privateIds = selected.filter { it.isPrivate }.mapTo(mutableSetOf()) { it.mediaId }
        if (!approvedPrivate.containsAll(privateIds)) return@withTransaction EnqueueResult.ReviewPrivate(privateIds)
        enqueueCandidates(selected, now)
    }

    suspend fun enqueueMissingArchive(albumId: String, now: Long = System.currentTimeMillis()): EnqueueResult =
        database.withTransaction { enqueueCandidates(media.missingArchiveItems(albumId), now) }

    suspend fun enqueueAutomaticArchive(now: Long = System.currentTimeMillis()): Long? = database.withTransaction {
        val selected = media.automaticArchiveCandidates()
        if (selected.isNotEmpty()) {
            val next = metadata.lastAutomaticArchiveBatch()?.let { it + AUTOMATIC_ARCHIVE_INTERVAL_MS }
            if (next != null && next > now) return@withTransaction next
            enqueueCandidates(selected, now, automaticArchive = true)
        }
        media.disarmArchiveArrivals()
        null
    }

    suspend fun canArchiveAutomatically(mediaId: String) = media.canArchiveAutomatically(mediaId)

    suspend fun restoreReceipts(receiver: String, recovered: List<RecoveredReceipt>) = database.withTransaction {
        for ((source, hash, path) in recovered) {
            val id = source.mediaId
            val current = media.item(id) ?: continue
            if (current.generationModified != source.generationModified || current.path != source.path ||
                current.volumeName != source.volumeName || current.mediaStoreId != source.mediaStoreId ||
                current.modifiedAtMs != source.modifiedAtMs || current.sizeBytes != source.sizeBytes ||
                !media.visibleForReceiptRecovery(id) || metadata.receipts(id).any { it.ciemniaId == receiver }) continue
            val fileId = "restored:$id"
            metadata.putReceipt(ReceiptEntity("$receiver:$fileId", id, fileId, receiver, hash, path, ReceiptVia.DEDUP, 0))
            media.clearArchiveArrival(id)
        }
    }

    private suspend fun enqueueCandidates(selected: List<TransferCandidate>, now: Long,
        automaticArchive: Boolean = false): EnqueueResult {
        if (selected.isEmpty()) return EnqueueResult.Empty

        val queuedBehind = metadata.hasUnpausedBatch()
        val batchId = UUID.randomUUID().toString()
        metadata.putBatch(BatchEntity(batchId, now, totalBytes = selected.sumOf { it.sizeBytes.coerceAtLeast(0) },
            sendRequested = automaticArchive, automaticArchive = automaticArchive))
        metadata.insertTransfers(selected.mapIndexed { position, item ->
            TransferQueueEntity(UUID.randomUUID().toString(), batchId, item.mediaId, position,
                privateApproved = item.isPrivate)
        })
        appendEvent(TransferEvent.BATCH_QUEUED, now = now)
        return EnqueueResult.Added(selected.size, queuedBehind)
    }

    suspend fun nextBatch(immediate: Boolean = true) = metadata.nextBatch(immediate)

    suspend fun claimNextBatch(immediate: Boolean) = database.withTransaction {
        metadata.nextBatch(immediate)?.let { next ->
            next.copy(state = TransferState.SENDING).also { metadata.putBatch(it) }
        }
    }

    suspend fun writableHeldBatchId(batchId: String): String {
        val saved = metadata.batch(batchId)
        return if (saved == null || saved.state == TransferState.QUEUED && saved.ciemniaId == null &&
            saved.finishedAtMs == null) batchId else UUID.randomUUID().toString()
    }

    suspend fun missingTransferCandidates(volumes: Set<String>) = metadata.missingTransferCandidates(volumes)

    suspend fun failMissingTransfers(ids: Set<String>, errorCode: String) = database.withTransaction {
        val affected = ids.chunked(900).flatMap { metadata.pendingTransfersFor(it) }.groupBy { it.batchId }
        for ((batchId, entries) in affected) {
            val batch = metadata.batch(batchId) ?: continue
            for (entry in entries) metadata.putTransfer(entry.copy(state = TransferState.FAILED, errorCode = errorCode,
                retryAtMs = null, sendNow = false))
            val closed = metadata.transfers(batchId).none { it.state in pendingStates }
            if (closed) metadata.putBatch(batch.copy(state = TransferState.FAILED, errorCode = errorCode,
                finishedAtMs = System.currentTimeMillis(), retryAtMs = null))
            appendEvent(TransferEvent.TRANSFER_FAILURE, errorCode)
        }
        affected.keys.toSet()
    }

    internal suspend fun enqueueHeldTrash(item: MediaItemEntity, batchId: String, now: Long) {
        val existing = metadata.deletionTransfers(item.mediaId).firstOrNull { !item.isPrivate || it.privateApproved }
        if (existing != null) return
        val writableId = writableHeldBatchId(batchId)
        val batch = metadata.batch(writableId) ?: BatchEntity(writableId, now)
        val position = metadata.nextTransferPosition(batch.batchId)
        val total = batch.totalBytes ?: 0
        metadata.putBatch(batch.copy(totalBytes = total + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - total)))
        metadata.insertTransfers(listOf(TransferQueueEntity(UUID.randomUUID().toString(), batch.batchId, item.mediaId,
            position, deleteAfterReceipt = true, privateApproved = item.isPrivate)))
        if (position == 0) appendEvent(TransferEvent.BATCH_QUEUED, now = now)
    }

    suspend fun transfers(batchId: String) = metadata.transfers(batchId)
    suspend fun putBatch(batch: BatchEntity) = metadata.putBatch(batch)
    suspend fun putRunningBatch(batch: BatchEntity, recordFailure: Boolean = false) = database.withTransaction {
        val current = metadata.batch(batch.batchId) ?: return@withTransaction
        metadata.putBatch(batch.copy(sendRequested = batch.sendRequested || current.sendRequested))
        if (recordFailure) appendEvent(TransferEvent.TRANSFER_FAILURE, batch.errorCode)
    }
    suspend fun putTransfer(item: TransferQueueEntity) = metadata.putTransfer(item)
    suspend fun updateTransferOffset(fileId: String, offsetBytes: Long) = metadata.updateTransferOffset(fileId, offsetBytes)
    suspend fun batchSummary(batchId: String): TransferBatchSummary =
        metadata.batchStats(batchId).let { TransferBatchSummary(it.totalBytes, it.videoCount) }
    suspend fun putFailedTransfer(item: TransferQueueEntity) = database.withTransaction {
        metadata.putTransfer(item)
        appendEvent(TransferEvent.TRANSFER_FAILURE, item.errorCode)
    }
    suspend fun progress() = metadata.queueProgress()
    suspend fun requestPendingBatches(includePaused: Boolean = true) = metadata.requestPendingBatches(includePaused)
    suspend fun waitingTransferCount() = metadata.waitingTransferCount()
    suspend fun pauseBatch(batchId: String) = database.withTransaction {
        if (metadata.pauseBatch(batchId) != 0) {
            metadata.resetInterruptedTransfers(batchId)
            appendEvent(TransferEvent.BATCH_PAUSED)
        }
    }
    suspend fun resumeBatch(batchId: String) = database.withTransaction {
        if (metadata.resumeBatch(batchId) != 0) appendEvent(TransferEvent.BATCH_RESUMED)
    }
    suspend fun prioritizeTransfer(batchId: String, fileId: String) = metadata.prioritizeTransfer(batchId, fileId)
    suspend fun resetInterruptedTransfers(batchId: String) = metadata.resetInterruptedTransfers(batchId)
    suspend fun retryFailedBatches(ciemniaId: String, batchId: String? = null) = database.withTransaction {
        if (batchId != null) metadata.retryFailedItemsInPendingBatch(ciemniaId, batchId)
        metadata.retryFailedTransfers(ciemniaId, batchId)
        metadata.retryFailedBatches(ciemniaId, batchId)
        appendEvent(TransferEvent.TRANSFER_RETRY)
    }

    suspend fun retryHubError(ciemniaId: String, batchId: String, code: String) = database.withTransaction {
        val batch = metadata.batch(batchId)?.takeIf {
            it.state != TransferState.PAUSED && (it.ciemniaId == null || it.ciemniaId == ciemniaId)
        } ?: return@withTransaction
        val affected = metadata.transfers(batchId).filter {
            it.errorCode == code && (it.state == TransferState.FAILED || it.retryAtMs != null)
        }
        val batchError = batch.errorCode == code
        if (!batchError && affected.isEmpty()) return@withTransaction
        for (entry in affected) {
            val retry = if (entry.state == TransferState.FAILED) entry.copy(state = TransferState.QUEUED,
                errorCode = null, attemptCount = 0, retryAtMs = null, sendNow = true)
            else entry.copy(retryAtMs = null)
            metadata.putTransfer(retry)
        }
        val reopen = batch.finishedAtMs != null
        metadata.putBatch(batch.copy(
            state = if (reopen) TransferState.QUEUED else batch.state,
            finishedAtMs = null,
            sendRequested = batch.sendRequested || (reopen && affected.isEmpty()),
            errorCode = batch.errorCode.takeUnless { batchError && reopen },
            attemptCount = if (batchError && reopen) 0 else batch.attemptCount,
            retryAtMs = batch.retryAtMs.takeUnless { batchError },
        ))
        appendEvent(TransferEvent.TRANSFER_RETRY)
    }

    suspend fun discard(batchId: String, fileId: String?, remove: Boolean): DiscardedTransfers? = database.withTransaction {
        val batch = metadata.batch(batchId)?.takeIf { it.finishedAtMs == null } ?: return@withTransaction null
        val entries = metadata.transfers(batchId)
        val discarded = entries.filter {
            if (fileId == null) it.state in pendingStates || it.state == TransferState.FAILED
            else it.fileId == fileId && it.state in pendingStates
        }
        if (discarded.isEmpty()) return@withTransaction null
        for (entry in discarded) metadata.putTransfer(entry.copy(state = TransferState.CANCELLED, sendNow = false,
            errorCode = null, retryAtMs = null, removedFromQueue = remove))
        metadata.resetInterruptedTransfers(batchId)
        val discardedIds = discarded.mapTo(hashSetOf()) { it.fileId }
        val remaining = entries.filterNot { it.fileId in discardedIds }
        val closed = remaining.none { it.state in pendingStates }
        val failed = remaining.firstOrNull { it.state == TransferState.FAILED }
        val state = when {
            !closed && batch.state == TransferState.PAUSED -> TransferState.PAUSED
            !closed -> TransferState.QUEUED
            fileId == null -> TransferState.CANCELLED
            failed != null -> TransferState.FAILED
            remaining.any { it.state == TransferState.RECEIVED } -> TransferState.RECEIVED
            else -> TransferState.CANCELLED
        }
        metadata.putBatch(batch.copy(state = state, finishedAtMs = if (closed) System.currentTimeMillis() else null,
            errorCode = failed?.errorCode.takeIf { state == TransferState.FAILED }, retryAtMs = null, attemptCount = 0))
        appendEvent(TransferEvent.TRANSFER_CANCELLED)
        DiscardedTransfers(batch.ciemniaId, discarded.filter { it.declaration != null }.map { UUID.fromString(it.fileId) },
            closed && state != TransferState.FAILED)
    }

    suspend fun recordReceipt(item: TransferQueueEntity, receipt: ReceiptEntity,
        updateTrashManifest: suspend (TrashEntity) -> Unit): Boolean {
        require(receipt.fileId == item.fileId && receipt.mediaId == item.mediaId)
        val held = metadata.trash(item.mediaId)?.takeIf { it.isExpiryHeld }
        // Persist manifest updates off the SQLite write lock while still aborting before any DB write on I/O error.
        val released = held?.let {
            val releasedAt = System.currentTimeMillis().coerceAtLeast(it.trashedAtMs)
            it.copy(isExpiryHeld = false, retentionStartedAtMs = releasedAt,
                expiresAtMs = it.expiresAtMs?.let { deadline -> releasedAt + (deadline - it.trashedAtMs) })
                .also { updated -> updateTrashManifest(updated) }
        }
        return database.withTransaction {
            if (metadata.receipt(receipt.ciemniaId, receipt.fileId) == null) {
                metadata.putReceipt(receipt)
                appendEvent(TransferEvent.FILE_RECEIVED)
            }
            media.clearArchiveArrival(item.mediaId)
            val currentHeld = metadata.trash(item.mediaId)?.takeIf { it.isExpiryHeld }
            if (currentHeld != null && released != null) metadata.putTrash(released)
            metadata.putTransfer(item.copy(state = TransferState.RECEIVED, errorCode = null, retryAtMs = null, sendNow = false))
            currentHeld != null && released != null
        }
    }

    suspend fun failBatch(batch: BatchEntity, code: String, onlyPriority: Boolean = false): Boolean = database.withTransaction {
        metadata.failPendingTransfers(batch.batchId, code, onlyPriority)
        val closed = !onlyPriority || metadata.transfers(batch.batchId).none { it.state in pendingStates }
        val requested = metadata.batch(batch.batchId)?.sendRequested == true
        metadata.putBatch(batch.copy(state = if (closed) TransferState.FAILED else TransferState.QUEUED,
            finishedAtMs = System.currentTimeMillis().takeIf { closed }, sendRequested = batch.sendRequested || requested,
            errorCode = code, retryAtMs = null))
        appendEvent(TransferEvent.TRANSFER_FAILURE, code)
        closed
    }

    suspend fun recordEvent(event: TransferEvent, code: String? = null) = database.withTransaction { appendEvent(event, code) }

    private suspend fun appendEvent(type: TransferEvent, code: String? = null, now: Long = System.currentTimeMillis()) {
        val errorCode = code?.takeIf(EVENT_ERROR_CODE::matches)
        metadata.putEvent(EventLogEntity(occurredAtMs = now, type = type.storedType, errorCode = errorCode))
        metadata.trimTransferEvents()
    }

    suspend fun source(mediaId: String): TransferSource? {
        val trash = metadata.trash(mediaId)
        val item = media.item(mediaId)?.takeUnless { it.isMissing && trash == null } ?: return null
        val albumId = if (trash != null) trash.originalAlbumId else item.albumId
        return TransferSource(item, trash, albumId?.let { media.album(it) })
    }
}
