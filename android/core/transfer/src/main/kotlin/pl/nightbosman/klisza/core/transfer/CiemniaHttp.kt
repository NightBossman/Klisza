package pl.nightbosman.klisza.core.transfer

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

const val PROTOCOL_VERSION = 1
private const val MAX_HEADER_BYTES = 16 * 1024
private const val MAX_JSON_BYTES = 1024 * 1024

class ProtocolFailure(val code: ErrorCode = ErrorCode.X1) : Exception()

internal enum class CiemniaRequest(val method: String, val path: String, val status: Int = 200) {
    HELLO("GET", "/v1/hello"),
    STATUS("GET", "/v1/status"),
    PING("GET", "/v1/ping"),
    THROUGHPUT("POST", "/v1/diagnostics/throughput"),
    RECEIPTS("POST", "/v1/receipts/query"),
    RENAME_ALBUM("POST", "/v1/albums"),
    PAIR("POST", "/v1/pairing"),
    FORGET("DELETE", "/v1/pairing", 204),
    OPEN_BATCH("POST", "/v1/batches", 201),
    DECLARE("POST", "/v1/files"),
    CHUNK("PUT", "/v1/files"),
    COMMIT("POST", "/v1/files"),
    CANCEL_FILE("DELETE", "/v1/files", 204),
    FINISH("POST", "/v1/batches"),
}

internal data class ChunkReply(val offset: Long, val conflict: Boolean)

internal class CiemniaHttp(input: InputStream, output: OutputStream, private val host: String,
    private val setReadTimeout: (Int) -> Unit = {}) {
    private val input = BufferedInputStream(input)
    // Coalesce request headers with the body so JSON calls do not split across TLS records.
    private val output = BufferedOutputStream(output, 64 * 1024)
    private var keepAlive = true
    val isReusable: Boolean get() = keepAlive

    fun send(
        request: CiemniaRequest,
        credentials: DeviceCredentials? = null,
        body: ByteArray? = null,
        path: String = request.path,
    ): ByteArray = exchange(request, credentials, path, body?.size, "application/json") {
        if (body != null) it.write(body)
    }.second

    fun sendChunk(credentials: DeviceCredentials, path: String, buffer: ByteArray, size: Int): ChunkReply {
        val (status, body) = exchange(CiemniaRequest.CHUNK, credentials, path, size, "application/octet-stream") {
            it.write(buffer, 0, size)
        }
        return ChunkReply(readOffset(body), status == 409)
    }

    fun sendThroughput(credentials: DeviceCredentials, size: Int, write: (OutputStream) -> Unit): ByteArray =
        exchange(CiemniaRequest.THROUGHPUT, credentials, CiemniaRequest.THROUGHPUT.path,
            size, "application/octet-stream", write).second

    private fun exchange(request: CiemniaRequest, credentials: DeviceCredentials?, path: String,
        length: Int?, contentType: String, writeBody: (OutputStream) -> Unit): Pair<Int, ByteArray> {
        if (!keepAlive) throw ProtocolFailure(ErrorCode.N5)
        check((credentials == null) == (request == CiemniaRequest.HELLO || request == CiemniaRequest.PAIR))
        setReadTimeout(if (request == CiemniaRequest.COMMIT || request == CiemniaRequest.DECLARE) 120_000 else 30_000)
        val headers = buildString {
            append("${request.method} $path HTTP/1.1\r\nHost: $host\r\n")
            append("Ciemnia-Protocol: $PROTOCOL_VERSION\r\n")
            if (credentials != null) {
                append("Authorization: Bearer ${credentials.deviceToken}\r\n")
                append("Klisza-Device: ${credentials.deviceId}\r\n")
            }
            if (length != null) {
                append("Content-Type: $contentType\r\nContent-Length: $length\r\n")
            }
            append("\r\n")
        }
        output.write(headers.toByteArray(Charsets.US_ASCII))
        writeBody(output)
        output.flush()
        return readResponse(request)
    }

    private fun readResponse(request: CiemniaRequest): Pair<Int, ByteArray> {
        val headerBudget = LineBudget(input, MAX_HEADER_BYTES)
        val statusLine = headerBudget.readLine().split(' ', limit = 3)
        val status = statusLine.getOrNull(1)?.toIntOrNull()
        if (statusLine.first() != "HTTP/1.1" || status == null || status !in 200..599) {
            throw ProtocolFailure()
        }
        val headers = readHeaders(headerBudget)
        if (status == 426 || headers["ciemnia-protocol"] != listOf(PROTOCOL_VERSION.toString())) {
            throw ProtocolFailure(ErrorCode.S3)
        }
        keepAlive = headers["connection"].orEmpty().flatMap { it.split(',') }
            .none { it.trim().equals("close", ignoreCase = true) }
        if (status == 204 && request.status == 204) return status to ByteArray(0)
        val body = readBody(headers)
        if (status in 400..599) {
            if (status == 409 && request == CiemniaRequest.CHUNK) return status to body
            val context = when (request) {
                CiemniaRequest.PAIR -> ErrorContext.PAIRING
                CiemniaRequest.RENAME_ALBUM -> ErrorContext.RENAME_ALBUM
                else -> ErrorContext.REQUEST
            }
            val failure = mapHttpFailure(status, readWireErrorCode(body), context, null)
            throw ProtocolFailure((failure as HttpFailure.Error).code)
        }
        if (status != request.status) throw ProtocolFailure()
        return status to body
    }

    private fun readBody(headers: Map<String, List<String>>): ByteArray {
        val transferEncoding = headers["transfer-encoding"]
        val contentLength = headers["content-length"]
        if (transferEncoding != null) {
            if (contentLength != null || !transferEncoding.singleOrNull().equals("chunked", ignoreCase = true)) {
                throw ProtocolFailure()
            }
            return readChunks()
        }
        val length = contentLength?.singleOrNull()?.toIntOrNull()
        if (length == null || length !in 0..MAX_JSON_BYTES) throw ProtocolFailure()
        return readExactly(length)
    }

    private fun readChunks(): ByteArray {
        val body = java.io.ByteArrayOutputStream()
        val framingBudget = LineBudget(input, MAX_HEADER_BYTES)
        while (true) {
            val length = framingBudget.readLine().substringBefore(';').toIntOrNull(16)
            if (length == null || length !in 0..(MAX_JSON_BYTES - body.size())) throw ProtocolFailure()
            if (length == 0) {
                readHeaders(framingBudget)
                return body.toByteArray()
            }
            body.write(readExactly(length))
            if (framingBudget.readLine().isNotEmpty()) throw ProtocolFailure()
        }
    }

    private fun readExactly(length: Int): ByteArray {
        val bytes = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(bytes, offset, length - offset)
            if (read < 0) throw EOFException()
            offset += read
        }
        return bytes
    }

    private fun readHeaders(budget: LineBudget): Map<String, List<String>> {
        val headers = mutableMapOf<String, MutableList<String>>()
        while (true) {
            val line = budget.readLine()
            if (line.isEmpty()) return headers
            val separator = line.indexOf(':')
            if (separator <= 0) throw ProtocolFailure()
            val name = line.substring(0, separator).lowercase()
            headers.getOrPut(name, ::mutableListOf).add(line.substring(separator + 1).trim())
        }
    }
}

private class LineBudget(private val input: InputStream, private var remaining: Int) {
    fun readLine(): String {
        val line = StringBuilder()
        while (true) {
            when (val byte = readByte()) {
                13 -> {
                    if (readByte() != 10) throw ProtocolFailure()
                    return line.toString()
                }
                10 -> throw ProtocolFailure()
                else -> line.append(byte.toChar())
            }
        }
    }

    private fun readByte(): Int {
        if (remaining-- <= 0) throw ProtocolFailure()
        val byte = input.read()
        if (byte < 0) throw EOFException()
        return byte
    }
}
