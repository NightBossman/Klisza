package pl.nightbosman.klisza.core.transfer

import android.content.Context
import android.net.Network
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ext.SdkExtensions
import androidx.annotation.RequiresApi
import java.net.InetAddress
import java.util.concurrent.Executors
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlin.coroutines.resume

private const val CIEMNIA_SERVICE_TYPE = "_ciemnia._tcp"

private val discoveryExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "ciemnia-nsd").apply { isDaemon = true }
}

internal class AndroidCiemniaDiscovery(private val context: Context) {
    private val manager = requireNotNull(context.getSystemService(NsdManager::class.java))
    private val executor = discoveryExecutor
    private val legacyResolver = Mutex()

    private class Sighting {
        var addresses: List<CiemniaAddress> = emptyList()
        var job: Job? = null
    }

    @Suppress("DEPRECATION")
    fun browse(wifi: Network, fingerprint: CertificateFingerprint): Flow<List<CiemniaAddress>> = callbackFlow<List<CiemniaAddress>> {
        val sightings = linkedMapOf<String, Sighting>()
        fun publish() { trySend(sightings.values.flatMap { it.addresses }.distinct()) }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) { close() }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { close() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { close() }

            override fun onServiceFound(service: NsdServiceInfo) {
                val name = service.serviceName
                if (name in sightings) return
                val sighting = Sighting()
                sightings[name] = sighting
                sighting.job = launch {
                    resolve(service).collect { resolved ->
                        val addresses = resolved?.addressesFor(fingerprint).orEmpty()
                        executor.execute {
                            if (sightings[name] === sighting) {
                                sighting.addresses = addresses
                                publish()
                            }
                        }
                    }
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                sightings.remove(service.serviceName)?.job?.cancel()
                publish()
            }
        }
        val multicast = if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.TIRAMISU) < 7 &&
            Build.VERSION.SDK_INT < 34
        ) {
            context.getSystemService(WifiManager::class.java)?.createMulticastLock("ciemnia-discovery")
        } else null
        try {
            multicast?.acquire()
            manager.discoverServices(CIEMNIA_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, wifi, executor, listener)
            awaitClose { stopDiscovery(listener) }
        } catch (_: SecurityException) {
            trySend(emptyList())
        } finally {
            coroutineContext.cancelChildren()
            if (multicast?.isHeld == true) multicast.release()
        }
    }.conflate()

    private fun stopDiscovery(listener: NsdManager.DiscoveryListener) {
        try {
            manager.stopServiceDiscovery(listener)
        } catch (_: IllegalArgumentException) {
            // A failed start unregisters its listener.
        }
    }

    private fun resolve(service: NsdServiceInfo): Flow<NsdServiceInfo?> =
        if (Build.VERSION.SDK_INT >= 34) watchService(service) else flow { emit(resolveLegacy(service)) }

    @RequiresApi(34)
    private fun watchService(service: NsdServiceInfo): Flow<NsdServiceInfo?> = callbackFlow<NsdServiceInfo?> {
        val listener = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) { close() }
            override fun onServiceInfoCallbackUnregistered() { close() }
            override fun onServiceUpdated(serviceInfo: NsdServiceInfo) { trySend(serviceInfo) }
            override fun onServiceLost() { trySend(null) }
        }
        try {
            manager.registerServiceInfoCallback(service, executor, listener)
        } catch (_: SecurityException) {
            return@callbackFlow
        } catch (_: IllegalArgumentException) {
            return@callbackFlow
        }
        awaitClose {
            try {
                manager.unregisterServiceInfoCallback(listener)
            } catch (_: IllegalArgumentException) {
                // A failed registration has already removed the callback.
            }
        }
    }.conflate()

    @Suppress("DEPRECATION")
    private suspend fun resolveLegacy(service: NsdServiceInfo): NsdServiceInfo? {
        legacyResolver.lock()
        return suspendCancellableCoroutine { continuation ->
            // Older Android accepts one resolution at a time, even after its caller cancels.
            fun complete(resolved: NsdServiceInfo?) {
                legacyResolver.unlock()
                continuation.resume(resolved)
            }
            val listener = object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { complete(null) }
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) { complete(serviceInfo) }
            }
            try {
                manager.resolveService(service, executor, listener)
            } catch (_: SecurityException) {
                complete(null)
            } catch (_: IllegalArgumentException) {
                complete(null)
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun NsdServiceInfo.addressesFor(fingerprint: CertificateFingerprint): List<CiemniaAddress> {
    val hosts = if (Build.VERSION.SDK_INT >= 34) hostAddresses else listOfNotNull(host)
    return matchingCiemniaAddresses(
        fingerprint,
        attributes["id"]?.toString(Charsets.US_ASCII),
        attributes["v"]?.toString(Charsets.US_ASCII),
        port,
        hosts,
    )
}

internal fun matchingCiemniaAddresses(
    fingerprint: CertificateFingerprint,
    advertisedId: String?,
    advertisedVersion: String?,
    port: Int,
    hosts: List<InetAddress>,
): List<CiemniaAddress> {
    if (advertisedId != fingerprint.ciemniaId || (advertisedVersion?.toIntOrNull() ?: 0) < 1) return emptyList()
    // The pinned hello checks the version because TXT records are unauthenticated.
    return hosts.mapNotNull { CiemniaAddress.from(it, port) }.distinct()
}
