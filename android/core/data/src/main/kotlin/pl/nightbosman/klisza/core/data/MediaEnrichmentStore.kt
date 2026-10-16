package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import pl.nightbosman.klisza.core.model.DetectedFormat
import pl.nightbosman.klisza.core.model.MediaDimensions
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class MediaEnrichmentStore(private val database: MediaIndex) {
    suspend fun apply(snapshot: MediaItemEntity, format: DetectedFormat?,
        dimensions: MediaDimensions?, thumbHash: ByteArray?): Boolean = database.withTransaction {
        val current = database.media().item(snapshot.mediaId) ?: return@withTransaction false
        if (!sameFile(current, snapshot) || current.isMissing || current.isPrivate ||
            database.metadata().trash(current.mediaId) != null) return@withTransaction false
        val size = MediaDimensions(current.width, current.height).fillMissing(dimensions)
        database.media().putItems(listOf(current.copy(
            width = size.width, height = size.height,
            rotationDegrees = dimensions?.rotationDegrees ?: current.rotationDegrees,
            detectedFormat = format?.name ?: current.detectedFormat,
            sourceApp = SourceAppPolicy.sourceApp(current.displayName, current.ownerPackageName),
            thumbHash = thumbHash ?: current.thumbHash,
        )))
        true
    }

    private fun sameFile(a: MediaItemEntity, b: MediaItemEntity) = a.volumeName == b.volumeName &&
        a.mediaStoreId == b.mediaStoreId && a.path == b.path && a.displayName == b.displayName &&
        a.generationModified == b.generationModified && a.modifiedAtMs == b.modifiedAtMs &&
        a.sizeBytes == b.sizeBytes && a.mediaType == b.mediaType && a.mimeType == b.mimeType &&
        a.ownerPackageName == b.ownerPackageName
}
