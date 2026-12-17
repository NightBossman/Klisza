package pl.nightbosman.klisza.core.transfer

import java.io.File
import java.net.InetAddress
import java.net.Inet4Address
import java.net.Socket
import java.net.SocketException
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PinnedCiemniaTransportTest {
    @Test fun recoveryOnlyUsesPresentReceiptsAndChecksEveryHash() {
        val match = "a".repeat(64)
        val missing = "b".repeat(64)
        val requested = setOf(match, missing)
        assertEquals("""{"sha256":["$match","$missing"],"checkPresence":true}""",
            presenceRequest(requested.toList()).decodeToString())
        val body = """{"items":[{"sha256":"$missing","known":true,"relativePaths":["Old.png"],"present":false},
            {"sha256":"$match","known":true,"relativePaths":["Demo/New.png"],"present":true}]}""".encodeToByteArray()
        assertEquals(mapOf(match to "Demo/New.png"), readPresentReceiptPaths(body, requested))
        assertTrue(runCatching { readPresentReceiptPaths(body, setOf(match)) }.exceptionOrNull() is ProtocolFailure)
    }

    @Test fun renameUsesExistingProtocolAndMapsConflict() {
        assertEquals("""{"newName":"Album"}""", renameAlbumRequest("Album").decodeToString())
        assertTrue(readAlbumRenamed("""{"renamed":true,"relativeFolder":"Album"}""".encodeToByteArray()))
        assertEquals(false, readAlbumRenamed("""{"renamed":false,"reason":"NOT_MAPPED"}""".encodeToByteArray()))
        val body = """{"error":{"code":"E-C5"}}"""
        val response = "HTTP/1.1 409 Conflict\r\nCiemnia-Protocol: 1\r\nContent-Length: ${body.length}\r\n\r\n$body"
        val http = CiemniaHttp(response.byteInputStream(), java.io.ByteArrayOutputStream(), "ciemnia.test")
        val credentials = DeviceCredentials(UUID.randomUUID(), Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32)))
        val failure = runCatching {
            http.send(CiemniaRequest.RENAME_ALBUM, credentials, renameAlbumRequest("Album"))
        }.exceptionOrNull() as ProtocolFailure
        assertEquals(ErrorCode.C5, failure.code)
    }

    @Test
    fun presenceUsesTheRequestedReceiptHash() {
        val hash = "a".repeat(64)
        assertEquals("""{"sha256":["$hash"],"checkPresence":true}""", presenceRequest(hash).decodeToString())
        val missing = """{"items":[{"sha256":"$hash","known":true,"relativePaths":[],"present":false}]}"""
        assertEquals(false, readPresence(missing.encodeToByteArray(), hash))
        val present = missing.replace("false", "true").encodeToByteArray()
        assertTrue(readPresence(present, hash))
        assertTrue(runCatching { readPresence(present, "b".repeat(64)) }.exceptionOrNull() is ProtocolFailure)
    }

    @Test
    fun pinnedTlsStartsWithHelloThenUsesSameConnectionForAuthorizedStatus() = runBlocking {
        val requests = mutableListOf<List<String>>()
        val deviceId = UUID.randomUUID()
        val deviceToken = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32))
        val connected = check(DeviceCredentials(deviceId, deviceToken), measurePing = true) { socket ->
            assertEquals("TLSv1.3", socket.session.protocol)
            val input = socket.inputStream.bufferedReader(Charsets.US_ASCII)
            requests += generateSequence(input::readLine).takeWhile(String::isNotEmpty).toList()
            socket.respond(hello())
            requests += generateSequence(input::readLine).takeWhile(String::isNotEmpty).toList()
            val status = """{"receiving":true,"saveRootDisplay":"Zdjęcia","freeBytes":442381631488,"subfolderLayout":"BY_ALBUM","maxFileBytes":4294967296,"maxParallelUploads":2,"chunkMaxBytes":8388608,"appVersion":"0.10.0","futureField":true}"""
            socket.respond(status, chunked = true)
            requests += generateSequence(input::readLine).takeWhile(String::isNotEmpty).toList()
            socket.respond("""{"serverTime":"2026-10-04T12:30:00.123Z"}""")
        } as CiemniaConnection.Connected

        assertEquals(fingerprint.ciemniaId, connected.hello.ciemniaId)
        assertEquals(442_381_631_488L, connected.status?.freeBytes)
        assertTrue(requireNotNull(connected.latencyMs) >= 0)
        assertEquals(listOf("GET /v1/hello HTTP/1.1", "GET /v1/status HTTP/1.1", "GET /v1/ping HTTP/1.1"),
            requests.map { it.first() })
        assertTrue(requests.all { "Ciemnia-Protocol: 1" in it })
        assertEquals(3, requests.first().size)
        assertTrue("Authorization: Bearer $deviceToken" in requests.last())
        assertTrue("Klisza-Device: $deviceId" in requests.last())
    }

    @Test
    fun mismatchedCertificateAbortsBeforeHttpAndDoesNotSendDeviceCredentials() = runBlocking {
        var receivedHttp: Int? = null
        val credentials = DeviceCredentials(UUID.randomUUID(), Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(32)))
        val wrongFingerprint = requireNotNull(CertificateFingerprint.fromHex("0".repeat(64)))
        val result = check(credentials, wrongFingerprint) { socket ->
            try {
                receivedHttp = socket.inputStream.read()
            } catch (_: SSLException) {
                return@check
            } catch (_: SocketException) {
                return@check
            }
        }
        assertEquals(CiemniaConnection.Failed(ErrorCode.S1), result)
        assertTrue(receivedHttp == null || receivedHttp == -1)
    }

    @Test
    fun incompatibleHelloStopsBeforeAnyAuthorizedRequest() = runBlocking {
        val result = check { socket ->
            val input = socket.inputStream.bufferedReader(Charsets.US_ASCII)
            generateSequence(input::readLine).takeWhile(String::isNotEmpty).last()
            socket.respond(hello(version = 2))
            assertEquals(-1, input.read())
        }
        assertEquals(CiemniaConnection.Failed(ErrorCode.S3), result)
    }

    @Test
    fun interruptedHelloReportsDroppedConnection() = runBlocking {
        val interrupted = check { socket ->
            val input = socket.inputStream.bufferedReader(Charsets.US_ASCII)
            generateSequence(input::readLine).takeWhile(String::isNotEmpty).last()
        }
        assertEquals(CiemniaConnection.Failed(ErrorCode.N5), interrupted)
    }

    @Test
    fun exchangesAndRevokesPairingOnVerifiedSockets() = runBlocking {
        val code = requireNotNull(PairingCode.parse(testPairingCode()))
        val id = UUID.randomUUID()
        val token = testToken(32)
        val request = pairingRequest(code.pairingToken, id, "Test phone", "0.10.0")
        val paired = transmit(fingerprint, { address, transport ->
            transport.pair(address, codeForServer(code), id, request, ::Socket) {}
        }) { socket ->
            val input = socket.inputStream.bufferedReader(Charsets.UTF_8)
            assertEquals("GET /v1/hello HTTP/1.1", input.headers().first())
            socket.respond(hello())
            val headers = input.headers()
            assertEquals("POST /v1/pairing HTTP/1.1", headers.first())
            assertTrue(headers.none { it.startsWith("Authorization:") || it.startsWith("Klisza-Device:") })
            assertTrue("Content-Type: application/json" in headers)
            val length = headers.first { it.startsWith("Content-Length: ") }.substringAfter(": ").toInt()
            assertEquals(request.decodeToString(), CharArray(length) { input.read().toChar() }.concatToString())
            socket.respond("""{"deviceToken":"$token","ciemniaId":"${fingerprint.ciemniaId}","name":"Test PC","appVersion":"0.10.0"}""")
        }
        assertEquals(id, paired.deviceId)
        assertEquals(token, paired.credentials.deviceToken)
        assertEquals(fingerprint, paired.fingerprint)
        assertEquals("Test PC", paired.name)
        assertTrue(paired.addresses.lastSuccessful != null)
        transmit(fingerprint, { address, transport ->
            transport.forget(address, paired.credentials, ::Socket)
        }) { socket ->
            val input = socket.inputStream.bufferedReader()
            assertEquals("GET /v1/hello HTTP/1.1", input.headers().first())
            socket.respond(hello())
            val headers = input.headers()
            assertEquals("DELETE /v1/pairing HTTP/1.1", headers.first())
            assertTrue("Authorization: Bearer $token" in headers)
            assertTrue("Klisza-Device: $id" in headers)
            socket.outputStream.write("HTTP/1.1 204 No Content\r\nCiemnia-Protocol: 1\r\n\r\n".encodeToByteArray())
            socket.outputStream.flush()
        }
    }

    @Test
    fun rejectsPairingWithWrongPinBeforeWritingTheCode() = runBlocking {
        val code = requireNotNull(PairingCode.parse(testPairingCode()))
        val id = UUID.randomUUID()
        val request = pairingRequest(code.pairingToken, id, "Test phone", "0.10.0")
        val error = transmit(code.fingerprint, { address, transport ->
            runCatching { transport.pair(address, code, id, request, ::Socket) {} }.exceptionOrNull()
        }) { socket ->
            val read = try {
                socket.inputStream.read()
            } catch (_: SSLException) {
                -1
            } catch (_: SocketException) {
                -1
            }
            assertEquals(-1, read)
        }
        assertEquals(ErrorCode.S1, (error as ProtocolFailure).code)
    }

    @Test
    fun channelEnablesTcpNoDelayReusesTlsAndReconnectsWhenStale() = runBlocking {
        val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)) as Inet4Address
        val credentials = DeviceCredentials(UUID.randomUUID(), testToken(32))
        val createdSockets = mutableListOf<Socket>()
        val accepted = java.util.concurrent.atomic.AtomicInteger(0)
        val server = serverContext.serverSocketFactory.createServerSocket(0, 4, loopback) as SSLServerSocket
        server.use {
            server.soTimeout = 5_000
            val worker = CompletableFuture.runAsync {
                (server.accept() as SSLSocket).use { first ->
                    accepted.incrementAndGet()
                    first.soTimeout = 5_000
                    val input = first.inputStream.bufferedReader(Charsets.US_ASCII)
                    assertEquals("GET /v1/hello HTTP/1.1", input.headers().first())
                    first.respond(hello())
                    assertEquals("GET /v1/ping HTTP/1.1", input.headers().first())
                    first.respond("""{"serverTime":"2026-10-04T12:30:00.123Z"}""")
                    assertEquals("GET /v1/ping HTTP/1.1", input.headers().first())
                    first.respond("""{"serverTime":"2026-10-04T12:30:00.456Z"}""")
                }
                (server.accept() as SSLSocket).use { second ->
                    accepted.incrementAndGet()
                    second.soTimeout = 5_000
                    val input = second.inputStream.bufferedReader(Charsets.US_ASCII)
                    assertEquals("GET /v1/hello HTTP/1.1", input.headers().first())
                    second.respond(hello())
                    assertEquals("GET /v1/ping HTTP/1.1", input.headers().first())
                    second.respond("""{"serverTime":"2026-10-04T12:30:00.789Z"}""")
                }
            }
            val transport = PinnedCiemniaTransport(fingerprint)
            val address = CiemniaAddress(loopback, server.localPort)
            transport.withChannel(address, { Socket().also(createdSockets::add) }) { channel ->
                channel.exchange { it.send(CiemniaRequest.PING, credentials) }
                assertTrue(createdSockets.single().tcpNoDelay)
                channel.exchange { it.send(CiemniaRequest.PING, credentials) }
                // Give the server a moment to close the first idle socket before the stale reuse.
                Thread.sleep(50)
                var received = false
                channel.exchange(retryIfReused = { !received }) {
                    it.send(CiemniaRequest.PING, credentials)
                    received = true
                }
            }
            worker.get(6, TimeUnit.SECONDS)
        }
        assertEquals(2, accepted.get())
        assertEquals(2, createdSockets.size)
    }

    private fun codeForServer(code: PairingCode): PairingCode {
        val bytes = fingerprint.hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return requireNotNull(PairingCode.parse(testPairingCode(Base64.getUrlEncoder().withoutPadding()
            .encodeToString(bytes)))).also { assertEquals(code.pairingToken, it.pairingToken) }
    }

    private fun java.io.BufferedReader.headers(): List<String> =
        generateSequence(::readLine).takeWhile(String::isNotEmpty).toList()

    private suspend fun check(
        credentials: DeviceCredentials? = null,
        pin: CertificateFingerprint = fingerprint,
        measurePing: Boolean = false,
        respond: (SSLSocket) -> Unit,
    ): CiemniaConnection = transmit(pin, { address, transport ->
        transport.check(address, credentials, ::Socket, measurePing)
    }, respond)

    private suspend fun <T> transmit(
        pin: CertificateFingerprint,
        request: suspend (CiemniaAddress, PinnedCiemniaTransport) -> T,
        respond: (SSLSocket) -> Unit,
    ): T {
        val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)) as Inet4Address
        val server = serverContext.serverSocketFactory.createServerSocket(0, 1, loopback) as SSLServerSocket
        server.use {
            server.soTimeout = 5_000
            val exchange = CompletableFuture.runAsync {
                (server.accept() as SSLSocket).use { socket ->
                    socket.soTimeout = 5_000
                    respond(socket)
                }
            }
            val result = request(CiemniaAddress(loopback, server.localPort), PinnedCiemniaTransport(pin))
            exchange.get(6, TimeUnit.SECONDS)
            return result
        }
    }

    private fun hello(version: Int = 1): String =
        """{"protocolVersion":$version,"ciemniaId":"${fingerprint.ciemniaId}","name":"Ciemnia testowa","appVersion":"0.10.0","pairingOpen":true}"""

    private fun Socket.respond(json: String, chunked: Boolean = false) {
        val body = json.toByteArray(Charsets.UTF_8)
        val framing = if (chunked) "Transfer-Encoding: chunked" else "Content-Length: ${body.size}"
        val output = getOutputStream()
        output.write("HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\n$framing\r\n\r\n".toByteArray())
        if (chunked) output.write("${body.size.toString(16)}\r\n".toByteArray())
        output.write(body)
        if (chunked) output.write("\r\n0\r\n\r\n".toByteArray())
        output.flush()
    }

    companion object {
        @ClassRule @JvmField val directory = TemporaryFolder()
        private lateinit var serverContext: SSLContext
        private lateinit var fingerprint: CertificateFingerprint

        @BeforeClass @JvmStatic
        fun createTestIdentity() {
            val store = File(directory.root, "temporary-identity")
            val password = UUID.randomUUID().toString()
            val keytool = File(System.getProperty("java.home"), "bin/keytool").path
            val generation = ProcessBuilder(keytool, "-genkeypair", "-alias", "test", "-keyalg", "EC",
                "-groupname", "secp256r1", "-dname", "CN=Ciemnia test", "-storetype", "PKCS12",
                "-keystore", store.path, "-storepass", password).redirectErrorStream(true).start()
            if (!generation.waitFor(30, TimeUnit.SECONDS)) {
                generation.destroyForcibly()
                error("Timed out creating the test certificate")
            }
            assertEquals(generation.inputStream.bufferedReader().readText(), 0, generation.exitValue())
            val keys = KeyStore.getInstance("PKCS12")
            store.inputStream().use { keys.load(it, password.toCharArray()) }
            val digest = MessageDigest.getInstance("SHA-256").digest(keys.getCertificate("test").encoded)
            fingerprint = requireNotNull(CertificateFingerprint.fromHex(digest.joinToString("") { "%02x".format(it) }))
            val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            managers.init(keys, password.toCharArray())
            serverContext = SSLContext.getInstance("TLSv1.3").apply { init(managers.keyManagers, null, null) }
        }
    }
}
