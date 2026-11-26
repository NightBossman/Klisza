package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import java.util.UUID
import pl.nightbosman.klisza.core.model.FolderPolicy

class TrashRepository(private val database: MediaIndex) {
    private val dao = database.media()
    private val metadata = database.metadata()
    private val albums = AlbumRepository(database)

    suspend fun recordMove(entry: TrashEntity): Boolean = database.withTransaction {
        val previous = metadata.trash(entry.mediaId)
        if (previous != null) return@withTransaction previous.trashedPath == entry.trashedPath
        val item = dao.item(entry.mediaId) ?: return@withTransaction false
        if (item.path != entry.originalPath) return@withTransaction false
        metadata.putTrash(entry)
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
