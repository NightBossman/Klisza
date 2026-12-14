package pl.nightbosman.klisza.core.model

data class GridMediaItem(val mediaId: String, val volumeName: String, val mediaStoreId: Long?,
    val path: String, val displayName: String, val mediaType: MediaType, val sizeBytes: Long,
    val generationModified: Long, val modifiedAtMs: Long, val takenAt: Long?, val durationMs: Long?,
    val thumbHash: ByteArray? = null, val mimeType: String = "", val detectedFormat: String? = null,
    val isFavorite: Boolean = false, val isOnPc: Boolean = false,
    val isAnimated: Boolean = false, val isMotionPhoto: Boolean = false, val isHdr: Boolean = false,
    val width: Int = 0, val height: Int = 0) {
    val pixelArea: Long get() = width.toLong() * height
    override fun equals(other: Any?): Boolean = this === other || (other is GridMediaItem &&
        mediaId == other.mediaId && volumeName == other.volumeName && mediaStoreId == other.mediaStoreId &&
        path == other.path && displayName == other.displayName && mediaType == other.mediaType &&
        sizeBytes == other.sizeBytes && generationModified == other.generationModified &&
        modifiedAtMs == other.modifiedAtMs && takenAt == other.takenAt && durationMs == other.durationMs &&
        thumbHash.contentEquals(other.thumbHash) && mimeType == other.mimeType && detectedFormat == other.detectedFormat &&
        isFavorite == other.isFavorite && isOnPc == other.isOnPc && isAnimated == other.isAnimated &&
        isMotionPhoto == other.isMotionPhoto && isHdr == other.isHdr && width == other.width && height == other.height)

    override fun hashCode(): Int = 31 * mediaId.hashCode() + thumbHash.contentHashCode()
}
