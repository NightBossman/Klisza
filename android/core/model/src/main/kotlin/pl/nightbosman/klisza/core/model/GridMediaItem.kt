package pl.nightbosman.klisza.core.model

data class GridMediaItem(val mediaId: String, val volumeName: String, val mediaStoreId: Long?,
    val path: String, val displayName: String, val mediaType: MediaType, val sizeBytes: Long,
    val generationModified: Long, val modifiedAtMs: Long, val takenAt: Long?, val durationMs: Long?,
    val thumbHash: ByteArray? = null) {
    override fun equals(other: Any?): Boolean = other is GridMediaItem &&
        mediaId == other.mediaId && volumeName == other.volumeName && mediaStoreId == other.mediaStoreId &&
        path == other.path && displayName == other.displayName && mediaType == other.mediaType &&
        sizeBytes == other.sizeBytes && generationModified == other.generationModified &&
        modifiedAtMs == other.modifiedAtMs && takenAt == other.takenAt && durationMs == other.durationMs &&
        thumbHash.contentEquals(other.thumbHash)

    override fun hashCode(): Int = 31 * mediaId.hashCode() + thumbHash.contentHashCode()
}
