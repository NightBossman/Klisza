package pl.nightbosman.klisza.core.transfer

import java.io.IOException
import java.net.InetSocketAddress
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class DiagnosticStep { WIFI, VPN, DISCOVERY, LAST_ADDRESS, CERTIFICATE, PROTOCOL, STATUS, THROUGHPUT }
enum class DiagnosticNotice { VPN_ACTIVE, NO_SAVED_ADDRESS }

data class DiagnosticCheck(val step: DiagnosticStep, val code: ErrorCode? = null, val notice: DiagnosticNotice? = null)

const val DIAGNOSTIC_BYTES = 10 * 1024 * 1024

internal suspend fun diagnoseCiemnia(
    route: CiemniaNetwork.Route,
    device: PairedDevice,
    discover: suspend () -> List<CiemniaAddress>,
    report: (DiagnosticCheck) -> Unit,
): CiemniaAddress? {
    val network = route.state
    report(DiagnosticCheck(DiagnosticStep.WIFI, ErrorCode.N1.takeUnless { network.wifiConnected }))
    if (!network.wifiConnected) return null
    report(DiagnosticCheck(DiagnosticStep.VPN, notice = DiagnosticNotice.VPN_ACTIVE.takeIf { network.vpnActive }))
    if (!network.localNetworkAllowed) {
        report(DiagnosticCheck(DiagnosticStep.DISCOVERY, ErrorCode.A3))
        return null
    }
    val discovered = discover()
    report(DiagnosticCheck(DiagnosticStep.DISCOVERY, ErrorCode.N3.takeIf { discovered.isEmpty() }))
    val lastAddress = device.addresses.lastSuccessful
    report(if (lastAddress == null) DiagnosticCheck(DiagnosticStep.LAST_ADDRESS, notice = DiagnosticNotice.NO_SAVED_ADDRESS)
        else DiagnosticCheck(DiagnosticStep.LAST_ADDRESS, checkSavedAddress(route, lastAddress)))

    val addresses = device.addresses.copy(discovered = discovered)
    if (addresses.inDiscoveryOrder().isEmpty()) return null
    val transport = PinnedCiemniaTransport(device.fingerprint)
    var step = DiagnosticStep.CERTIFICATE
    return try {
        tryCiemniaAddresses(network, addresses) { address ->
            transport.exchange(address, route::newSocket, onSecure = {
                report(DiagnosticCheck(DiagnosticStep.CERTIFICATE))
                step = DiagnosticStep.PROTOCOL
            }) { http, _ ->
                report(DiagnosticCheck(DiagnosticStep.PROTOCOL))
                step = DiagnosticStep.STATUS
                val status = readStatus(http.send(CiemniaRequest.STATUS, device.credentials))
                val code = when {
                    !status.receiving -> ErrorCode.C1
                    status.saveRootDisplay.isBlank() -> ErrorCode.C3
                    status.freeBytes == 0L -> ErrorCode.C2
                    else -> null
                }
                report(DiagnosticCheck(DiagnosticStep.STATUS, code))
                address.takeIf { code == null }
            }
        }
    } catch (failure: ProtocolFailure) {
        if (failure.code == ErrorCode.N2) report(DiagnosticCheck(DiagnosticStep.VPN, ErrorCode.N2))
        report(DiagnosticCheck(step, if (failure.code == ErrorCode.N2) ErrorCode.N4 else failure.code))
        null
    }
}

private suspend fun checkSavedAddress(route: CiemniaNetwork.Route, address: CiemniaAddress): ErrorCode? =
    withContext(Dispatchers.IO) {
        try {
            route.newSocket().use { it.connect(InetSocketAddress(address.ipv4, address.port), 2_000) }
            null
        } catch (_: IOException) {
            ErrorCode.N4
        } catch (_: SecurityException) {
            ErrorCode.A3
        }
    }

internal fun CiemniaHttp.measureThroughput(credentials: DeviceCredentials): Long {
    val buffer = ByteArray(64 * 1024)
    val started = System.nanoTime()
    val reply = sendThroughput(credentials, DIAGNOSTIC_BYTES) { output ->
        repeat(DIAGNOSTIC_BYTES / buffer.size) {
            Random.Default.nextBytes(buffer)
            output.write(buffer)
        }
    }
    return readThroughput(reply, (System.nanoTime() - started) / 1_000_000)
}

internal fun readThroughput(body: ByteArray, localMillis: Long): Long {
    val json = readObject(body) ?: throw ProtocolFailure()
    val bytes = json.required("bytes") { it.content.toLongOrNull()?.takeIf { size -> size == DIAGNOSTIC_BYTES.toLong() } }
    val millis = json.required("millis") { it.content.toLongOrNull()?.takeIf { duration -> duration >= 0 } }
    return bytes * 1_000 / (if (millis == 0L) localMillis.coerceAtLeast(1) else millis)
}
