package pl.nightbosman.klisza.stats

import android.database.sqlite.SQLiteException
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.StatsGalleryMedia
import pl.nightbosman.klisza.core.data.StatsMedia
import pl.nightbosman.klisza.core.files.SystemFolderHiding
import pl.nightbosman.klisza.throttleLatest
import java.time.ZoneId

internal class StatsRepository(
    private val index: MediaIndex,
    private val systemHiding: SystemFolderHiding? = null,
    private val cacheScope: CoroutineScope? = null,
) {
    private data class CacheKey(val includeHidden: Boolean, val allFiles: Boolean, val retentionDays: Int?, val zone: ZoneId)
    private data class CachedStats(val attempt: Int, val flow: SharedFlow<Result<StatsSnapshot>>)

    private val cacheLock = Any()
    private val cache = LinkedHashMap<CacheKey, CachedStats>(4, 0.75f, true)

    fun observe(includeHidden: Boolean, allFiles: Boolean, retentionDays: Int?, zone: ZoneId): Flow<StatsSnapshot> =
        combine(
            index.media().observeStatsInvalidations().throttleLatest(INDEX_UPDATE_PERIOD_MS)
                .map { readGallery(includeHidden, allFiles, zone) },
            index.metadata().observeStatsTrash().throttleLatest(INDEX_UPDATE_PERIOD_MS)
                .map { statsTrash(it, retentionDays) },
        ) { gallery, trash ->
            StatsSnapshot(gallery.counts, gallery.breakdowns, gallery.backup, trash, gallery.localUris)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun observeResult(includeHidden: Boolean, allFiles: Boolean, retentionDays: Int?, zone: ZoneId,
        attempt: Int): Flow<Result<StatsSnapshot>> {
        val raw = observe(includeHidden, allFiles, retentionDays, zone)
            .map { Result.success(it) }
            .catch { if (it !is SQLiteException) throw it else emit(Result.failure(it)) }
        val scope = cacheScope ?: return raw
        val key = CacheKey(includeHidden, allFiles, retentionDays, zone)
        return synchronized(cacheLock) {
            val existing = cache[key]
            if (existing != null && existing.attempt == attempt) existing.flow
            else {
                // Stop upstream DB scans immediately on exit while keeping replay warm for 30 s.
                val shared = raw.shareIn(scope, SharingStarted.WhileSubscribed(0L, CACHE_TTL_MS), replay = 1)
                cache[key] = CachedStats(attempt, shared)
                while (cache.size > 2) cache.entries.iterator().let { it.next(); it.remove() }
                shared
            }
        }
    }

    fun observeItem(mediaId: String, includeHidden: Boolean, allFiles: Boolean) =
        index.media().observeStatsItem(mediaId, includeHidden)
            .map { it?.resolveStatsMedia(systemHiding.takeIf { allFiles }) }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private suspend fun readGallery(includeHidden: Boolean, allFiles: Boolean, zone: ZoneId): StatsGallery {
        val dao = index.media()
        val folderMeta = dao.statsFolderMeta().associateBy { it.albumId }
        val sourceLabels = dao.statsSourceLabels().associate { it.sourceApp to it.label }
        val uriLookup = if (includeHidden && allFiles) systemHiding?.indexedUriLookup() else null
        val localUris = HashMap<String, Uri>()
        val photoTracker = StatsRecordTracker(includeDuration = false)
        val videoTracker = StatsRecordTracker(includeDuration = true)
        val formats = HashMap<String?, IntCounter>()
        val videoResolutions = HashMap<StatsResolution?, IntCounter>()
        val frameRates = HashMap<Int?, IntCounter>()
        val cameras = HashMap<String?, IntCounter>()
        val screenshotSources = HashMap<StatsSource?, IntCounter>()
        val folders = HashMap<String, FolderAccumulator>()
        val archivedAlbums = HashSet<String>()
        val time = StatsTimeAccumulator(zone)
        var photos = 0
        var videos = 0
        var totalSize = 0L
        var videoDuration = 0L
        var suspiciousDates = 0
        var photoAnalyzable = 0
        var photoPending = 0
        var videoAnalyzable = 0
        var videoPending = 0
        var archivedCount = 0
        var archivedWaiting = 0
        var lastArchiveAt: Long? = null
        dao.forEachStatsCompactPage(includeHidden, allFiles, MediaEnrichmentStore.STATS_VERSION) { page ->
            for (row in page) {
                if (row.systemHidden) {
                    val volume = row.systemVolume ?: continue
                    val path = row.systemPath ?: continue
                    val resolvedUri = uriLookup?.invoke(volume, path, row.sizeBytes) ?: continue
                    localUris[row.mediaId] = resolvedUri
                }
                totalSize = addNonNegative(totalSize, row.sizeBytes)
                if (row.isSuspiciousDate) suspiciousDates++
                val validDate = row.takenAt.takeUnless { row.isSuspiciousDate }
                formats.increment(row.detectedFormat)
                if (!row.isVideo) {
                    photos++
                    photoTracker.record(row.mediaId, validDate, row.sizeBytes, row.width, row.height, null)
                    if (row.canAnalyze) photoAnalyzable++
                    if (row.analysisPending) photoPending++ else cameras.increment(row.cameraModel)
                } else {
                    videos++
                    videoDuration = addNonNegative(videoDuration, row.durationMs ?: 0L)
                    videoTracker.record(row.mediaId, validDate, row.sizeBytes, row.width, row.height, row.durationMs)
                    if (row.canAnalyze) videoAnalyzable++
                    if (row.analysisPending) videoPending++ else frameRates.increment(row.videoFrameRate)
                    videoResolutions.increment(orientedResolution(row.width, row.height, row.rotationSwapped))
                }
                val albumId = row.albumId
                if (albumId != null) {
                    val acc = folders.getOrPut(albumId) {
                        val meta = folderMeta[albumId]
                        FolderAccumulator(meta?.name.orEmpty(), meta?.path.orEmpty())
                    }
                    acc.count++
                    acc.sizeBytes = addNonNegative(acc.sizeBytes, row.sizeBytes)
                }
                if (row.screenshot) {
                    screenshotSources.increment(row.sourceApp?.let { StatsSource(it, sourceLabels[it]) })
                }
                if (validDate != null) time.record(validDate, row.takenAtHasTime, !row.isVideo)
                if (row.archived) {
                    if (albumId != null) archivedAlbums.add(albumId)
                    archivedCount++
                    if (!row.archivedOnPc) archivedWaiting++
                    val archiveAt = row.lastArchiveAt
                    if (archiveAt != null && (lastArchiveAt == null || archiveAt > lastArchiveAt!!)) {
                        lastArchiveAt = archiveAt
                    }
                }
            }
        }
        val winnerIds = HashSet<String>(16)
        photoTracker.collectWinnerIds(winnerIds)
        videoTracker.collectWinnerIds(winnerIds)
        val winners = if (winnerIds.isEmpty()) emptyMap()
        else dao.statsMediaByIds(winnerIds.toList(), includeHidden).associateBy { it.item.mediaId }
        val total = photos + videos
        val counts = Stats(photos, videos, totalSize, if (total == 0) 0L else totalSize / total,
            photoTracker.buildRecords(winners::get), videoTracker.buildRecords(winners::get), videoDuration, suspiciousDates)
        val breakdowns = buildStatsBreakdowns(formats, videoResolutions, frameRates,
            StatsAnalysis(videoAnalyzable - videoPending, videoAnalyzable), cameras,
            StatsAnalysis(photoAnalyzable - photoPending, photoAnalyzable), time.build(), folders.values, screenshotSources)
        val backup = StatsBackup(archivedAlbums.size, archivedCount, archivedWaiting, lastArchiveAt)
        val recordUris = if (localUris.isEmpty()) emptyMap() else localUris.filterKeys { it in winnerIds }
        return StatsGallery(counts, breakdowns, backup, recordUris)
    }

    private companion object {
        const val CACHE_TTL_MS = 30_000L
    }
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
