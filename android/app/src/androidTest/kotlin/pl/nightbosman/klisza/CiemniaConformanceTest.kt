package pl.nightbosman.klisza

import android.content.ContextWrapper
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import pl.nightbosman.klisza.core.model.ReceiptVia
import pl.nightbosman.klisza.core.transfer.*

class CiemniaConformanceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val arguments = InstrumentationRegistry.getArguments()
    private val client = CiemniaClient(instrumentation.targetContext)
    private val photograph by lazy { instrumentation.context.assets.open("large.jpg").use { it.readBytes() } }
    private val largePhotograph by lazy { photograph.copyOf(4 * 1024 * 1024 + 73) }
    private val album = id(1)
    private val secondAlbum = id(2)

    @Test(timeout = 60_000)
    fun runScenario() = runBlocking {
        val scenario = arguments.getString("t7Scenario")
        assumeTrue("Run with the mock-ciemnia Android conformance driver", scenario != null)
        assertTrue("The emulator needs unmetered Wi-Fi", client.hasUnmeteredWifi())
        val uri = arguments.getString("t7Pairing")?.let { Base64.getUrlDecoder().decode(it).decodeToString() }
        val cache = File(instrumentation.targetContext.cacheDir, "t7-${UUID.fromString(arguments.getString("t7Fixture"))}")
        val store = PairingStore(object : ContextWrapper(instrumentation.targetContext) {
            override fun getNoBackupFilesDir(): File = cache
        })
        if (scenario == "resume") {
            val device = requireNotNull(store.read())
            val port = requireNotNull(arguments.getString("t7Port")).toInt()
            val address = requireNotNull(CiemniaAddress.parse("10.0.2.2:$port"))
            try {
                resume(requireNotNull(store.rememberAddress(device.deviceId, address)))
            } finally {
                store.forget(device.deviceId)
            }
        } else {
            runScenario(requireNotNull(scenario), requireNotNull(uri), store)
        }
        report("t7Complete", requireNotNull(scenario))
    }

    private suspend fun runScenario(scenario: String, uri: String, store: PairingStore) {
        val pairingError = when (scenario) {
            "incompatible_protocol_version" -> ErrorCode.S3
            "mismatched_certificate" -> ErrorCode.S1
            "expired_pairing_code" -> ErrorCode.S4
            else -> null
        }
        val result = client.pair(requireNotNull(PairingCode.parse(uri)), "Klisza T7", BuildConfig.VERSION_NAME)
        if (pairingError != null) {
            assertEquals(pairingError, (result as? PairingResult.Failed)?.code)
            return
        }
        assertTrue("Pairing failed: ${(result as? PairingResult.Failed)?.code}", result is PairingResult.Paired)
        val device = (result as PairingResult.Paired).device
        when (scenario) {
            "full_batch_upload" -> fullBatch(device)
            "resume_after_interruption", "resume_after_ciemnia_restart" -> {
                reject(device, declaration(3, largePhotograph), largePhotograph, ErrorCode.N5)
                if (scenario == "resume_after_interruption") resume(device) else store.save(device)
            }
            "mismatched_hash" -> {
                val file = declaration(3, photograph).copy(sha256 = "0".repeat(64))
                reject(device, file, photograph, ErrorCode.F2)
                assertFalse(client.checkPresence(device, emptyList(), sha256(photograph)))
            }
            "rejected_type_including_renamed_executable" -> {
                val bytes = Base64.getUrlDecoder().decode(requireNotNull(arguments.getString("t7Executable")))
                val file = declaration(3, bytes)
                reject(device, file.copy(fileName = "fixture.exe", mimeType = "application/octet-stream"), bytes, ErrorCode.F3)
                reject(device, declaration(4, bytes), bytes, ErrorCode.F3)
            }
            "oversized_file" -> {
                val connection = client.connect(device, emptyList()) as CiemniaConnection.Connected
                val limit = requireNotNull(connection.status).maxFileBytes
                reject(device, declaration(3, photograph).copy(size = limit + 1), photograph, ErrorCode.F4)
            }
            "insufficient_space" -> reject(device, declaration(3, photograph), photograph, ErrorCode.C2)
            "deduplication_in_same_folder" -> {
                val first = send(device, declaration(3, photograph), photograph, ReceiptVia.UPLOAD)
                val duplicate = send(device, declaration(4, photograph), photograph, ReceiptVia.DEDUP)
                assertEquals(first.relativePath, duplicate.relativePath)
            }
            "local_copy_from_another_folder" -> {
                send(device, declaration(3, photograph), photograph, ReceiptVia.UPLOAD)
                val file = declaration(4, photograph).copy(albumId = secondAlbum, albumName = "Drugi")
                assertEquals("Drugi/${file.fileName}", send(device, file, photograph, ReceiptVia.COPY).relativePath)
            }
            "album_folder_rename_and_conflict" -> renameAlbum(device)
            "receiving_disabled_during_transfer" -> pauseReceiving(device)
            else -> error("Unknown T7 scenario")
        }
    }

    private suspend fun fullBatch(device: PairedDevice) {
        val first = declaration(3, photograph).copy(fileName = "łąka.jpg")
        val second = declaration(4, largePhotograph).copy(batchId = first.batchId)
        val session = client.openBatch(device, emptyList(), first.batchId, 2, first.size + second.size)
        for ((file, bytes) in listOf(first to photograph, second to largePhotograph)) {
            val offsets = mutableListOf<Long>()
            assertReceipt(file, upload(session, file, bytes, offsets), ReceiptVia.UPLOAD)
            assertEquals(0L, offsets.first())
            assertEquals(file.size, offsets.last())
            if (file == second) assertTrue(offsets.size > 2)
            assertTrue(client.checkPresence(device, emptyList(), file.sha256))
        }
        session.finish(first.batchId)
    }

    private suspend fun renameAlbum(device: PairedDevice) {
        val file = declaration(3, photograph)
        send(device, file, photograph, ReceiptVia.UPLOAD)
        send(device, declaration(4, photograph).copy(albumId = secondAlbum, albumName = "Drugi"), photograph, ReceiptVia.COPY)
        assertTrue(client.renameAlbum(device, emptyList(), UUID.fromString(album), "Nowy"))
        expectFailure(ErrorCode.C5) { client.renameAlbum(device, emptyList(), UUID.fromString(album), "Drugi") }
        assertTrue(client.checkPresence(device, emptyList(), file.sha256))
    }

    private suspend fun pauseReceiving(device: PairedDevice) {
        val file = declaration(3, largePhotograph)
        val session = client.openBatch(device, emptyList(), file.batchId, 1, file.size)
        val offsets = mutableListOf<Long>()
        expectFailure(ErrorCode.C1) {
            upload(session, file, largePhotograph, offsets) { report("t7Pause", "beforeCommit") }
        }
        assertEquals(file.size, offsets.last())
    }

    private suspend fun resume(device: PairedDevice) {
        val file = declaration(3, largePhotograph)
        val session = client.openBatch(device, emptyList(), file.batchId, 1, file.size)
        val offsets = mutableListOf<Long>()
        assertReceipt(file, upload(session, file, largePhotograph, offsets), ReceiptVia.UPLOAD)
        assertEquals(73L, offsets.first())
        assertEquals(file.size, offsets.last())
        session.finish(file.batchId)
        assertTrue(client.checkPresence(device, emptyList(), file.sha256))
    }

    private suspend fun send(device: PairedDevice, file: FileDeclaration, bytes: ByteArray, via: ReceiptVia): Receipt {
        val session = client.openBatch(device, emptyList(), file.batchId, 1, file.size)
        val receipt = upload(session, file, bytes)
        assertReceipt(file, receipt, via)
        session.finish(file.batchId)
        assertTrue(client.checkPresence(device, emptyList(), file.sha256))
        return receipt
    }

    private suspend fun reject(device: PairedDevice, file: FileDeclaration, bytes: ByteArray, code: ErrorCode) {
        val session = client.openBatch(device, emptyList(), file.batchId, 1, file.size)
        expectFailure(code) { upload(session, file, bytes) }
        assertFalse(client.checkPresence(device, emptyList(), file.sha256))
    }

    private suspend fun upload(session: CiemniaUploadSession, file: FileDeclaration, bytes: ByteArray,
        offsets: MutableList<Long> = mutableListOf(), beforeCommit: suspend () -> Unit = {}): Receipt {
        var receipt: Receipt? = null
        session.upload(file, { offset, buffer, count ->
            bytes.copyInto(buffer, 0, offset.toInt(), offset.toInt() + count)
        }, beforeDeclare = {}, beforeCommit = beforeCommit, onOffset = { offsets.add(it) }, onReceipt = { receipt = it })
        return requireNotNull(receipt)
    }

    private suspend fun expectFailure(expected: ErrorCode, action: suspend () -> Unit) {
        try {
            action()
            fail("Expected $expected from Ciemnia")
        } catch (failure: ProtocolFailure) {
            assertEquals(expected, failure.code)
        }
    }

    private fun assertReceipt(file: FileDeclaration, receipt: Receipt, via: ReceiptVia) {
        assertEquals(file.fileId, receipt.fileId)
        assertEquals(file.sha256, receipt.sha256)
        assertEquals(via, receipt.via)
        assertTrue(receipt.relativePath.startsWith("${file.albumName}/"))
    }

    private fun declaration(number: Long, bytes: ByteArray) = FileDeclaration(id(number), id(number + 10), sha256(bytes),
        bytes.size.toLong(), "zdjęcie.jpg", "image/jpeg", 1_767_225_600_000, "2026-01-01", album, "Pierwszy")

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }

    private fun id(number: Long): String = UUID(0x4000, Long.MIN_VALUE + number).toString()

    private fun report(key: String, value: String) = instrumentation.sendStatus(2, Bundle().apply { putString(key, value) })
}
