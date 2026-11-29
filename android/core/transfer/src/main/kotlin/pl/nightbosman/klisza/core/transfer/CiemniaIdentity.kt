package pl.nightbosman.klisza.core.transfer

import java.net.Inet4Address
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
    }
}

data class CiemniaAddress(val ipv4: Inet4Address, val port: Int) {
    init {
        require(port in 1..65535)
        require(ipv4.isSiteLocalAddress || ipv4.isLinkLocalAddress || ipv4.isLoopbackAddress)
    }
}

class DeviceCredentials(internal val deviceId: UUID, internal val deviceToken: String) {
    init {
        require(deviceId.version() == 4 && deviceId.variant() == 2)
        require(deviceToken.matches(Regex("[A-Za-z0-9_-]{43}")))
        val decoded = Base64.getUrlDecoder().decode(deviceToken)
        require(Base64.getUrlEncoder().withoutPadding().encodeToString(decoded) == deviceToken)
    }
}
