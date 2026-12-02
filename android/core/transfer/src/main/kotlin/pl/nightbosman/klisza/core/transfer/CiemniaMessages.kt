package pl.nightbosman.klisza.core.transfer

import java.util.UUID
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add

data class CiemniaHello(
    val protocolVersion: Int,
    val ciemniaId: String,
    val name: String,
    val appVersion: String,
    val pairingOpen: Boolean,
)

enum class SubfolderLayout { NONE, YEAR_MONTH, YEAR_MONTH_DAY, BY_ALBUM }

data class CiemniaStatus(
    val receiving: Boolean,
    val saveRootDisplay: String,
    val freeBytes: Long,
    val subfolderLayout: SubfolderLayout,
    val maxFileBytes: Long,
    val maxParallelUploads: Int,
    val chunkMaxBytes: Long,
    val appVersion: String,
)

internal fun readHello(body: ByteArray, expectedId: String): CiemniaHello {
    val json = readObject(body) ?: throw ProtocolFailure()
    val version = json.required("protocolVersion", JsonPrimitive::intOrNull)
    if (version != PROTOCOL_VERSION) throw ProtocolFailure(ErrorCode.S3)
    val ciemniaId = json.requiredText("ciemniaId")
    if (ciemniaId != expectedId) throw ProtocolFailure(ErrorCode.S1)
    return CiemniaHello(
        version,
        ciemniaId,
        json.requiredText("name"),
        json.requiredText("appVersion"),
        json.required("pairingOpen", JsonPrimitive::booleanOrNull),
    )
}

internal fun readStatus(body: ByteArray): CiemniaStatus {
    val json = readObject(body) ?: throw ProtocolFailure()
    val layout = json.requiredText("subfolderLayout")
    return CiemniaStatus(
        json.required("receiving", JsonPrimitive::booleanOrNull),
        json.requiredText("saveRootDisplay"),
        json.required("freeBytes") { it.longOrNull?.takeIf { bytes -> bytes >= 0 } },
        SubfolderLayout.entries.firstOrNull { it.name == layout } ?: throw ProtocolFailure(),
        json.required("maxFileBytes") { it.longOrNull?.takeIf { bytes -> bytes >= 0 } },
        json.required("maxParallelUploads") { it.intOrNull?.takeIf { count -> count > 0 } },
        json.required("chunkMaxBytes") { it.longOrNull?.takeIf { bytes -> bytes > 0 } },
        json.requiredText("appVersion"),
    )
}

internal fun presenceRequest(sha256: String): ByteArray = presenceRequest(listOf(sha256))

internal fun presenceRequest(hashes: List<String>): ByteArray = buildJsonObject {
    putJsonArray("sha256") { hashes.forEach { add(it) } }
    put("checkPresence", true)
}.toString().encodeToByteArray()

internal fun readPresence(body: ByteArray, sha256: String): Boolean {
    val items = readObject(body)?.get("items") as? JsonArray ?: throw ProtocolFailure()
    val item = items.singleOrNull() as? JsonObject ?: throw ProtocolFailure()
    if (item.requiredText("sha256") != sha256) throw ProtocolFailure()
    return item.required("present", JsonPrimitive::booleanOrNull)
}

internal fun readPresentReceiptPaths(body: ByteArray, hashes: Set<String>): Map<String, String> {
    val items = readObject(body)?.get("items") as? JsonArray ?: throw ProtocolFailure()
    val seen = mutableSetOf<String>()
    val paths = mutableMapOf<String, String>()
    for (element in items) {
        val item = element as? JsonObject ?: throw ProtocolFailure()
        val hash = item.requiredText("sha256")
        if (hash !in hashes || !seen.add(hash)) throw ProtocolFailure()
        if (!item.required("present", JsonPrimitive::booleanOrNull)) continue
        if (!item.required("known", JsonPrimitive::booleanOrNull)) throw ProtocolFailure()
        val relativePaths = item["relativePaths"] as? JsonArray ?: throw ProtocolFailure()
        val path = (relativePaths.firstOrNull() as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }
            ?: throw ProtocolFailure()
        paths[hash] = path.content
    }
    if (seen != hashes) throw ProtocolFailure()
    return paths
}

internal fun renameAlbumRequest(newName: String): ByteArray =
    buildJsonObject { put("newName", newName) }.toString().encodeToByteArray()

internal fun readAlbumRenamed(body: ByteArray): Boolean {
    val result = readObject(body) ?: throw ProtocolFailure()
    val renamed = result.required("renamed", JsonPrimitive::booleanOrNull)
    if (renamed) result.requiredText("relativeFolder") else {
        if (result.requiredText("reason") != "NOT_MAPPED") throw ProtocolFailure()
    }
    return renamed
}

internal fun pairingRequest(token: String, id: UUID, name: String, version: String): ByteArray =
    buildJsonObject {
        put("pairingToken", token)
        put("deviceId", id.toString())
        put("deviceName", name)
        put("kliszaVersion", version)
    }.toString().encodeToByteArray()

internal fun readPairing(
    body: ByteArray, code: PairingCode, id: UUID, address: CiemniaAddress,
): PairedDevice {
    val json = readObject(body) ?: throw ProtocolFailure()
    if (json.requiredText("ciemniaId") != code.fingerprint.ciemniaId) throw ProtocolFailure(ErrorCode.S1)
    val name = json.requiredText("name").takeIf(::validDeviceName) ?: throw ProtocolFailure()
    val version = json.requiredText("appVersion")
    val token = json.requiredText("deviceToken")
    if (decodeBase64Url(token, 32) == null) throw ProtocolFailure()
    return PairedDevice(code.fingerprint, name, version,
        CiemniaAddresses(lastSuccessful = address, fromPairing = code.addresses), DeviceCredentials(id, token))
}

internal fun readWireErrorCode(body: ByteArray): String? {
    val error = readObject(body)?.get("error") as? JsonObject
    return (error?.get("code") as? JsonPrimitive)?.takeIf { it.isString }?.content
}

internal fun readObject(body: ByteArray): JsonObject? = try {
    Json.parseToJsonElement(body.decodeToString(throwOnInvalidSequence = true)) as? JsonObject
} catch (_: SerializationException) {
    null
} catch (_: java.nio.charset.CharacterCodingException) {
    null
}

internal fun JsonObject.requiredText(name: String): String =
    (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw ProtocolFailure()

internal fun <T> JsonObject.required(name: String, parse: (JsonPrimitive) -> T?): T =
    (get(name) as? JsonPrimitive)?.takeUnless { it.isString }?.let(parse) ?: throw ProtocolFailure()
