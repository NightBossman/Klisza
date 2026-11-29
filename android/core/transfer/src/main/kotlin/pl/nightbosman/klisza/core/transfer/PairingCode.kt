package pl.nightbosman.klisza.core.transfer

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.util.UUID

class PairingCode private constructor(
    internal val protocolVersion: Int,
    val name: String,
    internal val fingerprint: CertificateFingerprint,
    internal val addresses: List<CiemniaAddress>,
    internal val pairingToken: String,
) {
    companion object {
        fun parse(value: String): PairingCode? {
            if (value.length > 4096) return null
            val uri = try {
                URI(value)
            } catch (_: URISyntaxException) {
                return null
            }
            if (uri.scheme != "ciemnia" || uri.rawAuthority != "pair" ||
                !uri.rawPath.isNullOrEmpty() || uri.rawFragment != null
            ) return null
            val parameters = mutableMapOf<String, String>()
            for (part in uri.rawQuery?.split('&') ?: return null) {
                val separator = part.indexOf('=')
                if (separator <= 0) return null
                val key = part.substring(0, separator)
                val decoded = URLDecoder.decode(part.substring(separator + 1).replace("+", "%2B"), Charsets.UTF_8)
                if (parameters.put(key, decoded) != null) return null
            }
            val version = parameters["v"]?.toIntOrNull() ?: return null
            val port = parameters["p"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val addresses = parameters["h"]?.split(',')?.map { host ->
                CiemniaAddress.parse("$host:$port") ?: return null
            }?.distinct() ?: return null
            val token = parameters["t"]?.takeIf { decodeBase64Url(it, 16) != null } ?: return null
            val fingerprint = parameters["f"]?.let(CertificateFingerprint::fromPairingCode) ?: return null
            val name = parameters["n"]?.takeIf(::validDeviceName) ?: return null
            return PairingCode(version, name, fingerprint, addresses, token)
        }
    }
}

internal fun validDeviceName(name: String): Boolean =
    name.isNotBlank() && name.toByteArray().size <= 1024 && name.none { it.isISOControl() || it == '\uFFFD' }

class PairedDevice internal constructor(
    val fingerprint: CertificateFingerprint,
    val name: String,
    val appVersion: String,
    val addresses: CiemniaAddresses,
    internal val credentials: DeviceCredentials,
) {
    val deviceId: UUID get() = credentials.deviceId
    val ciemniaId: String get() = fingerprint.ciemniaId

    internal fun withLastSuccessful(address: CiemniaAddress) =
        PairedDevice(fingerprint, name, appVersion, addresses.copy(lastSuccessful = address), credentials)
}

sealed interface PairingResult {
    data class Paired(val device: PairedDevice) : PairingResult
    data class Failed(val code: ErrorCode) : PairingResult
}
