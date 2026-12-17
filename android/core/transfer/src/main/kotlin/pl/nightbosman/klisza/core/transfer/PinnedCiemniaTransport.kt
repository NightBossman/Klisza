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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CONNECT_TIMEOUT_MS = 5_000
private const val IDLE_REUSE_LIMIT_NS = 20_000_000_000L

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

    suspend fun <T> withChannel(
        address: CiemniaAddress,
        newSocket: () -> Socket,
        idleReuseLimitNs: Long = IDLE_REUSE_LIMIT_NS,
        block: suspend (CiemniaChannel) -> T,
    ): T = coroutineScope {
        val channel = CiemniaChannel(this@PinnedCiemniaTransport, address, newSocket, idleReuseLimitNs)
        val closeOnCancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                channel.close()
            }
        }
        try {
            withContext(Dispatchers.IO) { block(channel) }
        } finally {
            closeOnCancellation.cancel()
            channel.close()
        }
    }

    private suspend fun <T> exchangeOnSocket(
        socket: Socket,
        address: CiemniaAddress,
        onVerify: () -> Unit,
        onSecure: () -> Unit,
        request: suspend (CiemniaHttp, CiemniaHello) -> T,
    ): T {
        val opened = openOnSocket(socket, address, onVerify, onSecure)
        return try {
            opened.tls.use { request(opened.http, opened.hello) }
        } catch (_: SecurityException) {
            throw ProtocolFailure(ErrorCode.A3)
        } catch (_: IOException) {
            throw ProtocolFailure(ErrorCode.N5)
        }
    }

    internal fun openOnSocket(
        socket: Socket,
        address: CiemniaAddress,
        onVerify: () -> Unit = {},
        onSecure: () -> Unit = {},
    ): OpenedConnection {
        val host = address.ipv4.hostAddress
        var negotiated = false
        var tls: SSLSocket? = null
        return try {
            socket.connect(InetSocketAddress(address.ipv4, address.port), CONNECT_TIMEOUT_MS)
            socket.tcpNoDelay = true
            socket.soTimeout = CONNECT_TIMEOUT_MS
            val wrapped = factory.createSocket(socket, host, address.port, true) as SSLSocket
            tls = wrapped
            wrapped.enabledProtocols = arrayOf("TLSv1.3")
            onVerify()
            wrapped.startHandshake()
            negotiated = true
            onSecure()
            val http = CiemniaHttp(wrapped.inputStream, wrapped.outputStream, "$host:${address.port}") {
                wrapped.soTimeout = it
            }
            val hello = readHello(http.send(CiemniaRequest.HELLO), fingerprint.ciemniaId)
            OpenedConnection(wrapped, http, hello)
        } catch (_: SecurityException) {
            runCatching { (tls ?: socket).close() }
            throw ProtocolFailure(ErrorCode.A3)
        } catch (failure: IOException) {
            runCatching { (tls ?: socket).close() }
            val code = when {
                generateSequence<Throwable>(failure) { it.cause }.any { it is PinMismatch } -> ErrorCode.S1
                negotiated -> ErrorCode.N5
                else -> ErrorCode.N4
            }
            throw ProtocolFailure(code)
        } catch (failure: Throwable) {
            runCatching { (tls ?: socket).close() }
            throw failure
        }
    }
}

internal class OpenedConnection(
    val tls: SSLSocket,
    val http: CiemniaHttp,
    val hello: CiemniaHello,
)

internal class CiemniaChannel(
    private val transport: PinnedCiemniaTransport,
    private val address: CiemniaAddress,
    private val newSocket: () -> Socket,
    private val idleReuseLimitNs: Long = IDLE_REUSE_LIMIT_NS,
) {
    private val lock = Any()
    private var closed = false
    private var socket: Socket? = null
    private var tls: SSLSocket? = null
    private var http: CiemniaHttp? = null
    private var lastUsedNs = 0L

    suspend fun <T> exchange(
        retryIfReused: () -> Boolean = { false },
        request: suspend (CiemniaHttp) -> T,
    ): T {
        while (true) {
            val (current, reused) = acquire()
            try {
                val result = request(current)
                lastUsedNs = System.nanoTime()
                if (!current.isReusable) closeConnection()
                return result
            } catch (_: IOException) {
                closeConnection()
                currentCoroutineContext().ensureActive()
                // A stale keep-alive socket may close between files; reconnect once before mutating.
                if (reused && !isClosed() && retryIfReused()) continue
                throw ProtocolFailure(ErrorCode.N5)
            } catch (_: SecurityException) {
                closeConnection()
                throw ProtocolFailure(ErrorCode.A3)
            } catch (failure: Throwable) {
                closeConnection()
                throw failure
            }
        }
    }

    private suspend fun acquire(): Pair<CiemniaHttp, Boolean> {
        val existing = synchronized(lock) { http }
        if (existing != null && existing.isReusable &&
            System.nanoTime() - lastUsedNs < idleReuseLimitNs && !isClosed()
        ) {
            return existing to true
        }
        closeConnection()
        val raw = try {
            newSocket()
        } catch (_: IOException) {
            throw ProtocolFailure(ErrorCode.N4)
        } catch (_: SecurityException) {
            throw ProtocolFailure(ErrorCode.A3)
        }
        val accepted = synchronized(lock) {
            if (closed) {
                false
            } else {
                socket = raw
                true
            }
        }
        if (!accepted) {
            runCatching { raw.close() }
            throw CancellationException("Channel closed")
        }
        val opened = try {
            transport.openOnSocket(raw, address)
        } catch (failure: ProtocolFailure) {
            closeConnection()
            currentCoroutineContext().ensureActive()
            throw failure
        } catch (failure: Throwable) {
            closeConnection()
            throw failure
        }
        val kept = synchronized(lock) {
            if (closed) {
                false
            } else {
                tls = opened.tls
                http = opened.http
                true
            }
        }
        if (!kept) {
            runCatching { opened.tls.close() }
            throw CancellationException("Channel closed")
        }
        return opened.http to false
    }

    private fun isClosed(): Boolean = synchronized(lock) { closed }

    private fun closeConnection() {
        val (currentTls, currentSocket) = synchronized(lock) {
            val pair = tls to socket
            tls = null
            socket = null
            http = null
            pair
        }
        runCatching { currentTls?.close() }
        runCatching { currentSocket?.close() }
    }

    fun close() {
        synchronized(lock) { closed = true }
        closeConnection()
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
