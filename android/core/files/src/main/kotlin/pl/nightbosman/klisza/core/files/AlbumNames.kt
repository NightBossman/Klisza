package pl.nightbosman.klisza.core.files

import android.app.PendingIntent
import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.Environment
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.FileNameParts
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.folderNameError
import pl.nightbosman.klisza.core.model.visibleFolderName

sealed interface RenameSubject {
    val name: String
    data class Folder internal constructor(internal val album: AlbumEntity) : RenameSubject {
        override val name get() = album.name
        val albumId get() = album.albumId
        val archiveToCiemnia get() = album.archiveToCiemnia
    }
    data class File internal constructor(internal val item: MediaItemEntity, val folderClass: FolderClass) : RenameSubject {
        override val name get() = item.displayName
    }
}

sealed interface RenameResult {
    data object Renamed : RenameResult
    data object NameTaken : RenameResult
    data object NeedsAllFiles : RenameResult
    data object Unavailable : RenameResult
    data class NeedsWriteAccess(val request: PendingIntent) : RenameResult
}

class AlbumNames internal constructor(context: Context, private val store: AlbumMediaStore,
    private val database: MediaIndex, private val mutex: Mutex) {
    private val dao = database.media()
    private val albums = AlbumRepository(database)
    private val journal = AlbumRenameJournal(context)

    suspend fun folder(albumId: String): RenameSubject.Folder? = withContext(Dispatchers.IO) {
        storageResult { dao.album(albumId)?.takeIf(::renamableFolder)?.let { RenameSubject.Folder(it) } }
    }

    suspend fun file(mediaId: String): RenameSubject.File? = withContext(Dispatchers.IO) {
        storageResult {
            val item = availableItem(mediaId) ?: return@storageResult null
            val album = item.albumId?.let { dao.album(it) }
            RenameSubject.File(item, album?.folderClass ?: FolderClass.UNKNOWN)
        }
    }

    suspend fun check(subject: RenameSubject, input: String): RenameResult? = withContext(Dispatchers.IO) {
        val name = validName(subject, input) ?: return@withContext RenameResult.Unavailable
        try {
            when (subject) {
                is RenameSubject.Folder -> folderProblem(subject.album, name, fastCheck = true)
                is RenameSubject.File -> fileProblem(subject.item, name, fastCheck = true)
            }
        } catch (_: IOException) {
            RenameResult.Unavailable
        } catch (_: SecurityException) {
            RenameResult.Unavailable
        } catch (_: SQLiteException) {
            RenameResult.Unavailable
        } catch (_: IllegalArgumentException) {
            RenameResult.Unavailable
        }
    }

    suspend fun rename(subject: RenameSubject, input: String): RenameResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val name = validName(subject, input) ?: return@withContext RenameResult.Unavailable
            storageResult {
                val volume = when (subject) {
                    is RenameSubject.Folder -> subject.album.volumeName
                    is RenameSubject.File -> subject.item.volumeName
                }
                if (recoverInterruptedRename() == volume) return@storageResult RenameResult.NeedsAllFiles
                withContext(NonCancellable) {
                    when (subject) {
                        is RenameSubject.Folder -> renameFolder(subject.album, name)
                        is RenameSubject.File -> renameFile(subject.item, name)
                    }
                }
            } ?: RenameResult.Unavailable
        }
    }

    internal suspend fun recoverInterruptedRename(): String? {
        val rename = journal.read() ?: return null
        val current = dao.album(rename.albumId)
        if (current?.path == rename.source && current.volumeName == rename.volume) {
            if (rename.volume !in store.volumes() || !Environment.isExternalStorageManager()) return rename.volume
            val source = diskPath(rename.volume, rename.source)
            val target = diskPath(rename.volume, rename.target)
            val names = directoryNames(source.parent)
            if (source.fileName.toString() !in names && target.fileName.toString() in names &&
                Files.isDirectory(target, NOFOLLOW_LINKS)) {
                albums.relocateAlbum(rename.albumId, rename.target)
            }
        }
        journal.clear()
        return null
    }

    private suspend fun folderProblem(album: AlbumEntity, name: String, fastCheck: Boolean = false): RenameResult? {
        val current = dao.album(album.albumId)
        if (current == null || !renamableFolder(current) || current.path != album.path) return RenameResult.Unavailable
        if (!Environment.isExternalStorageManager()) return RenameResult.NeedsAllFiles
        val targetPath = siblingPath(album.path, name)
        if (FolderPolicy.classify(targetPath) != FolderClass.UNKNOWN ||
            dao.albumsOnVolume(album.volumeName).any {
                !it.path.startsWith(album.path, ignoreCase = true) && it.path.startsWith(targetPath, ignoreCase = true)
            }) return RenameResult.NameTaken
        val source = diskPath(album.volumeName, album.path)
        val currentName = source.fileName.toString()
        if (fastCheck) {
            if (!name.equals(currentName, ignoreCase = true) && Files.exists(source.resolveSibling(name), NOFOLLOW_LINKS)) {
                return RenameResult.NameTaken
            }
            return null
        }
        if (directoryNames(source.parent).isOccupied(name, currentName)) return RenameResult.NameTaken
        return null
    }

    private suspend fun renameFolder(album: AlbumEntity, name: String): RenameResult {
        folderProblem(album, name)?.let { return it }
        val targetPath = siblingPath(album.path, name)
        val source = diskPath(album.volumeName, album.path)
        val target = source.resolveSibling(name)
        if (source == target) return RenameResult.Renamed
        if (!Files.exists(source, NOFOLLOW_LINKS) && album.isDraft) {
            albums.relocateAlbum(album.albumId, targetPath)
            return RenameResult.Renamed
        }
        if (!Files.isDirectory(source, NOFOLLOW_LINKS)) return RenameResult.Unavailable
        journal.write(PendingFolderRename(album.albumId, album.volumeName, album.path, targetPath))
        try {
            moveToName(source, target)
        } catch (_: FileAlreadyExistsException) {
            recoverInterruptedRename()
            return RenameResult.NameTaken
        }
        val names = directoryNames(target.parent)
        if (source.fileName.toString() in names || name !in names) return RenameResult.Unavailable
        albums.relocateAlbum(album.albumId, targetPath)
        journal.clear()
        return RenameResult.Renamed
    }

    private suspend fun fileProblem(item: MediaItemEntity, name: String, fastCheck: Boolean = false): RenameResult? {
        val current = availableItem(item.mediaId)
        if (current == null || current.path != item.path || current.mediaStoreId != item.mediaStoreId ||
            current.volumeName != item.volumeName) return RenameResult.Unavailable
        val uri = store.sourceUri(current)
        val row = store.row(uri)?.takeIf { it.path == item.path && !it.pending } ?: return RenameResult.Unavailable
        val album = current.albumId?.let { dao.album(it) } ?: return RenameResult.Unavailable
        if (fastCheck) {
            if (!name.equals(row.name, ignoreCase = true)) {
                if (Environment.isExternalStorageManager() &&
                    Files.exists(diskPath(current.volumeName, row.folder).resolve(name), NOFOLLOW_LINKS)) {
                    return RenameResult.NameTaken
                }
                if (store.targetFiles(album).any { it.key != uri && it.name.equals(name, ignoreCase = true) }) {
                    return RenameResult.NameTaken
                }
            }
            return null
        }
        if (store.targetFiles(album).any { it.key != uri && it.name.equals(name, ignoreCase = true) }) {
            return RenameResult.NameTaken
        }
        if (Environment.isExternalStorageManager() &&
            directoryNames(diskPath(current.volumeName, row.folder)).isOccupied(name, row.name)) return RenameResult.NameTaken
        return null
    }

    private suspend fun renameFile(item: MediaItemEntity, name: String): RenameResult {
        fileProblem(item, name)?.let { return it }
        if (item.displayName == name) return RenameResult.Renamed
        val current = availableItem(item.mediaId) ?: return RenameResult.Unavailable
        val album = current.albumId?.let { dao.album(it) } ?: return RenameResult.Unavailable
        val uri = store.sourceUri(current)
        val row = store.row(uri)?.takeIf { it.path == item.path && !it.pending } ?: return RenameResult.Unavailable
        val updated = if (Environment.isExternalStorageManager()) {
            val source = diskPath(current.volumeName, row.folder).resolve(row.name)
            try {
                moveToName(source, source.resolveSibling(name))
            } catch (_: FileAlreadyExistsException) {
                return RenameResult.NameTaken
            }
            store.row(uri) ?: return RenameResult.Unavailable
        } else {
            store.writeRequests(listOf(current)).firstOrNull()?.let { return RenameResult.NeedsWriteAccess(it) }
            val moved = store.move(uri, row, album, name, uri)
            if (moved.name == name) moved else storageResult { store.move(uri, moved, album, row.name, uri) } ?: moved
        }
        if (dao.relocateItem(current.mediaId, album.albumId, current.volumeName, requireNotNull(current.mediaStoreId),
                updated.path, updated.name, updated.generation) != 1) return RenameResult.Unavailable
        return if (updated.name == name) RenameResult.Renamed else RenameResult.NameTaken
    }

    private suspend fun availableItem(mediaId: String): MediaItemEntity? =
        dao.item(mediaId)?.takeIf { !it.isMissing && !it.isPrivate && it.mediaStoreId != null &&
            database.metadata().trash(mediaId) == null }

    private fun renamableFolder(album: AlbumEntity) =
        album.path.isNotEmpty() && album.missingSinceMs == null && FolderPolicy.operations(album.folderClass).canRename

    private fun diskPath(volume: String, path: String): Path =
        store.volumeDirectory(volume).toPath().resolve(FolderPolicy.normalize(path).trimEnd('/'))
}

private fun validName(subject: RenameSubject, input: String) = when (subject) {
    is RenameSubject.Folder -> visibleFolderName(input).takeIf { folderNameError(it) == null }
    is RenameSubject.File -> FileNameParts.from(subject.name).let { parts ->
        parts.renamed(input).takeIf { parts.error(input) == null }
    }
}

private fun siblingPath(path: String, name: String): String {
    val parent = path.trimEnd('/').substringBeforeLast('/', "")
    return if (parent.isEmpty()) "$name/" else "$parent/$name/"
}

private fun moveToName(source: Path, target: Path) {
    if (source.fileName.toString().equals(target.fileName.toString(), ignoreCase = true)) {
        if (!source.toFile().renameTo(target.toFile())) throw IOException("Could not change name casing")
    } else {
        Files.move(source, target)
    }
}

private fun directoryNames(parent: Path): List<String> = try {
    Files.newDirectoryStream(parent).use { files -> files.map { it.fileName.toString() } }
} catch (_: NoSuchFileException) {
    emptyList()
}

private fun List<String>.isOccupied(name: String, original: String) =
    any { it != original && it.equals(name, ignoreCase = true) }
