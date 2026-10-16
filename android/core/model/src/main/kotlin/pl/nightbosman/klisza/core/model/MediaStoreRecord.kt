package pl.nightbosman.klisza.core.model

data class MediaStoreRecord(
    val id: Long,
    val path: String,
    val displayName: String,
    val mediaType: MediaType,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val rotationDegrees: Int = 0,
    val durationMs: Long? = null,
    val takenAtMs: Long? = null,
    val modifiedAtMs: Long,
    val addedAtMs: Long? = null,
    val generation: Long,
    val ownerPackageName: String? = null,
)

data class MediaStoreVersion(val version: String, val generation: Long)

interface MediaStoreSource {
    suspend fun volumes(): Set<String>
    suspend fun version(volume: String): MediaStoreVersion
    suspend fun readChanges(volume: String, after: Long?, through: Long,
        consume: suspend (List<MediaStoreRecord>) -> Unit)
    suspend fun presentIds(volume: String): Set<Long>
}
