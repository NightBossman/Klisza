package pl.nightbosman.klisza.core.transfer

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CONNECT_TIMEOUT_MS = 5_000

sealed interface CiemniaConnection {
    data class Connected(
        val address: CiemniaAddress,
        val hello: CiemniaHello,
        val status: CiemniaStatus?,
        val latencyMs: Long? = null,
    ) : CiemniaConnection

    data class Failed(val code: ErrorCode) : CiemniaConnection
}

internal class PinnedCiemniaTransport(private val fingerprint: CertificateFingerprint) {
    private val factory = SSLContext.getInstance("TLSv1.3").apply {
        init(null, arrayOf(PinnedCertificate(fingerprint)), null)
    }.socketFactory

    suspend fun check(
        address: CiemniaAddress,
        credentials: DeviceCredentials?,
        newSocket: () -> Socket,
        measurePing: Boolean = false,
    ): CiemniaConnection = try {
        exchange(address, newSocket) { http, hello ->
            val status = credentials?.let { readStatus(http.send(CiemniaRequest.STATUS, it)) }
            val latencyMs = if (credentials != null && measurePing) {
                val started = System.nanoTime()
                val ping = readObject(http.send(CiemniaRequest.PING, credentials)) ?: throw ProtocolFailure()
                ping.requiredText("serverTime")
                (System.nanoTime() - started) / 1_000_000
            } else null
            CiemniaConnection.Connected(address, hello, status, latencyMs)
        }
    } catch (failure: ProtocolFailure) {
        CiemniaConnection.Failed(failure.code)
    }

    suspend fun pair(
        address: CiemniaAddress, code: PairingCode, deviceId: UUID, request: ByteArray,
        newSocket: () -> Socket, onVerify: () -> Unit,
    ): PairedDevice = exchange(address, newSocket, onVerify) { http, _ ->
        readPairing(http.send(CiemniaRequest.PAIR, body = request), code, deviceId, address)
    }

    suspend fun forget(address: CiemniaAddress, credentials: DeviceCredentials, newSocket: () -> Socket) {
        exchange(address, newSocket) { http, _ -> http.send(CiemniaRequest.FORGET, credentials) }
    }

    suspend fun <T> exchange(
        address: CiemniaAddress, newSocket: () -> Socket, onVerify: () -> Unit = {}, onSecure: () -> Unit = {},
        request: suspend (CiemniaHttp, CiemniaHello) -> T,
    ): T = coroutineScope {
        val socket = try {
            newSocket()
        } catch (_: IOException) {
            throw ProtocolFailure(ErrorCode.N4)
        } catch (_: SecurityException) {
            throw ProtocolFailure(ErrorCode.A3)
        }
        val closeOnCancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                runCatching { socket.close() }
            }
        }
        try {
            withContext(Dispatchers.IO) { exchangeOnSocket(socket, address, onVerify, onSecure, request) }
        } finally {
            closeOnCancellation.cancel()
        }
    }

    private suspend fun <T> exchangeOnSocket(
        socket: Socket,
        address: CiemniaAddress,
        onVerify: () -> Unit,
        onSecure: () -> Unit,
        request: suspend (CiemniaHttp, CiemniaHello) -> T,
    ): T {
        val host = address.ipv4.hostAddress
        var negotiated = false
        return try {
            socket.connect(InetSocketAddress(address.ipv4, address.port), CONNECT_TIMEOUT_MS)
            socket.soTimeout = CONNECT_TIMEOUT_MS
            val tls = factory.createSocket(socket, host, address.port, true) as SSLSocket
            tls.use {
                tls.enabledProtocols = arrayOf("TLSv1.3")
                onVerify()
                tls.startHandshake()
                negotiated = true
                onSecure()
                val http = CiemniaHttp(tls.inputStream, tls.outputStream, "$host:${address.port}") {
                    tls.soTimeout = it
                }
                val hello = readHello(http.send(CiemniaRequest.HELLO), fingerprint.ciemniaId)
                request(http, hello)
            }
        } catch (_: SecurityException) {
            throw ProtocolFailure(ErrorCode.A3)
        } catch (failure: IOException) {
            val code = when {
                generateSequence<Throwable>(failure) { it.cause }.any { it is PinMismatch } -> ErrorCode.S1
                negotiated -> ErrorCode.N5
                else -> ErrorCode.N4
            }
            throw ProtocolFailure(code)
        }
    }
}

private class PinMismatch : CertificateException()

private class PinnedCertificate(private val fingerprint: CertificateFingerprint) : X509TrustManager {
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        val leaf = chain.firstOrNull() ?: throw PinMismatch()
        if (!fingerprint.matches(leaf.encoded)) throw PinMismatch()
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
        throw CertificateException()
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
