package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import java.util.UUID
import java.time.Instant
import java.time.ZoneId
import pl.nightbosman.klisza.core.model.DatePolicy
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.MediaStoreRecord
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.FolderPresence
import pl.nightbosman.klisza.core.model.NewItemsPolicy
import pl.nightbosman.klisza.core.model.SourceAppPolicy
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import pl.nightbosman.klisza.core.model.isTrashPath

class IndexSyncStore(private val database: MediaIndex, private val now: () -> Long = System::currentTimeMillis,
    private val datePolicy: () -> DatePolicy = { DatePolicy(Instant.now(), ZoneId.systemDefault()) }) {
    private val dao = database.media()
    private val albums = AlbumRepository(database)

    suspend fun resetVersion(volume: String) = database.withTransaction {
        dao.clearSync(volume)
        dao.detachVolume(volume)
    }

    suspend fun apply(volume: String, records: List<MediaStoreRecord>, trackArrivals: Boolean = true,
        reconcile: Boolean = true) = database.withTransaction {
        val policy = datePolicy()
        val syncedAt = now()
        val arrivals = ArrayList<String>()
        val folders = HashMap<String, AlbumEntity>()
        val toInsert = ArrayList<MediaItemEntity>()
        val toUpdate = ArrayList<MediaItemEntity>()
        for (record in records) {
            if (record.path.startsWith(PRIVATE_ALBUM_PATH, ignoreCase = true) ||
                isTrashPath(record.path)) continue
            val old = dao.storeItem(volume, record.id)
            if (old?.isPrivate == true || old?.let { database.metadata().trash(it.mediaId) } != null) continue
            val path = record.path.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
            val folderKey = path.lowercase()
            val album = folders.getOrPut(folderKey) {
                dao.folder(volume, path)?.let { albums.restore(it) } ?: AlbumEntity(UUID.randomUUID().toString(), volume,
                    path, path.trimEnd('/').substringAfterLast('/'), FolderPolicy.classify(path)).also { dao.putAlbum(it) }
            }
            val base = old ?: MediaItemEntity(UUID.randomUUID().toString(), volume, record.id,
                record.path, record.displayName, record.mediaType, record.mimeType, album.albumId,
                record.sizeBytes, modifiedAtMs = record.modifiedAtMs)
            if (trackArrivals && (old == null || old.albumId != album.albumId) &&
                album.archiveToCiemnia && album.newItemsPolicy != NewItemsPolicy.NONE) {
                arrivals += base.mediaId
            }
            // A detached row has no album yet, so reattaching it is not a move into a folder.
            val movedIn = old?.albumId != null && old.albumId != album.albumId
            val changed = old != null && (old.generationModified != record.generation ||
                old.sizeBytes != record.sizeBytes || old.modifiedAtMs != record.modifiedAtMs ||
                old.mediaType != record.mediaType || old.mimeType != record.mimeType)
            val enriched = !changed && (base.enrichmentVersion > 0 || base.detectedFormat != null || base.thumbHash != null)
            val name = FileNameParser.parse(record.displayName)
            val exif = if (changed) null else base.exifTakenAtMs
            val date = policy.resolve(exif, record.takenAtMs, name, record.modifiedAtMs, DatePolicy.downloadedAtMs(
                record.path, record.displayName, record.ownerPackageName, record.addedAtMs, record.modifiedAtMs))
            val updated = base.copy(path = record.path, displayName = record.displayName, mediaType = record.mediaType,
                mimeType = record.mimeType, albumId = album.albumId, sizeBytes = record.sizeBytes,
                width = if (enriched) base.width else record.width,
                height = if (enriched) base.height else record.height,
                rotationDegrees = if (enriched) base.rotationDegrees else record.rotationDegrees,
                durationMs = record.durationMs, mediaStoreTakenAtMs = record.takenAtMs,
                modifiedAtMs = record.modifiedAtMs, addedAtMs = record.addedAtMs,
                takenAt = date.takenAt, takenAtHasTime = date.hasTime,
                generationModified = record.generation, isMissing = false,
                exifTakenAtMs = exif,
                fileNameTakenAtMs = policy.fileNameTakenAtMs(name),
                detectedFormat = if (changed) null else base.detectedFormat,
                isAnimated = !changed && base.isAnimated,
                isMotionPhoto = !changed && base.isMotionPhoto,
                isHdr = !changed && base.isHdr,
                cameraModel = base.cameraModel.takeUnless { changed },
                videoFrameRate = base.videoFrameRate.takeUnless { changed },
                sourceApp = SourceAppPolicy.sourceApp(record.displayName, record.ownerPackageName),
                isSuspiciousDate = date.isSuspiciousDate,
                thumbHash = if (changed) null else base.thumbHash,
                contentHash = base.contentHash.takeUnless { changed },
                perceptualHash = if (changed) null else base.perceptualHash,
                hasExif = !changed && base.hasExif,
                meanBrightness = base.meanBrightness.takeUnless { changed },
                laplacianVariance = base.laplacianVariance.takeUnless { changed },
                enrichmentVersion = if (changed) 0 else base.enrichmentVersion,
                ownerPackageName = record.ownerPackageName,
                albumAddedAtMs = if (movedIn) syncedAt else base.albumAddedAtMs)
            if (old == null) toInsert.add(updated) else if (updated != old) toUpdate.add(updated)
        }
        if (toInsert.isNotEmpty()) dao.insertItems(toInsert)
        if (toUpdate.isNotEmpty()) dao.updateItems(toUpdate)
        if (reconcile) albums.reconcile(volume, FolderPresence { _, _ -> null })
        arrivals.forEach { dao.markArchiveArrival(it) }
    }

    // Unchanged syncs stay read-only so they neither acquire the write connection nor invalidate grids.
    suspend fun complete(sync: IndexSyncEntity, present: Set<Long>): Boolean {
        val toRestore = dao.missingStoreIds(sync.volumeName).filter { it in present }
        val toMarkMissing = dao.presentStoreIds(sync.volumeName).filter { it !in present }
        if (toRestore.isEmpty() && toMarkMissing.isEmpty() && dao.sync(sync.volumeName) == sync) return false
        database.withTransaction {
            toRestore.chunked(256).forEach { dao.markPresent(sync.volumeName, it) }
            toMarkMissing.chunked(256).forEach { dao.markMissing(sync.volumeName, it) }
            dao.putSync(sync)
        }
        return true
    }
}
