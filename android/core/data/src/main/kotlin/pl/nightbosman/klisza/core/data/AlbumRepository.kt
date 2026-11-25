package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import pl.nightbosman.klisza.core.model.*

class AlbumRepository(private val database: MediaIndex, private val now: () -> Long = System::currentTimeMillis) {
    private val dao = database.media()
    val folders = dao.observeClaimFolders()

    suspend fun claimFolders(albumIds: Set<String>) = database.withTransaction {
        val albums = albumIds.map { checkNotNull(dao.album(it)) }
        check(albums.all { it.folderClass == FolderClass.UNKNOWN && it.missingSinceMs == null })
        albums.forEach { dao.setFolderClass(it.albumId, FolderClass.OWN) }
    }

    suspend fun claimFolder(albumId: String) = claimFolders(setOf(albumId))

    suspend fun unclaimFolder(albumId: String) = database.withTransaction {
        val album = checkNotNull(dao.album(albumId))
        check(album.folderClass == FolderClass.OWN)
        dao.setFolderClass(albumId, FolderPolicy.classify(album.path, owners = owners(albumId)))
    }

    suspend fun relocateAlbum(albumId: String, newPath: String) = database.withTransaction {
        val album = checkNotNull(dao.album(albumId))
        check(FolderPolicy.operations(album.folderClass).canRename)
        val path = FolderPolicy.normalize(newPath)
        check(FolderPolicy.classify(path) == FolderClass.UNKNOWN)
        dao.putAlbum(album.copy(path = path, name = path.trimEnd('/').substringAfterLast('/'), missingSinceMs = null))
        val items = dao.observeAlbumItems(albumId).first()
        dao.putItems(items.map { it.copy(path = path + it.displayName) })
    }

    internal suspend fun restore(album: AlbumEntity): AlbumEntity {
        if (album.missingSinceMs == null) return album
        val restored = expire(album).copy(missingSinceMs = null)
        dao.putAlbum(restored)
        return restored
    }

    private suspend fun expire(album: AlbumEntity): AlbumEntity {
        val missing = album.missingSinceMs ?: return album
        if (now() - missing < FolderPolicy.RETENTION_MS) return album
        dao.clearFolderHideRules(album.albumId)
        return AlbumEntity(album.albumId, album.volumeName, album.path, album.name, missingSinceMs = missing)
    }

    suspend fun reconcile(volume: String, presence: FolderPresence) = database.withTransaction {
        for (album in dao.albumsOnVolume(volume)) {
            val owners = owners(album.albumId)
            val hasItems = owners.isNotEmpty()
            if (album.isDraft && !hasItems) continue
            val exists = if (hasItems) true else presence.exists(volume, album.path)
            val current = if (exists == true) restore(album) else expire(album)
            val folderClass = FolderPolicy.classify(current.path, current.folderClass, owners)
            val missing = when (exists) {
                true -> null
                false -> current.missingSinceMs ?: now()
                null -> current.missingSinceMs
            }
            val changed = current.copy(folderClass = folderClass, missingSinceMs = missing, isDraft = false)
            if (changed != album) dao.putAlbum(changed)
        }
    }

    private suspend fun owners(albumId: String) = dao.folderOwners(albumId).associate { it.ownerPackageName to it.itemCount }
}
