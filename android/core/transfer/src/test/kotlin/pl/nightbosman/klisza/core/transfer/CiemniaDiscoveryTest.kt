package pl.nightbosman.klisza.core.transfer

import java.net.InetAddress
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CiemniaDiscoveryTest {
    private val fingerprint = requireNotNull(CertificateFingerprint.fromHex("a".repeat(64)))
    private val online = CiemniaNetworkState(wifiConnected = true, vpnActive = false, localNetworkAllowed = true)
    private val discovered = CiemniaAddress.parse("10.0.0.1:50853")!!
    private val last = CiemniaAddress.parse("10.0.0.2:50851")!!
    private val qr = CiemniaAddress.parse("10.0.0.3:50851")!!
    private val manual = CiemniaAddress.parse("10.0.0.4:50856")!!

    @Test
    fun candidatesUseTheirOwnPortsAndDuplicatesAreSkipped() = runBlocking {
        val addresses = CiemniaAddresses(listOf(discovered), last, listOf(last, qr), manual)
        val checked = mutableListOf<CiemniaAddress>()
        val result = connectInDiscoveryOrder(online, addresses) {
            checked += it
            CiemniaConnection.Failed(if (it == manual) ErrorCode.S2 else ErrorCode.N4)
        }
        assertEquals(listOf(discovered, last, qr, manual), checked)
        assertEquals(CiemniaConnection.Failed(ErrorCode.S2), result)
    }

    @Test
    fun certificateMismatchAbortsBeforeTryingFallback() = runBlocking {
        val checked = mutableListOf<CiemniaAddress>()
        val result = connectInDiscoveryOrder(online, CiemniaAddresses(listOf(discovered), last)) {
            checked += it
            CiemniaConnection.Failed(ErrorCode.S1)
        }
        assertEquals(listOf(discovered), checked)
        assertEquals(CiemniaConnection.Failed(ErrorCode.S1), result)
    }

    @Test
    fun networkConditionsDistinguishNoWifiPermissionNoAddressAndVpn() = runBlocking {
        val savedAddress = CiemniaAddresses(lastSuccessful = last)
        suspend fun check(state: CiemniaNetworkState, addresses: CiemniaAddresses) =
            connectInDiscoveryOrder(state, addresses) { CiemniaConnection.Failed(ErrorCode.N4) }

        assertEquals(CiemniaConnection.Failed(ErrorCode.N1), check(online.copy(wifiConnected = false), savedAddress))
        assertEquals(CiemniaConnection.Failed(ErrorCode.A3), check(online.copy(localNetworkAllowed = false), savedAddress))
        assertEquals(CiemniaConnection.Failed(ErrorCode.N3), check(online, CiemniaAddresses()))
        assertEquals(CiemniaConnection.Failed(ErrorCode.N4), check(online, savedAddress))
        assertEquals(CiemniaConnection.Failed(ErrorCode.N2), check(online.copy(vpnActive = true), savedAddress))

        val connected = CiemniaConnection.Connected(last, CiemniaHello(1, fingerprint.ciemniaId, "Ciemnia", "test", false), null)
        assertEquals(connected, connectInDiscoveryOrder(online.copy(vpnActive = true), savedAddress) { connected })
    }

    @Test
    fun txtFingerprintSelectsOnlyThePairedServiceWithLocalIpv4AndItsAdvertisedPort() {
        val hosts = listOf(discovered.ipv4, discovered.ipv4, InetAddress.getByAddress(ByteArray(16)))
        assertEquals(listOf(discovered), matchingCiemniaAddresses(fingerprint, fingerprint.ciemniaId, "1", discovered.port, hosts))
        assertEquals(listOf(discovered), matchingCiemniaAddresses(fingerprint, fingerprint.ciemniaId, "2", discovered.port, hosts))
        assertTrue(matchingCiemniaAddresses(fingerprint, "b".repeat(16), "1", discovered.port, hosts).isEmpty())
        assertTrue(matchingCiemniaAddresses(fingerprint, fingerprint.ciemniaId, null, discovered.port, hosts).isEmpty())
        assertTrue(matchingCiemniaAddresses(fingerprint, fingerprint.ciemniaId, "1", 0, hosts).isEmpty())
        assertNull(CiemniaAddress.parse("10.0.0.1"))
        assertNull(CiemniaAddress.parse("example.test:50850"))
    }

    @Test
    fun foregroundOrQueuedWorkKeepsDiscoveryActiveForThePairedReceiver() = runBlocking {
        withTimeout(5_000) {
            val foreground = MutableStateFlow(false)
            val queue = MutableStateFlow(false)
            val pin = MutableStateFlow<CertificateFingerprint?>(fingerprint)
            val scans = Channel<Boolean>(Channel.UNLIMITED)
            val observed = Channel<List<CiemniaAddress>>(Channel.UNLIMITED)
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                observeCiemnia(foreground, queue, pin) {
                    flow {
                        scans.send(true)
                        emit(listOf(last))
                        try { awaitCancellation() } finally { scans.trySend(false) }
                    }
                }.collect { observed.send(it) }
            }
            assertTrue(observed.receive().isEmpty())
            assertFalse(scans.tryReceive().isSuccess)
            foreground.value = true
            assertTrue(scans.receive())
            assertEquals(listOf(last), observed.receive())
            foreground.value = false
            assertFalse(scans.receive())
            assertTrue(observed.receive().isEmpty())
            queue.value = true
            assertTrue(scans.receive())
            assertEquals(listOf(last), observed.receive())
            pin.value = null
            assertFalse(scans.receive())
            assertTrue(observed.receive().isEmpty())
            collector.cancelAndJoin()
        }
    }
}
