package pl.nightbosman.klisza.core.transfer

import android.content.Context
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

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

    fun networkState(): CiemniaNetworkState = network.route().state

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
    ): CiemniaConnection {
        val route = network.route()
        val transport = PinnedCiemniaTransport(fingerprint)
        return connectInDiscoveryOrder(route.state, addresses) { address ->
            transport.check(address, credentials, route::newSocket)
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
): CiemniaConnection {
    if (!network.wifiConnected) return CiemniaConnection.Failed(ErrorCode.N1)
    if (!network.localNetworkAllowed) return CiemniaConnection.Failed(ErrorCode.A3)
    val candidates = addresses.inDiscoveryOrder()
    if (candidates.isEmpty()) return CiemniaConnection.Failed(ErrorCode.N3)
    for (address in candidates) {
        val result = check(address)
        if (result !is CiemniaConnection.Failed || result.code != ErrorCode.N4) return result
    }
    return CiemniaConnection.Failed(if (network.vpnActive) ErrorCode.N2 else ErrorCode.N4)
}
