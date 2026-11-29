package pl.nightbosman.klisza.core.transfer

import java.net.Inet4Address
import java.net.InetAddress
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

class CertificateFingerprint private constructor(val hex: String) {
    val ciemniaId: String get() = hex.take(16)

    internal fun matches(certificateDer: ByteArray): Boolean {
        val actual = MessageDigest.getInstance("SHA-256").digest(certificateDer)
        val expected = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return MessageDigest.isEqual(expected, actual)
    }

    override fun equals(other: Any?): Boolean = other is CertificateFingerprint && hex == other.hex
    override fun hashCode(): Int = hex.hashCode()

    companion object {
        fun fromHex(hex: String): CertificateFingerprint? =
            hex.takeIf { it.matches(Regex("[0-9a-f]{64}")) }?.let(::CertificateFingerprint)

        internal fun fromPairingCode(value: String): CertificateFingerprint? =
            decodeBase64Url(value, 32)?.let { bytes ->
                CertificateFingerprint(bytes.joinToString("") { "%02x".format(it) })
            }
    }
}

data class CiemniaAddress(val ipv4: Inet4Address, val port: Int) {
    init {
        require(port in 1..65535)
        require(ipv4.isSiteLocalAddress || ipv4.isLinkLocalAddress || ipv4.isLoopbackAddress)
    }

    companion object {
        fun parse(value: String): CiemniaAddress? {
            val parts = value.trim().split(':', limit = 2)
            val port = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val octets = parts[0].split('.')
            if (octets.size != 4) return null
            val bytes = octets.map { octet ->
                if (octet.isEmpty() || octet.any { it !in '0'..'9' }) return null
                octet.toIntOrNull()?.takeIf { it in 0..255 }?.toByte() ?: return null
            }.toByteArray()
            return from(InetAddress.getByAddress(bytes), port)
        }

        internal fun from(address: InetAddress, port: Int): CiemniaAddress? {
            if (address !is Inet4Address || port !in 1..65535) return null
            if (!address.isSiteLocalAddress && !address.isLinkLocalAddress) return null
            return CiemniaAddress(address, port)
        }
    }
}

class DeviceCredentials(internal val deviceId: UUID, internal val deviceToken: String) {
    init {
        require(deviceId.version() == 4 && deviceId.variant() == 2)
        require(decodeBase64Url(deviceToken, 32) != null)
    }
}

internal fun decodeBase64Url(value: String, bytes: Int): ByteArray? {
    if (value.length != (bytes * 8 + 5) / 6) return null
    val decoded = try {
        Base64.getUrlDecoder().decode(value)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return decoded.takeIf { Base64.getUrlEncoder().withoutPadding().encodeToString(it) == value }
}
