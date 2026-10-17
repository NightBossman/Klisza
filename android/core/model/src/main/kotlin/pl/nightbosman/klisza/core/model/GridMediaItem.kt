package pl.nightbosman.klisza.core.model

data class GridMediaItem(val mediaId: String, val volumeName: String, val mediaStoreId: Long?,
    val path: String, val displayName: String, val mediaType: MediaType, val sizeBytes: Long,
    val generationModified: Long, val modifiedAtMs: Long, val takenAt: Long?, val durationMs: Long?)
