package pl.nightbosman.klisza.core.data

import androidx.room.withTransaction
import java.util.UUID
import pl.nightbosman.klisza.core.model.*

class AlbumRepository(private val database: MediaIndex, private val now: () -> Long = System::currentTimeMillis) {
    private val dao = database.media()
    val folders = dao.observeClaimFolders()

    suspend fun folderOwner(albumId: String): String? = dao.folderOwners(albumId).singleOrNull()?.ownerPackageName
        ?.takeIf(SourceAppPolicy::isPackageName)

    suspend fun hideFolders(albumIds: Set<String>) = database.withTransaction {
        val albums = albumIds.mapNotNull { dao.album(it) }.filter { it.missingSinceMs == null && it.hideScope != HideScope.SYSTEM }
        albums.forEach { if (it.hideScope != HideScope.APP) dao.setFolderHideScope(it.albumId, HideScope.APP) }
        albums.isNotEmpty()
    }

    suspend fun hideOwner(albumId: String, ownerPackage: String) = database.withTransaction {
        if (folderOwner(albumId) != ownerPackage) return@withTransaction false
        val metadata = database.metadata()
        if (metadata.hideRules().none { it.type == HideRuleType.BY_APP && it.sourceApp == ownerPackage }) {
            metadata.putHideRule(HideRuleEntity(UUID.randomUUID().toString(), HideRuleType.BY_APP, sourceApp = ownerPackage))
        }
        true
    }

    suspend fun showFolder(albumId: String) = database.withTransaction {
        dao.setFolderHideScope(albumId, null)
        dao.clearFolderHideRules(albumId)
    }

    suspend fun removeOwnerRule(ruleId: String) = database.metadata().removeAppHideRule(ruleId) == 1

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
        check(album.path.isNotEmpty() && path.isNotEmpty() && FolderPolicy.classify(path) == FolderClass.UNKNOWN)
        if (path == album.path) return@withTransaction
        val folders = dao.albumsOnVolume(album.volumeName).filter { it.path.startsWith(album.path, ignoreCase = true) }
        dao.relocateFolderItems(album.volumeName, album.path, path)
        for (folder in folders) {
            val updatedPath = path + folder.path.substring(album.path.length)
            val updated = folder.copy(path = updatedPath)
            dao.putAlbum(if (folder.albumId == albumId) updated.copy(
                name = path.trimEnd('/').substringAfterLast('/'), missingSinceMs = null) else updated)
        }
    }

    suspend fun removeEmptyFolder(volume: String, path: String, explicit: Boolean = false,
        remove: () -> Boolean): Boolean = database.withTransaction {
        val album = dao.folder(volume, path) ?: return@withTransaction false
        val policy = FolderPolicy.operations(album.folderClass)
        if (path.isEmpty() || !(if (explicit) !policy.contentsOnly else policy.removeWhenEmpty) || !remove())
            return@withTransaction false
        val removedAt = now()
        dao.putAlbum(album.copy(missingSinceMs = removedAt, isDraft = false))
        database.metadata().putEvent(EventLogEntity(occurredAtMs = removedAt, type = "EMPTY_FOLDER_REMOVED"))
        true
    }

    suspend fun restoreAfterWrite(albumId: String) = database.withTransaction {
        dao.album(albumId)?.let { restore(it) }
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
