package pl.nightbosman.klisza

import android.content.ContentResolver
import android.net.Uri
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.SourceAppRepository
import pl.nightbosman.klisza.core.media.MediaContentReader
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class MediaEnrichment(private val database: MediaIndex, resolver: ContentResolver,
    private val sourceApps: SourceAppRepository) {
    private val reader = MediaContentReader(resolver)
    private val store = MediaEnrichmentStore(database)

    suspend fun enrich(mediaId: String, uri: Uri): Boolean {
        val snapshot = database.media().item(mediaId) ?: return false
        if (snapshot.isMissing || snapshot.isPrivate || database.metadata().trash(mediaId) != null) return false
        val result = reader.read(uri, snapshot.mediaType)
        SourceAppPolicy.sourceApp(snapshot.displayName, snapshot.ownerPackageName)?.let { sourceApps.resolve(it) }
        return store.apply(snapshot, result.detectedFormat, result.dimensions, result.thumbHash)
    }
}
