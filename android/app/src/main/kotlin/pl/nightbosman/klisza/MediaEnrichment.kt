package pl.nightbosman.klisza

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.data.SourceAppRepository
import pl.nightbosman.klisza.core.media.MediaContentReader
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class MediaEnrichment(private val database: MediaIndex, resolver: ContentResolver,
    private val sourceApps: SourceAppRepository, private val requireAccess: () -> Unit = {}) {
    private val reader = MediaContentReader(resolver, EnrichmentDispatcher.io)
    private val store = MediaEnrichmentStore(database)

    suspend fun enrich(mediaId: String, uri: Uri): Boolean {
        val snapshot = database.media().item(mediaId) ?: return false
        return enrich(snapshot, uri)
    }

    suspend fun enrich(snapshot: MediaItemEntity, uri: Uri): Boolean {
        val mediaId = snapshot.mediaId
        if (snapshot.enrichmentVersion >= MediaEnrichmentStore.VERSION) return false
        if (snapshot.isMissing || snapshot.isPrivate || database.metadata().trash(mediaId) != null) return false
        requireAccess()
        if (snapshot.enrichmentVersion >= MediaEnrichmentStore.PREVIEW_VERSION) {
            if (snapshot.mediaType == MediaType.IMAGE) {
                val image = reader.readCleanerImage(uri, snapshot.enrichmentVersion < MediaEnrichmentStore.SIMILARITY_VERSION)
                currentCoroutineContext().ensureActive()
                requireAccess()
                return store.applyCleanerImageMetadata(snapshot, image.perceptualHash, image.hasExif, image.cameraModel,
                    image.meanBrightness, image.laplacianVariance)
            }
            val stats = reader.readStats(uri, snapshot.mediaType)
            currentCoroutineContext().ensureActive()
            requireAccess()
            return store.applyVideoStats(snapshot, stats.videoFrameRate)
        }
        val result = reader.read(uri, snapshot.mediaType)
        SourceAppPolicy.sourceApp(snapshot.displayName, snapshot.ownerPackageName)?.let { sourceApps.resolve(it) }
        currentCoroutineContext().ensureActive()
        requireAccess()
        return store.apply(snapshot, result.detectedFormat, result.dimensions, result.thumbHash,
            result.exifTakenAtMs, complete = true, isAnimated = result.isAnimated,
            isMotionPhoto = result.isMotionPhoto, isHdr = result.isHdr,
            cameraModel = result.stats.cameraModel, videoFrameRate = result.stats.videoFrameRate,
            perceptualHash = result.cleanerImage?.perceptualHash, hasExif = result.cleanerImage?.hasExif == true,
            meanBrightness = result.cleanerImage?.meanBrightness, laplacianVariance = result.cleanerImage?.laplacianVariance)
    }
}
