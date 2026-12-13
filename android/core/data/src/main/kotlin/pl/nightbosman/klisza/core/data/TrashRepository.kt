package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import androidx.room.Embedded
import java.util.UUID
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.TransferState

class TrashRepository(private val database: MediaIndex) {
    private val dao = database.media()
    private val metadata = database.metadata()
    private val albums = AlbumRepository(database)
    private val transfers by lazy { TransferQueue(database) }

    fun observe() = metadata.observeTrash()
    fun observeExpiry() = metadata.observeTrashExpiry()

    suspend fun snapshot(entry: TrashEntity): TrashSnapshot? {
        val item = dao.item(entry.mediaId) ?: return null
        return TrashSnapshot(entry, item, entry.originalAlbumId?.let { dao.album(it) }, metadata.favorite(entry.mediaId))
    }

    suspend fun entries(volume: String) = metadata.trashOnVolume(volume)

    suspend fun recordPermanentDeletion(entries: List<TrashEntity>, now: Long, automatic: Boolean) = database.withTransaction {
        for (entry in entries) {
            if (metadata.trash(entry.mediaId) != entry) continue
            val item = dao.item(entry.mediaId) ?: continue
            dao.putItems(listOf(item.copy(isMissing = true, mediaStoreId = null)))
            metadata.removeTrash(entry.mediaId)
            val type = if (automatic) "TRASH_EXPIRED" else "TRASH_DELETED"
            metadata.putEvent(EventLogEntity(occurredAtMs = now, type = type))
        }
    }

    suspend fun importMissing(snapshots: List<TrashSnapshot>) = database.withTransaction {
        for ((entry, item, album, favorite) in snapshots) {
            if (dao.item(item.mediaId) != null) continue
            val originalAlbum = album?.let { saved ->
                dao.folder(saved.volumeName, saved.path) ?: saved.takeIf { dao.album(it.albumId) == null }
                    ?.also { dao.putAlbum(it) }
            }
            dao.putItems(listOf(item.copy(albumId = originalAlbum?.albumId)))
            metadata.putTrash(entry.copy(originalAlbumId = originalAlbum?.albumId))
            favorite?.let { metadata.putFavorite(it) }
        }
    }

    suspend fun recordMove(entry: TrashEntity, batchId: String? = null): Boolean = database.withTransaction {
        val previous = metadata.trash(entry.mediaId)
        if (previous != null) return@withTransaction previous.trashedPath == entry.trashedPath
        val item = dao.item(entry.mediaId) ?: return@withTransaction false
        if (item.path != entry.originalPath) return@withTransaction false
        metadata.putTrash(entry)
        if (entry.isExpiryHeld && batchId != null) transfers.enqueueHeldTrash(item, batchId, entry.trashedAtMs)
        metadata.putEvent(EventLogEntity(occurredAtMs = entry.trashedAtMs, type = "MEDIA_TRASHED"))
        true
    }

    suspend fun recordRestore(entry: TrashEntity, path: String, address: MediaStoreAddress?): Boolean = database.withTransaction {
        val item = dao.item(entry.mediaId) ?: return@withTransaction false
        if (metadata.trash(entry.mediaId) != entry || item.isPrivate != (address == null)) return@withTransaction false
        val album = if (item.isPrivate) null else {
            val folder = FolderPolicy.normalize(path.substringBeforeLast('/', ""))
            val existing = dao.folder(item.volumeName, folder)
            if (existing != null) albums.restore(existing) else AlbumEntity(UUID.randomUUID().toString(),
                item.volumeName, folder, folder.trimEnd('/').substringAfterLast('/'), FolderPolicy.classify(folder))
                .also { dao.putAlbum(it) }
        }
        dao.putItems(listOf(item.copy(path = path, displayName = path.substringAfterLast('/'), albumId = album?.albumId,
            mediaStoreId = address?.id, generationModified = address?.generation ?: item.generationModified, isMissing = false)))
        metadata.removeTrash(entry.mediaId)
        true
    }
}

data class MediaStoreAddress(val id: Long, val generation: Long)

data class TrashSnapshot(val entry: TrashEntity, val item: MediaItemEntity, val album: AlbumEntity?,
    val favorite: FavoriteEntity?)

data class TrashTile(val mediaId: String, val volumeName: String, val originalDisplayName: String,
    val trashedPath: String, val trashedAtMs: Long, val expiresAtMs: Long?, val isExpiryHeld: Boolean,
    val isPrivate: Boolean, val mediaType: MediaType, val sizeBytes: Long, val modifiedAtMs: Long,
    val thumbHash: ByteArray?, val transferState: TransferState?, val retentionStartedAtMs: Long? = null,
    val wasDirectedToCiemnia: Boolean = false) {
    val needsTransferWarning get() = transferState != TransferState.RECEIVED && (isExpiryHeld || wasDirectedToCiemnia)

    override fun equals(other: Any?): Boolean = other is TrashTile && mediaId == other.mediaId &&
        volumeName == other.volumeName && originalDisplayName == other.originalDisplayName &&
        trashedPath == other.trashedPath && trashedAtMs == other.trashedAtMs && expiresAtMs == other.expiresAtMs &&
        isExpiryHeld == other.isExpiryHeld && isPrivate == other.isPrivate && mediaType == other.mediaType &&
        sizeBytes == other.sizeBytes && modifiedAtMs == other.modifiedAtMs &&
        thumbHash.contentEquals(other.thumbHash) && transferState == other.transferState &&
        retentionStartedAtMs == other.retentionStartedAtMs && wasDirectedToCiemnia == other.wasDirectedToCiemnia

    override fun hashCode(): Int {
        var hash = mediaId.hashCode()
        hash = 31 * hash + volumeName.hashCode()
        hash = 31 * hash + originalDisplayName.hashCode()
        hash = 31 * hash + trashedPath.hashCode()
        hash = 31 * hash + trashedAtMs.hashCode()
        hash = 31 * hash + (expiresAtMs?.hashCode() ?: 0)
        hash = 31 * hash + isExpiryHeld.hashCode()
        hash = 31 * hash + isPrivate.hashCode()
        hash = 31 * hash + mediaType.hashCode()
        hash = 31 * hash + sizeBytes.hashCode()
        hash = 31 * hash + modifiedAtMs.hashCode()
        hash = 31 * hash + thumbHash.contentHashCode()
        hash = 31 * hash + (transferState?.hashCode() ?: 0)
        hash = 31 * hash + (retentionStartedAtMs?.hashCode() ?: 0)
        hash = 31 * hash + wasDirectedToCiemnia.hashCode()
        return hash
    }
}

data class DeletionItem(@Embedded val item: GridMediaItem, val isPrivate: Boolean, val archived: Boolean,
    val transferState: TransferState?, val errorCode: String?)

data class TrashExpiryItem(val mediaId: String, val trashedPath: String, val trashedAtMs: Long,
    val isExpiryHeld: Boolean, val isPrivate: Boolean, val sizeBytes: Long, val retentionStartedAtMs: Long? = null)
