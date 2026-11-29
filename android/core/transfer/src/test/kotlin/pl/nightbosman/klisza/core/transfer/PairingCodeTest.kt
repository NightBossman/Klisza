package pl.nightbosman.klisza.core.transfer

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingCodeTest {
    @Test
    fun decodesTheWireFormatAndKeepsAddressOrder() {
        val code = requireNotNull(PairingCode.parse(testPairingCode()))
        assertEquals("Ciemnia & Łódź + PC", code.name)
        assertEquals(1, code.protocolVersion)
        assertEquals("0".repeat(64), code.fingerprint.hex)
        assertEquals(listOf("10.3.2.1", "192.168.1.2"),
            code.addresses.map { it.ipv4.hostAddress })
        assertEquals(listOf(50851, 50851), code.addresses.map { it.port })
    }

    @Test
    fun rejectsAmbiguousOrInvalidCodes() {
        val valid = testPairingCode()
        for (invalid in listOf(
            valid.replace("ciemnia://pair", "https://pair"),
            valid.replace("ciemnia://pair", "ciemnia://other@pair"),
            valid.replace("pair?", "pair/path?"),
            "$valid&v=2",
            "$valid#fragment",
            valid.replace("p=50851", "p=65536"),
            valid.replace("10.3.2.1", "192.0.2.32"),
            valid.replace("10.3.2.1", "localhost"),
            valid.replace("n=Ciemnia", "n=%00Ciemnia"),
            valid.replace("t=${testToken(16)}", "t=${testToken(16).dropLast(1)}B"),
            valid.replace("f=${testToken(32)}", "f=${testToken(31)}"),
        )) {
            assertNull(PairingCode.parse(invalid))
        }
    }
}

internal fun testToken(bytes: Int): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(bytes))

internal fun testPairingCode(fingerprint: String = testToken(32)): String =
    "ciemnia://pair?v=1&h=10.3.2.1,192.168.1.2,10.3.2.1&p=50851&t=${testToken(16)}" +
        "&f=$fingerprint&n=Ciemnia%20%26%20%C5%81%C3%B3d%C5%BA%20%2B%20PC"
