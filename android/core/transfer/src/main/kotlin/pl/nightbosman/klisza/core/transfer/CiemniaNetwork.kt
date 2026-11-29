package pl.nightbosman.klisza.core.transfer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import java.net.Socket
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class CiemniaNetworkState(
    val wifiConnected: Boolean,
    val vpnActive: Boolean,
    val localNetworkAllowed: Boolean,
)

internal class CiemniaNetwork(private val context: Context) {
    private val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))

    data class Route(val wifi: Network?, val vpnActive: Boolean, val localNetworkAllowed: Boolean) {
        val state get() = CiemniaNetworkState(wifi != null, vpnActive, localNetworkAllowed)

        fun newSocket(): Socket =
            if (vpnActive) Socket() else requireNotNull(wifi).socketFactory.createSocket()
    }

    @Suppress("DEPRECATION")
    fun route(): Route {
        val active = connectivity.activeNetwork
        val vpn = active?.let { connectivity.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
            ?: false
        val wifi = active?.takeIf(::isWifi)
            ?: connectivity.allNetworks.toList().sortedBy(Network::getNetworkHandle).firstOrNull(::isWifi)
        val allowed = Build.VERSION.SDK_INT < 37 ||
            context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
        return Route(wifi, vpn, allowed)
    }

    fun watchWifi(): Flow<Network?> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(Unit) }
            override fun onLost(network: Network) { trySend(Unit) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { trySend(Unit) }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        connectivity.registerNetworkCallback(request, callback)
        trySend(Unit)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.conflate().map { route().takeIf { it.localNetworkAllowed }?.wifi }.distinctUntilChanged()

    private fun isWifi(network: Network): Boolean {
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }
}
