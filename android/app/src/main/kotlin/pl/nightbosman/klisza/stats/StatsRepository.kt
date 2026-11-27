package pl.nightbosman.klisza.stats

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.StatsMedia
import pl.nightbosman.klisza.core.files.SystemFolderHiding

internal class StatsRepository(private val index: MediaIndex, private val systemHiding: SystemFolderHiding? = null) {
    fun observe(includeHidden: Boolean, allFiles: Boolean, retentionDays: Int?) =
        combine(index.media().observeStatsMedia(includeHidden).map { rows ->
            val available = rows.mapNotNull { it.resolveStatsMedia(systemHiding.takeIf { allFiles }) }
            val counts = stats(available.map { it.media })
            val recordIds = (counts.photoRecords + counts.videoRecords).mapTo(HashSet()) { it.media.item.mediaId }
            counts to available.mapNotNull { entry ->
                entry.localUri?.takeIf { entry.media.item.mediaId in recordIds }
                    ?.let { entry.media.item.mediaId to it }
            }.toMap()
        }, index.metadata().observeStatsTrash().map { statsTrash(it, retentionDays) }) { (gallery, localUris), trash ->
            StatsSnapshot(gallery, trash, localUris)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun observeItem(mediaId: String, includeHidden: Boolean, allFiles: Boolean) =
        index.media().observeStatsItem(mediaId, includeHidden)
            .map { it?.resolveStatsMedia(systemHiding.takeIf { allFiles }) }.distinctUntilChanged().flowOn(Dispatchers.IO)
}

internal data class StatsSnapshot(val gallery: Stats, val trash: StatsTrash, val localUris: Map<String, Uri>)

internal data class ResolvedStatsMedia(val media: StatsMedia, val localUri: Uri? = null)

internal fun StatsMedia.resolveStatsMedia(systemHiding: SystemFolderHiding?): ResolvedStatsMedia? =
    if (systemHidden) systemHiding?.indexedMediaUri(item.volumeName, item.path, item.sizeBytes)
        ?.let { ResolvedStatsMedia(this, it) }
    else ResolvedStatsMedia(this)
