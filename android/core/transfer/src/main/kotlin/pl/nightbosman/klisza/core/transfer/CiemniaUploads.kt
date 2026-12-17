package pl.nightbosman.klisza.core.transfer

import java.net.Socket
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import pl.nightbosman.klisza.core.model.ReceiptVia

data class FileDeclaration(
    val fileId: String,
    val batchId: String,
    val sha256: String,
    val size: Long,
    val fileName: String,
    val mimeType: String,
    val mtimeMs: Long,
    val takenLocalDate: String,
    val albumId: String,
    val albumName: String,
) {
    fun encode(): String = buildJsonObject {
        put("fileId", fileId)
        put("batchId", batchId)
        put("sha256", sha256)
        put("size", size)
        put("fileName", fileName)
        put("mimeType", mimeType)
        put("mtimeMs", mtimeMs)
        put("takenLocalDate", takenLocalDate)
        putJsonObject("album") {
            put("albumId", albumId)
            put("name", albumName)
        }
    }.toString()

    companion object {
        fun decode(payload: String): FileDeclaration {
            val json = readObject(payload.encodeToByteArray()) ?: throw ProtocolFailure()
            val album = json["album"] as? JsonObject ?: throw ProtocolFailure()
            return FileDeclaration(json.requiredText("fileId"), json.requiredText("batchId"),
                json.requiredText("sha256"), json.required("size", JsonPrimitive::longOrNull),
                json.requiredText("fileName"), json.requiredText("mimeType"),
                json.required("mtimeMs", JsonPrimitive::longOrNull), json.requiredText("takenLocalDate"),
                album.requiredText("albumId"), album.requiredText("name"))
        }
    }
}

data class Receipt(val fileId: String, val sha256: String, val relativePath: String,
    val receivedAt: Instant, val via: ReceiptVia)

internal fun batchRequest(id: String, itemCount: Int, totalBytes: Long, videoCount: Int? = null,
    deviceName: String? = null): ByteArray = buildJsonObject {
    put("batchId", id)
    put("itemCount", itemCount)
    put("totalBytes", totalBytes)
    if (videoCount != null) put("videoCount", videoCount)
    if (!deviceName.isNullOrBlank()) put("deviceName", deviceName)
}.toString().encodeToByteArray()

internal fun readOffset(body: ByteArray): Long = (readObject(body) ?: throw ProtocolFailure()).uploadOffset()

private fun JsonObject.uploadOffset(): Long = required("offset") { it.longOrNull?.takeIf { offset -> offset >= 0 } }

private const val MAX_UPLOAD_CHUNK_BYTES = 4L * 1024 * 1024

class CiemniaUploadSession internal constructor(
    private val transport: PinnedCiemniaTransport,
    private val address: CiemniaAddress,
    private val newSocket: () -> Socket,
    private val credentials: DeviceCredentials,
    val status: CiemniaStatus,
) {
    suspend fun upload(file: FileDeclaration, read: (Long, ByteArray, Int) -> Unit,
        beforeDeclare: suspend () -> Unit, beforeCommit: suspend () -> Unit, onOffset: suspend (Long) -> Unit,
        onReceipt: suspend (Receipt) -> Unit) =
        transport.exchange(address, newSocket) { http, _ ->
            val receipt = uploadFile(http, credentials, status.chunkMaxBytes, file, read, beforeDeclare, beforeCommit, onOffset)
            withContext(NonCancellable) { onReceipt(receipt) }
        }

    suspend fun <T> withWorker(block: suspend (CiemniaUploadWorker) -> T): T =
        transport.withChannel(address, newSocket) { channel ->
            block(CiemniaUploadWorker(channel, credentials, status))
        }

    suspend fun finish(batchId: String) {
        transport.exchange(address, newSocket) { http, _ ->
            http.send(CiemniaRequest.FINISH, credentials, path = "/v1/batches/$batchId/finish")
        }
    }

    suspend fun cancel(fileId: UUID) {
        transport.exchange(address, newSocket) { http, _ ->
            http.send(CiemniaRequest.CANCEL_FILE, credentials, path = "/v1/files/$fileId")
        }
    }
}

class CiemniaUploadWorker internal constructor(
    private val channel: CiemniaChannel,
    private val credentials: DeviceCredentials,
    val status: CiemniaStatus,
) {
    private var buffer: ByteArray? = null

    private fun bufferFor(size: Int): ByteArray {
        val existing = buffer
        if (existing != null && existing.size >= size) return existing
        return ByteArray(size).also { buffer = it }
    }

    suspend fun upload(
        file: FileDeclaration,
        read: (Long, ByteArray, Int) -> Unit,
        beforeDeclare: suspend () -> Unit,
        beforeCommit: suspend () -> Unit,
        onOffset: suspend (Long) -> Unit,
        onReceipt: suspend (Receipt) -> Unit,
    ) {
        var declared = false
        val receipt = channel.exchange(retryIfReused = { !declared }) { http ->
            declared = false
            uploadFile(
                http, credentials, status.chunkMaxBytes, file, read,
                beforeDeclare, beforeCommit, onOffset,
                onDeclared = { declared = true },
                bufferFor = ::bufferFor,
            )
        }
        withContext(NonCancellable) { onReceipt(receipt) }
    }

    suspend fun cancel(fileId: UUID) {
        var sent = false
        channel.exchange(retryIfReused = { !sent }) { http ->
            http.send(CiemniaRequest.CANCEL_FILE, credentials, path = "/v1/files/$fileId")
            sent = true
        }
    }
}

internal suspend fun uploadFile(http: CiemniaHttp, credentials: DeviceCredentials, chunkMaxBytes: Long,
    file: FileDeclaration, read: (Long, ByteArray, Int) -> Unit, beforeDeclare: suspend () -> Unit,
    beforeCommit: suspend () -> Unit, onOffset: suspend (Long) -> Unit,
    onDeclared: () -> Unit = {}, bufferFor: (Int) -> ByteArray = ::ByteArray): Receipt {
    beforeDeclare()
    val reply = http.send(CiemniaRequest.DECLARE, credentials, file.encode().encodeToByteArray())
    onDeclared()
    val declared = readObject(reply) ?: throw ProtocolFailure()
    return when (declared.requiredText("action")) {
        "ALREADY_RECEIVED", "COPIED_ON_PC" -> declared.receiptFor(file)
        "UPLOAD" -> {
            val path = "/v1/files/${file.fileId}"
            uploadChunks(http, credentials, path, file.size, chunkMaxBytes, declared.uploadOffset(), read, onOffset, bufferFor)
            beforeCommit()
            val committed = http.send(CiemniaRequest.COMMIT, credentials, path = "$path/commit")
            (readObject(committed) ?: throw ProtocolFailure()).receiptFor(file)
        }
        else -> throw ProtocolFailure()
    }
}

private suspend fun uploadChunks(http: CiemniaHttp, credentials: DeviceCredentials, path: String, size: Long,
    chunkMaxBytes: Long, start: Long, read: (Long, ByteArray, Int) -> Unit, onOffset: suspend (Long) -> Unit,
    bufferFor: (Int) -> ByteArray) {
    if (start !in 0..size) throw ProtocolFailure()
    var offset = start
    onOffset(offset)
    val chunkSize = minOf(chunkMaxBytes, MAX_UPLOAD_CHUNK_BYTES, size).toInt()
    val buffer = bufferFor(chunkSize)
    var conflicts = 0
    while (offset < size) {
        currentCoroutineContext().ensureActive()
        val count = minOf(chunkSize.toLong(), size - offset).toInt()
        read(offset, buffer, count)
        val reply = http.sendChunk(credentials, "$path/content?offset=$offset", buffer, count)
        conflicts = if (reply.conflict) conflicts + 1 else 0
        if (reply.offset !in 0..size || conflicts > 3 || (!reply.conflict && reply.offset != offset + count)) {
            throw ProtocolFailure()
        }
        offset = reply.offset
        onOffset(offset)
    }
}

private fun JsonObject.receiptFor(file: FileDeclaration): Receipt {
    val receipt = get("receipt") as? JsonObject ?: throw ProtocolFailure()
    val fileId = receipt.requiredText("fileId")
    val sha256 = receipt.requiredText("sha256")
    val path = receipt.requiredText("relativePath")
    if (fileId != file.fileId || sha256 != file.sha256 || '\\' in path || ':' in path ||
        path.split('/').any { it.isEmpty() || it == "." || it == ".." }) throw ProtocolFailure(ErrorCode.F2)
    val via = receipt.requiredText("via")
    val method = ReceiptVia.entries.firstOrNull { it.name == via } ?: throw ProtocolFailure()
    val date = try {
        Instant.parse(receipt.requiredText("receivedAt"))
    } catch (_: DateTimeParseException) {
        throw ProtocolFailure()
    }
    return Receipt(fileId, sha256, path, date, method)
}
