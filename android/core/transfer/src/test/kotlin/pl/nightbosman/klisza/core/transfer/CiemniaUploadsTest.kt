package pl.nightbosman.klisza.core.transfer

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.model.ReceiptVia

class CiemniaUploadsTest {
    private val credentials = DeviceCredentials(UUID.randomUUID(), "A".repeat(43))
    private val file = FileDeclaration(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
        "a".repeat(64), 8, "demo.png", "image/png", 123, "2026-11-30", UUID.randomUUID().toString(), "Demo")

    @Test fun batchCarriesOptionalVideoCountAndDeviceNameOnlyWhenKnown() {
        assertEquals("""{"batchId":"b","itemCount":3,"totalBytes":9}""", batchRequest("b", 3, 9).decodeToString())
        assertEquals("""{"batchId":"b","itemCount":3,"totalBytes":9,"videoCount":1,"deviceName":"POCO X3 Pro"}""",
            batchRequest("b", 3, 9, 1, "POCO X3 Pro").decodeToString())
        assertEquals("""{"batchId":"b","itemCount":3,"totalBytes":9,"videoCount":0}""",
            batchRequest("b", 3, 9, 0, " ").decodeToString())
    }

    @Test fun resumesAfterInterruptionAndUsesTheOffsetFromAConflict() = runBlocking {
        val sent = ByteArrayOutputStream()
        val offsets = mutableListOf<Long>()
        val checks = mutableListOf<String>()
        val contents = "abcdefgh".encodeToByteArray()
        suspend fun upload(responses: String): Receipt = uploadFile(
            CiemniaHttp(responses.byteInputStream(), sent, "localhost"), credentials, 4, file,
            { offset, buffer, count -> contents.copyInto(buffer, 0, offset.toInt(), offset.toInt() + count) },
            { checks += "declare" }, { checks += "commit" }, { offsets += it })
        try {
            upload(uploadAt(0))
            fail("A missing PUT response must interrupt the upload")
        } catch (_: EOFException) {
            assertEquals(listOf(0L), offsets)
            assertEquals(listOf("declare"), checks)
        }
        assertTrue(sent.toString(Charsets.UTF_8).endsWith("abcd"))
        sent.reset()
        val receipt = upload(uploadAt(2) + response("""{"offset":4}""", 409) +
            response("""{"offset":8}""") + response(receiptBody()))
        assertEquals(ReceiptVia.UPLOAD, receipt.via)
        assertEquals(listOf(0L, 2L, 4L, 8L), offsets)
        assertEquals(listOf("declare", "declare", "commit"), checks)
        val http = sent.toString(Charsets.UTF_8)
        assertTrue(http.contains("offset=2 HTTP/1.1"))
        assertTrue(http.contains("offset=4 HTTP/1.1"))
        assertTrue(http.contains("application/octet-stream\r\nContent-Length: 4\r\n\r\nefgh"))
        assertEquals(file, FileDeclaration.decode(file.encode()))
    }

    @Test fun rejectsAReceiptForAnotherFileBeforeReportingSuccess() = runBlocking {
        val http = CiemniaHttp(response(receiptBody(",\"action\":\"ALREADY_RECEIVED\"", UUID.randomUUID().toString()))
            .byteInputStream(), ByteArrayOutputStream(), "localhost")
        try {
            uploadFile(http, credentials, 4, file, { _, _, _ -> fail("No bytes should be read") },
                {}, { fail("No commit should be sent") }, {})
            fail("A receipt for another file is invalid")
        } catch (failure: ProtocolFailure) {
            assertEquals(ErrorCode.F2, failure.code)
        }
    }

    @Test fun coalescesJsonWritesUsesFourMiBChunksAndReusesBuffer() = runBlocking {
        var writes = 0
        val counting = object : java.io.OutputStream() {
            override fun write(b: Int) { writes++ }
            override fun write(b: ByteArray, off: Int, len: Int) { writes++ }
        }
        val closeResponse = "HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\nConnection: close\r\nContent-Length: 2\r\n\r\n{}"
        val http = CiemniaHttp(closeResponse.byteInputStream(), counting, "localhost")
        assertTrue(http.isReusable)
        http.send(CiemniaRequest.DECLARE, credentials, file.encode().encodeToByteArray())
        assertEquals(1, writes)
        assertFalse(http.isReusable)

        val fiveMiB = 5L * 1024 * 1024
        val fourMiB = 4L * 1024 * 1024
        val largeFile = file.copy(size = fiveMiB)
        val responses = uploadAt(0) + response("""{"offset":$fourMiB}""") +
            response("""{"offset":$fiveMiB}""") + response(receiptBody())
        val sink = java.io.OutputStream.nullOutputStream()
        val offsets = mutableListOf<Long>()
        var shared: ByteArray? = null
        var allocations = 0
        val provider: (Int) -> ByteArray = { size ->
            shared?.takeIf { it.size >= size } ?: ByteArray(size).also {
                shared = it
                allocations++
            }
        }
        uploadFile(
            CiemniaHttp(responses.byteInputStream(), sink, "localhost"),
            credentials, 8L * 1024 * 1024, largeFile, { _, _, _ -> },
            {}, {}, { offsets += it }, bufferFor = provider,
        )
        assertEquals(listOf(0L, fourMiB, fiveMiB), offsets)
        assertEquals(fourMiB.toInt(), shared?.size)
        val smallResponses = uploadAt(0) + response("""{"offset":8}""") + response(receiptBody())
        uploadFile(
            CiemniaHttp(smallResponses.byteInputStream(), sink, "localhost"),
            credentials, 8L * 1024 * 1024, file, { _, _, _ -> },
            {}, {}, {}, bufferFor = provider,
        )
        assertEquals(1, allocations)
    }

    private fun uploadAt(offset: Long) = response("""{"action":"UPLOAD","offset":$offset}""")

    private fun receiptBody(action: String = "", fileId: String = file.fileId): String =
        """{"receipt":{"fileId":"$fileId","sha256":"${file.sha256}","relativePath":"Demo/demo.png",
            "receivedAt":"2026-11-30T08:00:00.000Z","via":"UPLOAD"}$action}"""

    private fun response(body: String, status: Int = 200): String =
        "HTTP/1.1 $status Response\r\nCiemnia-Protocol: 1\r\nContent-Length: ${body.encodeToByteArray().size}\r\n\r\n$body"
}
