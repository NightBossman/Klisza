package pl.nightbosman.klisza.ciemnia

import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AccessDeniedException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.data.ReceiptEntity
import pl.nightbosman.klisza.core.data.TransferQueueEntity
import pl.nightbosman.klisza.core.data.TransferSource
import pl.nightbosman.klisza.core.files.TransferMediaReader
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.core.transfer.CiemniaAddress
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.CiemniaUploadSession
import pl.nightbosman.klisza.core.transfer.ErrorCode
import pl.nightbosman.klisza.core.transfer.FileDeclaration
import pl.nightbosman.klisza.core.transfer.PairedDevice
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

internal class CiemniaQueueSender(
    private val queue: TransferQueue,
    private val media: TransferMediaReader,
    private val deleteCoordinator: DeleteCoordinator,
    private val privateAlbumName: String,
    private val rootAlbumName: String,
) {
    private val mutex = Mutex()

    suspend fun drain(client: CiemniaClient, device: PairedDevice, addresses: List<CiemniaAddress>,
        onProgress: (Float?) -> Unit): ErrorCode? = mutex.withLock {
        try {
            withContext(Dispatchers.IO) { sendBatches(client, device, addresses, onProgress) }
            null
        } catch (failure: ProtocolFailure) {
            failure.code
        } catch (_: IOException) {
            ErrorCode.A1
        } finally {
            onProgress(null)
        }
    }

    private suspend fun sendBatches(client: CiemniaClient, device: PairedDevice, addresses: List<CiemniaAddress>,
        onProgress: (Float?) -> Unit) {
        var completedInClosedBatches = 0L
        suspend fun publishProgress() {
            val (total, completed) = queue.progress()
            onProgress((completedInClosedBatches + completed).toFloat() /
                (completedInClosedBatches + total).coerceAtLeast(1))
        }
        while (true) {
            val next = queue.nextBatch() ?: return
            if (next.ciemniaId != null && next.ciemniaId != device.ciemniaId) {
                queue.failBatch(next, ErrorCode.S2.wireCode)
                continue
            }
            val items = queue.transfers(next.batchId)
            val totalBytes = next.totalBytes ?: items.sumOf { queue.source(it.mediaId)?.item?.sizeBytes?.coerceAtLeast(0) ?: 0 }
            if (next.totalBytes == null) queue.putBatch(next.copy(totalBytes = totalBytes))
            val session = client.openBatch(device, addresses, next.batchId, items.size, totalBytes)
            val batch = next.copy(state = TransferState.SENDING, totalBytes = totalBytes, ciemniaId = device.ciemniaId)
            queue.putBatch(batch)
            val pending = items.filterNot { it.state in terminalStates }
            publishProgress()
            for (window in pending.chunked(session.status.maxParallelUploads.coerceAtMost(4))) {
                coroutineScope {
                    window.map { item -> async { sendItem(session, device, item) } }.awaitAll()
                }
                publishProgress()
            }
            session.finish(batch.batchId)
            val failed = queue.transfers(batch.batchId).any { it.state == TransferState.FAILED }
            queue.putBatch(batch.copy(state = if (failed) TransferState.FAILED else TransferState.RECEIVED,
                finishedAtMs = System.currentTimeMillis()))
            completedInClosedBatches += items.size
        }
    }

    private suspend fun sendItem(session: CiemniaUploadSession, device: PairedDevice, item: TransferQueueEntity) {
        var entry = item.copy(state = TransferState.SENDING, errorCode = null)
        queue.putTransfer(entry)
        try {
            val source = source(entry)
            val stamp = readLocal { media.stamp(source) }
            if (stamp.size > session.status.maxFileBytes) throw ProtocolFailure(ErrorCode.F4)
            val coroutine = currentCoroutineContext()
            readLocal { media.open(source) }.use { stream ->
                val channel = stream.channel
                val hash = readLocal { channel.sha256(stamp.size, coroutine::ensureActive) }
                val file = entry.declaration?.let(FileDeclaration::decode) ?: declaration(device, entry, source,
                    stamp.size, stamp.modifiedAtMs, hash)
                if (file.sha256 != hash || file.size != stamp.size || file.mtimeMs / 1000 != stamp.modifiedAtMs / 1000) {
                    throw ProtocolFailure(ErrorCode.F1)
                }
                suspend fun verifySource() {
                    val latest = source(entry)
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
                val receipt = session.upload(file,
                    read = { offset, bytes, count -> readLocal { channel.readFully(offset, ByteBuffer.wrap(bytes, 0, count)) } },
                    beforeDeclare = { verifySource() },
                    beforeCommit = {
                        verifySource()
                        entry = entry.copy(state = TransferState.VERIFYING)
                        queue.putTransfer(entry)
                    },
                    onOffset = { offset ->
                        entry = entry.copy(offsetBytes = offset)
                        queue.putTransfer(entry)
                    })
                deleteCoordinator.recordReceipt(queue, entry.copy(offsetBytes = file.size),
                    ReceiptEntity("${device.ciemniaId}:${receipt.fileId}", entry.mediaId, receipt.fileId,
                        device.ciemniaId, receipt.sha256, receipt.relativePath, receipt.via, receipt.receivedAt.toEpochMilli()))
            }
        } catch (failure: ProtocolFailure) {
            val terminal = failure.code in fileErrors
            queue.putTransfer(entry.copy(state = if (terminal) TransferState.FAILED else TransferState.QUEUED,
                attemptCount = entry.attemptCount + 1, errorCode = failure.code.wireCode))
            if (!terminal) throw failure
        }
    }

    private suspend fun source(entry: TransferQueueEntity): TransferSource {
        val source = queue.source(entry.mediaId) ?: throw ProtocolFailure(ErrorCode.F1)
        if (source.item.isPrivate && !entry.privateApproved) throw ProtocolFailure(ErrorCode.F1)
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
        val terminalStates = setOf(TransferState.RECEIVED, TransferState.FAILED, TransferState.CANCELLED)
        val fileErrors = setOf(ErrorCode.F1, ErrorCode.F3, ErrorCode.F4, ErrorCode.A2)
    }
}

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
    val buffer = ByteBuffer.allocate(64 * 1024)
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
