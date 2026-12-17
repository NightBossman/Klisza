package pl.nightbosman.klisza.ciemnia

import android.database.sqlite.SQLiteException
import android.os.SystemClock
import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AccessDeniedException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.data.BatchEntity
import pl.nightbosman.klisza.core.data.ReceiptEntity
import pl.nightbosman.klisza.core.data.TransferQueueEntity
import pl.nightbosman.klisza.core.data.TransferSource
import pl.nightbosman.klisza.core.files.TransferMediaReader
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.core.transfer.CiemniaAddress
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.CiemniaUploadSession
import pl.nightbosman.klisza.core.transfer.CiemniaUploadWorker
import pl.nightbosman.klisza.core.transfer.ErrorClass
import pl.nightbosman.klisza.core.transfer.ErrorCode
import pl.nightbosman.klisza.core.transfer.FileDeclaration
import pl.nightbosman.klisza.core.transfer.PairedDevice
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

private class AutomaticArchiveUnavailable : Exception()

internal class CiemniaQueueSender(
    private val queue: TransferQueue,
    private val media: TransferMediaReader,
    private val deleteCoordinator: DeleteCoordinator,
    private val notifications: TransferNotifications,
    private val privateAlbumName: String,
    private val rootAlbumName: String,
    private val onTrashReleased: () -> Unit = {},
    private val deviceName: () -> String? = { null },
    private val onContentHash: (suspend (MediaItemEntity, String) -> Unit)? = null,
) {
    suspend fun nextBatch(immediate: Boolean) = deleteCoordinator.nextTransferBatch(immediate)

    suspend fun failMissingSources(volumes: Set<String>) = withContext(Dispatchers.IO) {
        deleteCoordinator.withTransferSource {
            val missing = queue.missingTransferCandidates(volumes).filter { media.definitelyMissing(it.volumeName, it.path) }
                .mapTo(linkedSetOf()) { it.mediaId }
            queue.failMissingTransfers(missing, ErrorCode.F1.wireCode)
        }
    }

    suspend fun drain(client: CiemniaClient, device: PairedDevice, addresses: () -> List<CiemniaAddress>,
        takeBatch: suspend () -> Pair<BatchEntity, Boolean>?, onBatch: suspend (String, Int, Boolean) -> Unit,
        onProgress: (Int, Float, Long) -> Unit): Long? = withContext(Dispatchers.IO) {
        while (true) {
            val (next, immediate) = takeBatch() ?: break
            var batch = next
            batch.retryAtMs?.takeIf { it > System.currentTimeMillis() }?.let { return@withContext it }
            if (batch.ciemniaId != null && batch.ciemniaId != device.ciemniaId) {
                failBatch(batch, ErrorCode.S2)
                continue
            }
            val entries = queue.transfers(batch.batchId)
            val items = entries.filterNot { it.removedFromQueue }
            onBatch(batch.batchId, items.size, batch.sendRequested || immediate)
            val summary = queue.batchSummary(batch.batchId)
            val totalBytes = batch.totalBytes ?: summary.totalBytes
            batch = batch.copy(totalBytes = totalBytes, sendRequested = batch.sendRequested || immediate)
            queue.putRunningBatch(batch)
            var session: CiemniaUploadSession? = null
            val failure = try {
                val videos = summary.videoCount
                val opened = client.openBatch(device, addresses(), batch.batchId, entries.size, totalBytes, videos, deviceName())
                session = opened
                batch = batch.copy(state = TransferState.SENDING, ciemniaId = device.ciemniaId)
                queue.putRunningBatch(batch)
                val sentEntireBatch = sendFiles(opened, device, items, batch.sendRequested, batch.automaticArchive, onProgress)
                if (!sentEntireBatch) {
                    queue.putRunningBatch(batch.copy(state = TransferState.QUEUED, errorCode = null,
                        attemptCount = 0, retryAtMs = null))
                    continue
                }
                session = null
                opened.finish(batch.batchId)
                null
            } catch (retry: FileRetryPending) {
                val latest = queue.transfers(batch.batchId).filterNot { it.state in terminalStates }
                    .maxOfOrNull { it.retryAtMs ?: 0 } ?: 0
                val at = maxOf(retry.at, latest)
                queue.putRunningBatch(batch.copy(errorCode = ErrorCode.F2.wireCode, attemptCount = 0, retryAtMs = at))
                return@withContext at
            } catch (failure: ProtocolFailure) {
                failure.code
            } catch (_: IOException) {
                ErrorCode.A1
            }
            if (failure == null) {
                completeBatch(batch, device.name)
            } else {
                val retry = transferRetry(failure, batch.errorCode, batch.attemptCount, System.currentTimeMillis())
                val changed = batch.errorCode != failure.wireCode
                batch = batch.copy(errorCode = failure.wireCode, attemptCount = retry.attempts, retryAtMs = retry.retryAtMs)
                if (retry.errorClass == ErrorClass.PERMANENT) {
                    val closed = failBatch(batch, failure, device.name, onlyPriority = !batch.sendRequested)
                    if (closed && session != null) withContext(NonCancellable) {
                        try { withTimeoutOrNull(5_000) { session.finish(batch.batchId) } } catch (_: ProtocolFailure) { }
                    }
                    if (failure == ErrorCode.S1 || failure == ErrorCode.S2 || failure == ErrorCode.S3) return@withContext null
                } else {
                    queue.putRunningBatch(batch, recordFailure = true)
                    if (changed) notifications.failed(batch.batchId, failure, terminal = false)
                    return@withContext retry.retryAtMs
                }
            }
        }
        null
    }

    private suspend fun completeBatch(batch: BatchEntity, computer: String) {
        val entries = queue.transfers(batch.batchId)
        val failed = entries.firstOrNull { it.state == TransferState.FAILED }
        val error = failed?.errorCode
        val received = entries.filter { it.state == TransferState.RECEIVED }
        withContext(NonCancellable) {
            val state = when {
                failed != null -> TransferState.FAILED
                entries.all { it.state == TransferState.CANCELLED } -> TransferState.CANCELLED
                else -> TransferState.RECEIVED
            }
            queue.putBatch(batch.copy(state = state,
                finishedAtMs = System.currentTimeMillis(), errorCode = error, retryAtMs = null))
            val code = ErrorCode.entries.firstOrNull { it.wireCode == error }
            if (code == null) notifications.clearError(batch.batchId)
            else notifications.failed(batch.batchId, code, terminal = true)
            notifications.completed(batch.batchId, computer, received.size, received.sumOf { it.offsetBytes })
        }
    }

    private suspend fun failBatch(batch: BatchEntity, code: ErrorCode, computer: String? = null, onlyPriority: Boolean = false): Boolean {
        val received = if (computer == null) emptyList() else
            queue.transfers(batch.batchId).filter { it.state == TransferState.RECEIVED }
        return withContext(NonCancellable) {
            val closed = queue.failBatch(batch, code.wireCode, onlyPriority)
            notifications.failed(batch.batchId, code, terminal = true)
            if (closed && computer != null) {
                notifications.completed(batch.batchId, computer, received.size, received.sumOf { it.offsetBytes })
            }
            closed
        }
    }

    private suspend fun sendFiles(session: CiemniaUploadSession, device: PairedDevice,
        items: List<TransferQueueEntity>, entireBatch: Boolean, automaticArchive: Boolean,
        onProgress: (Int, Float, Long) -> Unit): Boolean {
        val pending = items.filterNot { it.state in terminalStates }
        val selected = pending.filter { entireBatch || it.sendNow }.sortedByDescending { it.sendNow }
        val total = items.size.coerceAtLeast(1)
        val completed = items.size - pending.size
        onProgress(completed, completed.toFloat() / total, 0)
        val workers = minOf(session.status.maxParallelUploads.coerceIn(1, 4), selected.size)
        if (workers > 0) {
            val nextIndex = AtomicInteger(0)
            val filePercents = IntArray(selected.size)
            val progressLock = Any()
            var runningSum = 0
            var doneInRun = 0
            coroutineScope {
                repeat(workers) {
                    launch {
                        session.withWorker { worker ->
                            while (true) {
                                val index = nextIndex.getAndIncrement()
                                if (index >= selected.size) break
                                val item = selected[index]
                                fun report(percent: Int, bytes: Long) = synchronized(progressLock) {
                                    val previous = filePercents[index]
                                    filePercents[index] = percent
                                    runningSum += percent - previous
                                    if (previous < 100 && percent == 100) doneInRun++
                                    onProgress(completed + doneInRun, (completed + runningSum / 100f) / total, bytes)
                                }
                                sendItem(worker, device, item, automaticArchive, ::report)
                                report(100, 0)
                            }
                        }
                    }
                }
            }
        }
        return selected.size == pending.size
    }

    private suspend fun sendItem(worker: CiemniaUploadWorker, device: PairedDevice, item: TransferQueueEntity,
        automaticArchive: Boolean,
        onProgress: (Int, Long) -> Unit) {
        var entry = item.copy(state = TransferState.SENDING)
        queue.putTransfer(entry)
        try {
            val (source, stamp, input) = deleteCoordinator.withTransferSource {
                val current = source(entry, automaticArchive)
                val stamp = readLocal { media.stamp(current) }
                if (stamp.size > worker.status.maxFileBytes) throw ProtocolFailure(ErrorCode.F4)
                Triple(current, stamp, readLocal { media.open(current) })
            }
            val coroutine = currentCoroutineContext()
            input.use { stream ->
                val channel = stream.channel
                val hash = readLocal { channel.sha256(stamp.size, coroutine::ensureActive) }
                if (onContentHash != null && source.item.contentHash == null && !source.item.isPrivate && source.trash == null) {
                    try { onContentHash.invoke(source.item, hash) } catch (_: SQLiteException) { }
                }
                val file = entry.declaration?.let(FileDeclaration::decode) ?: declaration(device, entry, source,
                    stamp.size, stamp.modifiedAtMs, hash)
                if (file.sha256 != hash || file.size != stamp.size || file.mtimeMs / 1000 != stamp.modifiedAtMs / 1000) {
                    throw ProtocolFailure(ErrorCode.F1)
                }
                suspend fun verifySource() = deleteCoordinator.withTransferSource {
                    val latest = source(entry, automaticArchive)
                    val current = readLocal { media.stamp(latest) }
                    val sameLocation = latest.item.volumeName == source.item.volumeName &&
                        (latest.trash?.trashedPath ?: latest.item.path) == (source.trash?.trashedPath ?: source.item.path)
                    val matchingTime = if (sameLocation) current.modifiedAtMs == stamp.modifiedAtMs
                        else current.modifiedAtMs / 1000 == stamp.modifiedAtMs / 1000
                    if (!matchingTime || current.size != stamp.size || readLocal { channel.size() } != stamp.size) {
                        throw ProtocolFailure(ErrorCode.F1)
                    }
                }
                entry = entry.copy(declaration = file.encode())
                queue.putTransfer(entry)
                var previousOffset: Long? = null
                var persistedOffset = entry.offsetBytes
                var persistedAt = SystemClock.elapsedRealtime()
                worker.upload(file,
                    read = { offset, bytes, count -> readLocal { channel.readFully(offset, ByteBuffer.wrap(bytes, 0, count)) } },
                    beforeDeclare = { verifySource() },
                    beforeCommit = {
                        verifySource()
                        entry = entry.copy(state = TransferState.VERIFYING)
                        queue.putTransfer(entry)
                    },
                    onOffset = { offset ->
                        entry = entry.copy(offsetBytes = offset)
                        val now = SystemClock.elapsedRealtime()
                        if (offset - persistedOffset >= OFFSET_PERSIST_BYTES || now - persistedAt >= OFFSET_PERSIST_MS) {
                            queue.updateTransferOffset(entry.fileId, offset)
                            persistedOffset = offset
                            persistedAt = now
                        }
                        val bytes = previousOffset?.let { (offset - it).coerceAtLeast(0) } ?: 0
                        previousOffset = offset
                        onProgress((offset.toDouble() / file.size.coerceAtLeast(1) * 100).toInt().coerceAtMost(99), bytes)
                    }, onReceipt = { receipt ->
                        try {
                            val released = deleteCoordinator.recordReceipt(queue, entry.copy(offsetBytes = file.size),
                                ReceiptEntity("${device.ciemniaId}:${receipt.fileId}", entry.mediaId, receipt.fileId,
                                    device.ciemniaId, receipt.sha256, receipt.relativePath, receipt.via, receipt.receivedAt.toEpochMilli()))
                            if (released) onTrashReleased()
                        } catch (_: SecurityException) {
                            throw ProtocolFailure(ErrorCode.A2)
                        } catch (_: ArithmeticException) {
                            throw ProtocolFailure(ErrorCode.X1)
                        }
                    })
            }
        } catch (_: AutomaticArchiveUnavailable) {
            if (entry.declaration != null) worker.cancel(UUID.fromString(entry.fileId))
            queue.putTransfer(entry.copy(state = TransferState.CANCELLED, errorCode = null, retryAtMs = null))
        } catch (failure: ProtocolFailure) {
            val retry = transferRetry(failure.code, item.errorCode, item.attemptCount, System.currentTimeMillis())
            val terminal = failure.code in fileErrors && retry.errorClass == ErrorClass.PERMANENT
            val failed = entry.copy(state = if (terminal) TransferState.FAILED else TransferState.QUEUED,
                attemptCount = retry.attempts, errorCode = failure.code.wireCode, retryAtMs = retry.retryAtMs)
            if (terminal || failure.code == ErrorCode.F2) queue.putFailedTransfer(failed) else queue.putTransfer(failed)
            if (failure.code == ErrorCode.F2 && retry.retryAtMs != null) throw FileRetryPending(retry.retryAtMs)
            if (!terminal) throw failure
        }
    }

    private suspend fun source(entry: TransferQueueEntity, automaticArchive: Boolean): TransferSource {
        val source = queue.source(entry.mediaId) ?: throw ProtocolFailure(ErrorCode.F1)
        if (source.item.isPrivate && !entry.privateApproved) throw ProtocolFailure(ErrorCode.F1)
        if (automaticArchive && source.trash?.isExpiryHeld != true && !queue.canArchiveAutomatically(entry.mediaId)) {
            throw AutomaticArchiveUnavailable()
        }
        return source
    }

    private fun declaration(device: PairedDevice, entry: TransferQueueEntity, source: TransferSource,
        size: Long, modifiedAt: Long, hash: String): FileDeclaration {
        val item = source.item
        val originalPath = source.trash?.originalPath ?: item.path
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(item.takenAt ?: modifiedAt.coerceAtLeast(0)).atZone(zone).toLocalDate()
        val album = source.album
        val (albumId, albumName) = when {
            item.isPrivate -> device.deviceId.toString() to privateAlbumName
            album != null -> album.albumId to album.name
            else -> entry.fileId to originalPath.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { rootAlbumName }
        }
        return FileDeclaration(entry.fileId, entry.batchId, hash, size,
            source.trash?.originalDisplayName ?: item.displayName, item.mimeType, modifiedAt, date.toString(), albumId, albumName)
    }

    private companion object {
        const val OFFSET_PERSIST_BYTES = 8L * 1024 * 1024
        const val OFFSET_PERSIST_MS = 3_000L
        val terminalStates = setOf(TransferState.RECEIVED, TransferState.FAILED, TransferState.CANCELLED)
        val fileErrors = setOf(ErrorCode.F1, ErrorCode.F2, ErrorCode.F3, ErrorCode.F4, ErrorCode.A2)
    }
}

private class FileRetryPending(val at: Long) : Exception()

private inline fun <T> readLocal(block: () -> T): T = try {
    block()
} catch (_: SecurityException) {
    throw ProtocolFailure(ErrorCode.A2)
} catch (_: AccessDeniedException) {
    throw ProtocolFailure(ErrorCode.A2)
} catch (_: UnsupportedOperationException) {
    throw ProtocolFailure(ErrorCode.A2)
} catch (_: IOException) {
    throw ProtocolFailure(ErrorCode.F1)
}

private fun FileChannel.sha256(size: Long, checkActive: () -> Unit): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteBuffer.allocate(128 * 1024)
    var offset = 0L
    while (offset < size) {
        checkActive()
        buffer.clear()
        buffer.limit(minOf(buffer.capacity().toLong(), size - offset).toInt())
        readFully(offset, buffer)
        offset += buffer.position()
        buffer.flip()
        digest.update(buffer)
    }
    return digest.digest().toHexString()
}

private fun FileChannel.readFully(offset: Long, buffer: ByteBuffer) {
    var position = offset
    while (buffer.hasRemaining()) {
        val count = read(buffer, position)
        if (count <= 0) throw EOFException()
        position += count
    }
}
