package pl.nightbosman.klisza.core.transfer

import java.io.ByteArrayInputStream
import java.io.OutputStream
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class DiagnosticsTest {
    @Test
    fun throughputUsesTheAuthenticatedBinaryEndpointAndValidatesTheReply() {
        val response = """{"bytes":10485760,"millis":250}"""
        val headers = "HTTP/1.1 200 OK\r\nCiemnia-Protocol: $PROTOCOL_VERSION\r\nContent-Length: ${response.length}\r\n\r\n"
        var request: String? = null
        var payloadBytes = 0
        val output = object : OutputStream() {
            override fun write(value: Int) = error("Expected buffered writes")
            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                if (request == null) request = String(buffer, offset, length, Charsets.US_ASCII)
                else {
                    assertEquals(64 * 1024, length)
                    payloadBytes += length
                }
            }
        }
        val device = DeviceCredentials(UUID.randomUUID(), testToken(32))
        val http = CiemniaHttp(ByteArrayInputStream((headers + response).encodeToByteArray()), output, "ciemnia.local")

        assertEquals(41_943_040L, http.measureThroughput(device))
        assertEquals(DIAGNOSTIC_BYTES, payloadBytes)
        val sent = requireNotNull(request)
        assertTrue(sent.startsWith("POST /v1/diagnostics/throughput HTTP/1.1\r\n"))
        assertTrue(sent.contains("Authorization: Bearer ${device.deviceToken}\r\n"))
        assertTrue(sent.contains("Content-Type: application/octet-stream\r\nContent-Length: $DIAGNOSTIC_BYTES\r\n"))
        assertEquals(DIAGNOSTIC_BYTES.toLong() * 100, readThroughput(
            """{"bytes":10485760,"millis":0}""".encodeToByteArray(), localMillis = 10))
        assertThrows(ProtocolFailure::class.java) {
            readThroughput("""{"bytes":1024,"millis":250}""".encodeToByteArray(), localMillis = 250)
        }
    }

    @Test
    fun mismatchedNetworkPrerequisitesStopBeforeDiscovery() = kotlinx.coroutines.runBlocking {
        val code = requireNotNull(PairingCode.parse(testPairingCode()))
        val device = PairedDevice(code.fingerprint, code.name, "0.10.0", CiemniaAddresses(),
            DeviceCredentials(UUID.randomUUID(), testToken(32)))
        val checks = mutableListOf<DiagnosticCheck>()
        val target = diagnoseCiemnia(CiemniaNetwork.Route(null, false, true, false), device,
            discover = { error("Discovery requires Wi-Fi") }, report = checks::add)
        assertNull(target)
        assertEquals(listOf(DiagnosticCheck(DiagnosticStep.WIFI, ErrorCode.N1)), checks)
    }
}
