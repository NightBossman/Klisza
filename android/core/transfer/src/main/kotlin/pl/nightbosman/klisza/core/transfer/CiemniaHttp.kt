package pl.nightbosman.klisza.core.transfer

import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

internal const val PROTOCOL_VERSION = 1
private const val MAX_HEADER_BYTES = 16 * 1024
private const val MAX_JSON_BYTES = 1024 * 1024

internal class ProtocolFailure(val code: ErrorCode = ErrorCode.X1) : Exception()

internal enum class CiemniaRequest(val path: String) {
    HELLO("/v1/hello"),
    STATUS("/v1/status"),
}

internal class CiemniaHttp(input: InputStream, private val output: OutputStream, private val host: String) {
    private val input = BufferedInputStream(input)
    private var keepAlive = true

    fun get(request: CiemniaRequest, credentials: DeviceCredentials? = null): ByteArray {
        if (!keepAlive) throw ProtocolFailure(ErrorCode.N5)
        check((credentials == null) == (request == CiemniaRequest.HELLO))
        val headers = buildString {
            append("GET ${request.path} HTTP/1.1\r\nHost: $host\r\n")
            append("Ciemnia-Protocol: $PROTOCOL_VERSION\r\n")
            if (credentials != null) {
                append("Authorization: Bearer ${credentials.deviceToken}\r\n")
                append("Klisza-Device: ${credentials.deviceId}\r\n")
            }
            append("\r\n")
        }
        output.write(headers.toByteArray(Charsets.US_ASCII))
        output.flush()
        return readResponse()
    }

    private fun readResponse(): ByteArray {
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
        val body = readBody(headers)
        if (status in 400..599) {
            val failure = mapHttpFailure(status, readWireErrorCode(body), ErrorContext.REQUEST, null)
            throw ProtocolFailure((failure as HttpFailure.Error).code)
        }
        if (status != 200) throw ProtocolFailure()
        return body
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
