package pl.nightbosman.klisza.stats

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.StatsMedia
import pl.nightbosman.klisza.core.data.StatsGalleryMedia
import pl.nightbosman.klisza.core.files.SystemFolderHiding
import pl.nightbosman.klisza.throttleLatest
import java.time.ZoneId

internal class StatsRepository(private val index: MediaIndex, private val systemHiding: SystemFolderHiding? = null) {
    fun observe(includeHidden: Boolean, allFiles: Boolean, retentionDays: Int?, zone: ZoneId) =
        combine(index.media().observeStatsMedia(includeHidden).throttleLatest(INDEX_UPDATE_PERIOD_MS).map { rows ->
            val localUris = mutableMapOf<String, Uri>()
            val available = rows.filter { row ->
                val resolved = row.record.resolveStatsMedia(systemHiding.takeIf { allFiles }) ?: return@filter false
                resolved.localUri?.let { localUris[row.record.item.mediaId] = it }
                true
            }
            val counts = stats(available.map { it.record })
            val recordIds = (counts.photoRecords + counts.videoRecords).mapTo(HashSet()) { it.media.item.mediaId }
            StatsGallery(counts, statsBreakdowns(available, zone), statsBackup(available), localUris.filterKeys { it in recordIds })
        }, index.metadata().observeStatsTrash().map { statsTrash(it, retentionDays) }) { gallery, trash ->
            StatsSnapshot(gallery.counts, gallery.breakdowns, gallery.backup, trash, gallery.localUris)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun observeItem(mediaId: String, includeHidden: Boolean, allFiles: Boolean) =
        index.media().observeStatsItem(mediaId, includeHidden)
            .map { it?.resolveStatsMedia(systemHiding.takeIf { allFiles }) }.distinctUntilChanged().flowOn(Dispatchers.IO)
}

private data class StatsGallery(val counts: Stats, val breakdowns: StatsBreakdowns, val backup: StatsBackup,
    val localUris: Map<String, Uri>)

internal data class StatsSnapshot(val gallery: Stats, val breakdowns: StatsBreakdowns, val backup: StatsBackup,
    val trash: StatsTrash, val localUris: Map<String, Uri>)

internal data class StatsBackup(val albumCount: Int, val itemCount: Int, val waiting: Int, val lastArchiveAt: Long?) {
    val onPcFraction get() = if (itemCount == 0) 0.0 else (itemCount - waiting).toDouble() / itemCount
}

internal fun statsBackup(available: List<StatsGalleryMedia>): StatsBackup {
    val archived = available.filter { it.archived }
    return StatsBackup(archived.mapNotNull { it.record.albumId }.toSet().size, archived.size,
        archived.count { !it.record.item.isOnPc }, archived.mapNotNull { it.lastArchiveAt }.maxOrNull())
}

internal data class ResolvedStatsMedia(val media: StatsMedia, val localUri: Uri? = null)

internal fun StatsMedia.resolveStatsMedia(systemHiding: SystemFolderHiding?): ResolvedStatsMedia? =
    if (systemHidden) systemHiding?.indexedMediaUri(item.volumeName, item.path, item.sizeBytes)
        ?.let { ResolvedStatsMedia(this, it) }
    else ResolvedStatsMedia(this)
