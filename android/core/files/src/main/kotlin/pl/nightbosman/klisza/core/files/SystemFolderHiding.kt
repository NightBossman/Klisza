package pl.nightbosman.klisza.core.files

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.HideScope

class SystemFolderHiding internal constructor(private val context: Context, private val store: AlbumMediaStore,
    database: MediaIndex, private val storageMutex: Mutex) {
    private val dao = database.media()
    private val albums = AlbumRepository(database)

    suspend fun canHide(albumId: String): Boolean = withContext(Dispatchers.IO) {
        storageResult { dao.album(albumId)?.let(::candidate) != null } ?: false
    }

    fun indexedMediaUri(volume: String, path: String, sizeBytes: Long): Uri? = storageResult {
        if (!Environment.isExternalStorageManager()) return@storageResult null
        val file = store.resolvePath(volume, path)
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS) || Files.size(file) != sizeBytes) return@storageResult null
        Uri.fromFile(file.toFile())
    }

    /** Reuses the storage-access check and canonical volume roots across a batch of system-hidden files. */
    fun indexedUriLookup(): (String, String, Long) -> Uri? {
        if (storageResult { Environment.isExternalStorageManager() } != true) return { _, _, _ -> null }
        val roots = HashMap<String, Path>()
        return { volume, path, sizeBytes ->
            storageResult {
                val root = roots.getOrPut(volume) { store.volumeDirectory(volume).canonicalFile.toPath() }
                val resolved = path.split('/').fold(root) { parent, name -> parent.resolve(storageSegment(name)) }
                if (resolved.toFile().canonicalFile.toPath() != resolved) return@storageResult null
                if (!Files.isRegularFile(resolved, NOFOLLOW_LINKS) || Files.size(resolved) != sizeBytes) return@storageResult null
                Uri.fromFile(resolved.toFile())
            }
        }
    }

    suspend fun hide(albumId: String): Boolean = change {
        val album = dao.album(albumId) ?: return@change false
        val directory = candidate(album) ?: return@change false
        val marker = directory.resolve(".nomedia")
        dao.setFolderHideScope(albumId, HideScope.SYSTEM)
        var created = false
        try {
            Files.createFile(marker)
            created = true
            scan(directory) && Files.isRegularFile(marker, NOFOLLOW_LINKS)
        } finally {
            if (!created || Files.notExists(marker, NOFOLLOW_LINKS)) dao.setFolderHideScope(albumId, album.hideScope)
        }
    }

    suspend fun show(albumId: String): Boolean = change {
        val album = dao.album(albumId) ?: return@change false
        if (album.hideScope == HideScope.SYSTEM) {
            val directory = folder(album) ?: return@change false
            if (!Files.notExists(directory, NOFOLLOW_LINKS)) {
                if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) return@change false
                if (!store.deletes.removeMediaScanMarker(directory) || !scan(directory)) return@change false
            }
        }
        albums.showFolder(albumId)
        true
    }

    private suspend fun change(action: suspend () -> Boolean): Boolean = storageMutex.withLock {
        withContext(Dispatchers.IO + NonCancellable) { storageResult { action() } ?: false }
    }

    private fun candidate(album: AlbumEntity): Path? {
        if (album.isDraft || album.missingSinceMs != null || album.hideScope == HideScope.SYSTEM) return null
        val directory = folder(album) ?: return null
        return directory.takeIf { Files.isDirectory(it, NOFOLLOW_LINKS) && Files.notExists(it.resolve(".nomedia"), NOFOLLOW_LINKS) }
    }

    private fun folder(album: AlbumEntity): Path? {
        if (album.path.isEmpty() || !Environment.isExternalStorageManager()) return null
        val root = store.volumeDirectory(album.volumeName).canonicalFile.toPath()
        val path = root.resolve(FolderPolicy.normalize(album.path)).normalize()
        val resolved = path.toFile().canonicalFile.toPath()
        return resolved.takeIf { it == path && it != root && it.startsWith(root) }
    }

    private suspend fun scan(directory: Path): Boolean = withTimeoutOrNull(45_000) {
        suspendCancellableCoroutine<Boolean> { completion ->
            MediaScannerConnection.scanFile(context, arrayOf(directory.toString()), null) { _, _ ->
                // A directory scan can complete without returning a media URI.
                completion.resume(true)
            }
        }
    } ?: false
}
