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
        folders.map { it.albumId }.chunked(900).forEach { dao.relocateAlbumItems(it, album.path, path) }
        for (folder in folders) {
            val updatedPath = path + folder.path.substring(album.path.length)
            val updated = folder.copy(path = updatedPath)
            dao.putAlbum(if (folder.albumId == albumId) updated.copy(
                name = path.trimEnd('/').substringAfterLast('/'), missingSinceMs = null) else updated)
        }
    }

    suspend fun removeEmptyFolder(volume: String, path: String, explicit: Boolean = false,
        remove: () -> Boolean): Boolean {
        val album = dao.folder(volume, path) ?: return false
        val policy = FolderPolicy.operations(album.folderClass)
        if (path.isEmpty() || !(if (explicit) !policy.contentsOnly else policy.removeWhenEmpty) || !remove()) return false
        return database.withTransaction {
            val current = dao.album(album.albumId) ?: return@withTransaction false
            val removedAt = now()
            dao.putAlbum(current.copy(missingSinceMs = removedAt, isDraft = false))
            database.metadata().putEvent(EventLogEntity(occurredAtMs = removedAt, type = "EMPTY_FOLDER_REMOVED"))
            true
        }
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

    suspend fun reconcile(volume: String, presence: FolderPresence) {
        val albums = dao.albumsOnVolume(volume)
        if (albums.isEmpty()) return
        val ownersByAlbum = HashMap<String, MutableMap<String?, Int>>(albums.size * 2)
        for (row in dao.volumeFolderOwners(volume)) {
            ownersByAlbum.getOrPut(row.albumId) { HashMap() }[row.ownerPackageName] = row.itemCount
        }
        val hideRuleAlbumIds = dao.folderHideRuleAlbumIds().toHashSet()
        val updates = ArrayList<Pair<AlbumEntity, Boolean>>()
        val clearRules = ArrayList<String>()
        for (album in albums) {
            val owners = ownersByAlbum[album.albumId].orEmpty()
            val hasItems = owners.isNotEmpty()
            if (album.isDraft && !hasItems) continue
            val exists = if (hasItems) true else presence.exists(volume, album.path)
            val expired = album.missingSinceMs != null && now() - album.missingSinceMs >= FolderPolicy.RETENTION_MS
            val base = if (expired) AlbumEntity(album.albumId, album.volumeName, album.path, album.name,
                missingSinceMs = album.missingSinceMs) else album
            val current = if (exists == true && base.missingSinceMs != null) base.copy(missingSinceMs = null) else base
            val folderClass = FolderPolicy.classify(current.path, current.folderClass, owners)
            val missing = when (exists) {
                true -> null
                false -> current.missingSinceMs ?: now()
                null -> current.missingSinceMs
            }
            val changed = current.copy(folderClass = folderClass, missingSinceMs = missing, isDraft = false)
            if (expired && album.albumId in hideRuleAlbumIds) clearRules += album.albumId
            if (changed != album) updates += changed to (expired && album.albumId in hideRuleAlbumIds)
        }
        if (updates.isEmpty() && clearRules.isEmpty()) return
        database.withTransaction {
            for (id in clearRules) dao.clearFolderHideRules(id)
            for ((changed, _) in updates) dao.putAlbum(changed)
        }
    }

    private suspend fun owners(albumId: String) = dao.folderOwners(albumId).associate { it.ownerPackageName to it.itemCount }
}
