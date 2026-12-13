package pl.nightbosman.klisza.core.transfer

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

data class CiemniaAddresses(
    val discovered: List<CiemniaAddress> = emptyList(),
    val lastSuccessful: CiemniaAddress? = null,
    val fromPairing: List<CiemniaAddress> = emptyList(),
    val manual: CiemniaAddress? = null,
) {
    internal fun inDiscoveryOrder(): List<CiemniaAddress> =
        (discovered + listOfNotNull(lastSuccessful) + fromPairing + listOfNotNull(manual)).distinct()
}

class CiemniaClient(context: Context) {
    private val appContext = context.applicationContext
    private val network = CiemniaNetwork(appContext)
    private val discovery = AndroidCiemniaDiscovery(appContext)
    @Volatile
    private var cachedTransport: Pair<CertificateFingerprint, PinnedCiemniaTransport>? = null

    private fun transport(fingerprint: CertificateFingerprint): PinnedCiemniaTransport {
        cachedTransport?.takeIf { it.first == fingerprint }?.let { return it.second }
        return PinnedCiemniaTransport(fingerprint).also { cachedTransport = fingerprint to it }
    }

    fun networkState(): CiemniaNetworkState = network.route().state
    fun watchWifiAvailability(): Flow<Boolean> = network.watchWifi()
        .map { it != null }.distinctUntilChanged()
    fun hasUnmeteredWifi(): Boolean = network.route().unmeteredWifi
    fun watchUnmeteredWifi(): Flow<Boolean> = network.watchRoute(includeDefault = true).map { it.unmeteredWifi }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun discover(
        foreground: Flow<Boolean>,
        queueHasItems: Flow<Boolean>,
        fingerprint: Flow<CertificateFingerprint?>,
    ): Flow<List<CiemniaAddress>> = observeCiemnia(foreground, queueHasItems, fingerprint) { pin ->
        network.watchWifi().flatMapLatest { wifi ->
            if (wifi == null) flowOf(emptyList())
            else discovery.browse(wifi, pin)
                .onStart { emit(emptyList()) }
                .onCompletion { cause -> if (cause == null) emit(emptyList()) }
        }
    }

    suspend fun connect(
        fingerprint: CertificateFingerprint,
        addresses: CiemniaAddresses,
        credentials: DeviceCredentials? = null,
        measurePing: Boolean = false,
    ): CiemniaConnection = withContext(Dispatchers.IO) {
        val route = network.route()
        val transport = transport(fingerprint)
        connectInDiscoveryOrder(route.state, addresses) { address ->
            transport.check(address, credentials, route::newSocket, measurePing)
        }
    }

    suspend fun connect(device: PairedDevice, discovered: List<CiemniaAddress>, measurePing: Boolean = false): CiemniaConnection =
        connect(device.fingerprint, device.addresses.copy(discovered = discovered), device.credentials, measurePing)

    suspend fun diagnose(device: PairedDevice, discover: suspend () -> List<CiemniaAddress>,
        report: (DiagnosticCheck) -> Unit): CiemniaAddress? = withContext(Dispatchers.IO) {
        diagnoseCiemnia(network.route(), device, discover, report)
    }

    suspend fun measureThroughput(device: PairedDevice, address: CiemniaAddress): Long = withContext(Dispatchers.IO) {
        val route = network.route()
        tryCiemniaAddresses(route.state, CiemniaAddresses(lastSuccessful = address)) {
            transport(device.fingerprint).exchange(it, route::newSocket) { http, _ ->
                http.measureThroughput(device.credentials)
            }
        }
    }

    suspend fun checkPresence(device: PairedDevice, discovered: List<CiemniaAddress>, sha256: String): Boolean =
        withContext(Dispatchers.IO) {
            val route = network.route()
            val transport = transport(device.fingerprint)
            tryCiemniaAddresses(route.state, device.addresses.copy(discovered = discovered)) { address ->
                transport.exchange(address, route::newSocket) { http, _ ->
                    val response = http.send(CiemniaRequest.RECEIPTS, device.credentials, presenceRequest(sha256))
                    readPresence(response, sha256)
                }
            }
        }

    suspend fun queryPresentReceipts(device: PairedDevice, discovered: List<CiemniaAddress>,
        hashes: Set<String>): Map<String, String> = withContext(Dispatchers.IO) {
        require(hashes.size in 1..500)
        val route = network.route()
        val transport = transport(device.fingerprint)
        tryCiemniaAddresses(route.state, device.addresses.copy(discovered = discovered)) { address ->
            transport.exchange(address, route::newSocket) { http, _ ->
                val response = http.send(CiemniaRequest.RECEIPTS, device.credentials, presenceRequest(hashes.toList()))
                readPresentReceiptPaths(response, hashes)
            }
        }
    }

    suspend fun renameAlbum(device: PairedDevice, discovered: List<CiemniaAddress>, albumId: UUID,
        newName: String): Boolean = withContext(Dispatchers.IO) {
        val route = network.route()
        val transport = transport(device.fingerprint)
        tryCiemniaAddresses(route.state, device.addresses.copy(discovered = discovered)) { address ->
            transport.exchange(address, route::newSocket) { http, _ ->
                val response = http.send(CiemniaRequest.RENAME_ALBUM, device.credentials, renameAlbumRequest(newName),
                    "/v1/albums/$albumId/rename")
                readAlbumRenamed(response)
            }
        }
    }

    suspend fun cancelFiles(device: PairedDevice, discovered: List<CiemniaAddress>, fileIds: List<UUID>, batchToFinish: UUID?) =
        withContext(Dispatchers.IO) {
            val route = network.route()
            val transport = transport(device.fingerprint)
            tryCiemniaAddresses(route.state, device.addresses.copy(discovered = discovered)) { address ->
                transport.exchange(address, route::newSocket) { http, _ ->
                    for (id in fileIds) http.send(CiemniaRequest.CANCEL_FILE, device.credentials, path = "/v1/files/$id")
                    if (batchToFinish != null) {
                        http.send(CiemniaRequest.FINISH, device.credentials, path = "/v1/batches/$batchToFinish/finish")
                    }
                }
            }
        }

    suspend fun openBatch(device: PairedDevice, discovered: List<CiemniaAddress>, batchId: String,
        itemCount: Int, totalBytes: Long, videoCount: Int? = null, deviceName: String? = null): CiemniaUploadSession =
        withContext(Dispatchers.IO) {
            val route = network.route()
            if (!route.unmeteredWifi) throw ProtocolFailure(ErrorCode.N1)
            val transport = transport(device.fingerprint)
            tryCiemniaAddresses(route.state, device.addresses.copy(discovered = discovered)) { address ->
                val status = transport.exchange(address, route::newSocket) { http, _ ->
                    val status = readStatus(http.send(CiemniaRequest.STATUS, device.credentials))
                    if (!status.receiving) throw ProtocolFailure(ErrorCode.C1)
                    http.send(CiemniaRequest.OPEN_BATCH, device.credentials, batchRequest(batchId, itemCount, totalBytes, videoCount, deviceName))
                    status
                }
                CiemniaUploadSession(transport, address, route::newSocket, device.credentials, status)
            }
        }

    suspend fun pair(
        code: PairingCode, deviceName: String, appVersion: String,
        onConnect: () -> Unit = {}, onVerify: () -> Unit = {},
    ): PairingResult = withContext(Dispatchers.IO) {
        if (code.protocolVersion != PROTOCOL_VERSION) return@withContext PairingResult.Failed(ErrorCode.S3)
        val route = network.route()
        val transport = transport(code.fingerprint)
        val id = UUID.randomUUID()
        val request = pairingRequest(code.pairingToken, id, deviceName, appVersion)
        try {
            val device = tryCiemniaAddresses(route.state, CiemniaAddresses(fromPairing = code.addresses)) {
                onConnect()
                transport.pair(it, code, id, request, route::newSocket, onVerify)
            }
            PairingResult.Paired(device)
        } catch (failure: ProtocolFailure) {
            PairingResult.Failed(failure.code)
        }
    }

    suspend fun forget(device: PairedDevice, discovered: List<CiemniaAddress>) = withContext(Dispatchers.IO) {
        val route = network.route()
        val transport = transport(device.fingerprint)
        try {
            tryCiemniaAddresses(route.state, device.addresses.copy(discovered = discovered)) {
                transport.forget(it, device.credentials, route::newSocket)
            }
        } catch (_: ProtocolFailure) {
            // Local forgetting is complete even when Ciemnia is offline.
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeCiemnia(
    foreground: Flow<Boolean>,
    queueHasItems: Flow<Boolean>,
    fingerprint: Flow<CertificateFingerprint?>,
    browse: (CertificateFingerprint) -> Flow<List<CiemniaAddress>>,
): Flow<List<CiemniaAddress>> =
    combine(foreground, queueHasItems, fingerprint) { visible, queued, pin ->
        pin.takeIf { visible || queued }
    }.distinctUntilChanged().flatMapLatest { pin ->
        if (pin == null) flowOf(emptyList()) else browse(pin)
    }.distinctUntilChanged()

internal suspend fun connectInDiscoveryOrder(
    network: CiemniaNetworkState,
    addresses: CiemniaAddresses,
    check: suspend (CiemniaAddress) -> CiemniaConnection,
): CiemniaConnection = try {
    tryCiemniaAddresses(network, addresses) {
        when (val result = check(it)) {
            is CiemniaConnection.Connected -> result
            is CiemniaConnection.Failed -> throw ProtocolFailure(result.code)
        }
    }
} catch (failure: ProtocolFailure) {
    CiemniaConnection.Failed(failure.code)
}

internal suspend fun <T> tryCiemniaAddresses(
    network: CiemniaNetworkState, addresses: CiemniaAddresses, request: suspend (CiemniaAddress) -> T,
): T {
    if (!network.wifiConnected) throw ProtocolFailure(ErrorCode.N1)
    if (!network.localNetworkAllowed) throw ProtocolFailure(ErrorCode.A3)
    val candidates = addresses.inDiscoveryOrder()
    if (candidates.isEmpty()) throw ProtocolFailure(ErrorCode.N3)
    for (address in candidates) {
        try {
            return request(address)
        } catch (failure: ProtocolFailure) {
            if (failure.code != ErrorCode.N4) throw failure
        }
    }
    throw ProtocolFailure(if (network.vpnActive) ErrorCode.N2 else ErrorCode.N4)
}
