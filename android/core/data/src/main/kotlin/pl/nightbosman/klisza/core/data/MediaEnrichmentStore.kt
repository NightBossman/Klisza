package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.nightbosman.klisza.core.model.DatePolicy
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.DetectedFormat
import pl.nightbosman.klisza.core.model.MediaDimensions
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class MediaEnrichmentStore(private val database: MediaIndex,
    private val datePolicy: () -> DatePolicy = { DatePolicy(Instant.now(), ZoneId.systemDefault()) }) {
    suspend fun apply(snapshot: MediaItemEntity, format: DetectedFormat?,
        dimensions: MediaDimensions?, thumbHash: ByteArray?, exifTakenAtMs: Long? = null,
        complete: Boolean = false, isAnimated: Boolean = false, isMotionPhoto: Boolean = false,
        isHdr: Boolean = false, cameraModel: String? = null, videoFrameRate: Int? = null,
        perceptualHash: Long? = null, hasExif: Boolean = false,
        meanBrightness: Double? = null, laplacianVariance: Double? = null): Boolean =
        update(snapshot) { current ->
            val size = MediaDimensions(current.width, current.height).fillMissing(dimensions)
            val policy = datePolicy()
            val name = FileNameParser.parse(current.displayName)
            val exif = if (complete) exifTakenAtMs else current.exifTakenAtMs
            val date = policy.resolve(exif, current.mediaStoreTakenAtMs, name, current.modifiedAtMs, DatePolicy.downloadedAtMs(
                current.path, current.displayName, current.ownerPackageName, current.addedAtMs, current.modifiedAtMs))
            current.copy(
                width = size.width, height = size.height,
                rotationDegrees = dimensions?.rotationDegrees ?: current.rotationDegrees,
                detectedFormat = format?.name ?: current.detectedFormat,
                sourceApp = SourceAppPolicy.sourceApp(current.displayName, current.ownerPackageName),
                thumbHash = thumbHash ?: current.thumbHash,
                exifTakenAtMs = exif,
                fileNameTakenAtMs = if (complete) policy.fileNameTakenAtMs(name) else current.fileNameTakenAtMs,
                takenAt = if (complete) date.takenAt else current.takenAt,
                takenAtHasTime = if (complete) date.hasTime else current.takenAtHasTime,
                isSuspiciousDate = if (complete) date.isSuspiciousDate else current.isSuspiciousDate,
                enrichmentVersion = if (complete) VERSION else current.enrichmentVersion,
                isAnimated = if (complete) isAnimated else current.isAnimated,
                isMotionPhoto = if (complete) isMotionPhoto else current.isMotionPhoto,
                isHdr = if (complete) isHdr else current.isHdr,
                cameraModel = if (complete) cameraModel else current.cameraModel,
                videoFrameRate = if (complete) videoFrameRate else current.videoFrameRate,
                perceptualHash = if (complete) perceptualHash else current.perceptualHash,
                hasExif = if (complete) hasExif else current.hasExif,
                meanBrightness = if (complete) meanBrightness else current.meanBrightness,
                laplacianVariance = if (complete) laplacianVariance else current.laplacianVariance,
            )
        }

    suspend fun applyVideoStats(snapshot: MediaItemEntity, videoFrameRate: Int?): Boolean =
        update(snapshot) { it.copy(videoFrameRate = videoFrameRate, enrichmentVersion = VERSION) }

    suspend fun applyCleanerImageMetadata(snapshot: MediaItemEntity, perceptualHash: Long?, hasExif: Boolean,
        cameraModel: String?, meanBrightness: Double?, laplacianVariance: Double?): Boolean = update(snapshot) {
        val hasSimilarity = it.enrichmentVersion >= SIMILARITY_VERSION
        it.copy(perceptualHash = if (hasSimilarity) it.perceptualHash else perceptualHash,
            hasExif = if (hasSimilarity) it.hasExif else hasExif, enrichmentVersion = VERSION,
            cameraModel = if (it.enrichmentVersion < STATS_VERSION) cameraModel else it.cameraModel,
            meanBrightness = meanBrightness, laplacianVariance = laplacianVariance)
    }

    suspend fun applyContentHash(snapshot: MediaItemEntity, contentHash: String): Boolean =
        update(snapshot) { it.copy(contentHash = contentHash) }

    suspend fun applyContentHashes(updates: List<Pair<MediaItemEntity, String>>): Boolean {
        if (updates.isEmpty()) return true
        return database.withTransaction {
            var allApplied = true
            val batch = ArrayList<MediaItemEntity>(updates.size)
            for ((snapshot, contentHash) in updates) {
                currentCoroutineContext().ensureActive()
                val current = database.media().item(snapshot.mediaId)
                if (current == null || !sameFile(current, snapshot) || current.isMissing || current.isPrivate ||
                    database.metadata().trash(current.mediaId) != null) {
                    allApplied = false
                    continue
                }
                batch.add(current.copy(contentHash = contentHash))
            }
            if (batch.isNotEmpty()) database.media().updateItems(batch)
            allApplied
        }
    }

    private suspend fun update(snapshot: MediaItemEntity, change: (MediaItemEntity) -> MediaItemEntity): Boolean = database.withTransaction {
        currentCoroutineContext().ensureActive()
        val current = database.media().item(snapshot.mediaId) ?: return@withTransaction false
        if (!sameFile(current, snapshot) || current.isMissing || current.isPrivate ||
            database.metadata().trash(current.mediaId) != null) return@withTransaction false
        database.media().updateItems(listOf(change(current)))
        true
    }

    companion object {
        const val PREVIEW_VERSION = 2
        const val STATS_VERSION = 3
        const val SIMILARITY_VERSION = 4
        const val VERSION = 5
    }

    private fun sameFile(a: MediaItemEntity, b: MediaItemEntity) = a.volumeName == b.volumeName &&
        a.mediaStoreId == b.mediaStoreId && a.path == b.path && a.displayName == b.displayName &&
        a.generationModified == b.generationModified && a.modifiedAtMs == b.modifiedAtMs &&
        a.sizeBytes == b.sizeBytes && a.mediaType == b.mediaType && a.mimeType == b.mimeType &&
        a.ownerPackageName == b.ownerPackageName
}
