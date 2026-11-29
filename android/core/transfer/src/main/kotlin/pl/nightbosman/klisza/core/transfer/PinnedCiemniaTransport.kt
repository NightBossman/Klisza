package pl.nightbosman.klisza.core.transfer

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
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
private const val READ_TIMEOUT_MS = 30_000

sealed interface CiemniaConnection {
    data class Connected(
        val address: CiemniaAddress,
        val hello: CiemniaHello,
        val status: CiemniaStatus?,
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
    ): CiemniaConnection = coroutineScope {
        val socket = try {
            newSocket()
        } catch (_: IOException) {
            return@coroutineScope CiemniaConnection.Failed(ErrorCode.N4)
        } catch (_: SecurityException) {
            return@coroutineScope CiemniaConnection.Failed(ErrorCode.A3)
        }
        val closeOnCancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                runCatching { socket.close() }
            }
        }
        try {
            withContext(Dispatchers.IO) { checkOnSocket(socket, address, credentials) }
        } finally {
            closeOnCancellation.cancel()
        }
    }

    private fun checkOnSocket(
        socket: Socket,
        address: CiemniaAddress,
        credentials: DeviceCredentials?,
    ): CiemniaConnection {
        val host = address.ipv4.hostAddress
        var negotiated = false
        return try {
            socket.connect(InetSocketAddress(address.ipv4, address.port), CONNECT_TIMEOUT_MS)
            socket.soTimeout = CONNECT_TIMEOUT_MS
            val tls = factory.createSocket(socket, host, address.port, true) as SSLSocket
            tls.use {
                tls.enabledProtocols = arrayOf("TLSv1.3")
                tls.startHandshake()
                negotiated = true
                tls.soTimeout = READ_TIMEOUT_MS
                val http = CiemniaHttp(tls.inputStream, tls.outputStream, "$host:${address.port}")
                val hello = readHello(http.get(CiemniaRequest.HELLO), fingerprint.ciemniaId)
                val status = credentials?.let { readStatus(http.get(CiemniaRequest.STATUS, it)) }
                CiemniaConnection.Connected(address, hello, status)
            }
        } catch (failure: ProtocolFailure) {
            CiemniaConnection.Failed(failure.code)
        } catch (_: SecurityException) {
            CiemniaConnection.Failed(ErrorCode.A3)
        } catch (failure: IOException) {
            val code = when {
                generateSequence<Throwable>(failure) { it.cause }.any { it is PinMismatch } -> ErrorCode.S1
                negotiated -> ErrorCode.N5
                else -> ErrorCode.N4
            }
            CiemniaConnection.Failed(code)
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
