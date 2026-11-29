package pl.nightbosman.klisza.core.transfer

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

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

internal fun readWireErrorCode(body: ByteArray): String? {
    val error = readObject(body)?.get("error") as? JsonObject
    return (error?.get("code") as? JsonPrimitive)?.takeIf { it.isString }?.content
}

private fun readObject(body: ByteArray): JsonObject? = try {
    Json.parseToJsonElement(body.decodeToString(throwOnInvalidSequence = true)) as? JsonObject
} catch (_: SerializationException) {
    null
} catch (_: java.nio.charset.CharacterCodingException) {
    null
}

private fun JsonObject.requiredText(name: String): String =
    (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw ProtocolFailure()

private fun <T> JsonObject.required(name: String, parse: (JsonPrimitive) -> T?): T =
    (get(name) as? JsonPrimitive)?.takeUnless { it.isString }?.let(parse) ?: throw ProtocolFailure()
