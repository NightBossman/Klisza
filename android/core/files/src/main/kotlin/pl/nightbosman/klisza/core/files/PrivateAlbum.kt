package pl.nightbosman.klisza.core.files

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.AtomicFile
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH

class PrivateAlbum internal constructor(private val context: Context, database: MediaIndex,
    private val storageMutex: Mutex, private val store: AlbumMediaStore) {
    private val dao = database.media()
    private val metadata = database.metadata()
    private val albums = AlbumRepository(database)
    private val imports = AtomicFile(File(context.noBackupFilesDir, "private-import.json"))

    suspend fun add(ids: Set<String>): AlbumTransferResult = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!Environment.isExternalStorageManager()) return@withContext AlbumTransferResult(0, 0, ids.size)
            var completed = 0
            if (storageResult { recoverImports().isEmpty() } != true) return@withContext AlbumTransferResult(0, 0, ids.size)
            for (id in ids) {
                currentCoroutineContext().ensureActive()
                val item = dao.item(id)?.takeIf { !it.isPrivate && !it.isMissing && it.mediaStoreId != null } ?: continue
                if (metadata.trash(id) != null) continue
                val success = storageResult { addItem(item) }
                if (success == true) completed++
                if (imports.readRecord() != null) break
            }
            AlbumTransferResult(completed, 0, ids.size - completed)
        }
    }

    private suspend fun addItem(item: MediaItemEntity): Boolean {
        val uri = store.sourceUri(item)
        val row = store.row(uri)?.takeIf {
            it.path == item.path && it.generation == item.generationModified && !it.pending
        } ?: return false
        val origin = resolveOnVolume(item.volumeName, row.path)
        if (row.diskPath?.let { File(it).canonicalFile.toPath() } != origin.toFile().canonicalFile.toPath() ||
            !Files.isRegularFile(origin, NOFOLLOW_LINKS)) return false
        val destinationPath = "$PRIVATE_ALBUM_PATH${segment(item.mediaId)}/${segment(row.name)}"
        val destination = resolveOnVolume(PRIMARY, destinationPath)
        markHidden(destination.parent.parent.parent)
        markHidden(destination.parent.parent)
        markHidden(destination.parent)
        if (!Files.notExists(destination, NOFOLLOW_LINKS)) return false
        val crossVolume = item.volumeName != PRIMARY
        val staging = destination.resolveSibling(".incoming")
        if (crossVolume) {
            if (row.size > store.availableBytes(PRIMARY)) return false
            store.deletes.removePrivateFile(staging)
            stage(origin, staging, row.size)
        }
        return withContext(NonCancellable) {
            try {
                if (store.row(uri) != row) return@withContext false
                imports.writeRecord(JSONObject().put("mediaId", item.mediaId).put("volume", item.volumeName)
                    .put("source", row.path).put("uri", uri.toString()).put("generation", row.generation)
                    .put("destination", destinationPath))
                Files.move(if (crossVolume) staging else origin, destination)
                recoverImports().isEmpty()
            } finally {
                if (crossVolume) store.deletes.removePrivateFile(staging)
            }
        }
    }

    internal suspend fun recoverImports(): Set<String> {
        val record = imports.readRecord() ?: return emptySet()
        val volume = record.getString("volume")
        val blocked = setOf(PRIMARY, volume)
        if (!Environment.isExternalStorageManager() || !store.volumes().containsAll(blocked)) return blocked
        val path = record.getString("destination")
        val destination = resolveOnVolume(PRIMARY, path)
        if (!Files.isRegularFile(destination, NOFOLLOW_LINKS)) {
            if (!Files.notExists(destination, NOFOLLOW_LINKS)) return blocked
            imports.delete()
            return emptySet()
        }
        val sourcePath = record.getString("source")
        val source = resolveOnVolume(volume, sourcePath)
        val uri = Uri.parse(record.getString("uri"))
        val row = store.row(uri)
        if (row?.path == sourcePath && row.generation == record.getLong("generation")) {
            if (volume != PRIMARY) {
                if (!store.deletes.removeUnchangedMedia(uri, row.generation) &&
                    !Files.notExists(source, NOFOLLOW_LINKS)) return blocked
            } else if (Files.notExists(source, NOFOLLOW_LINKS)) {
                MediaScannerConnection.scanFile(context, arrayOf(source.toString(), destination.toString()), null, null)
            }
        }
        if (dao.moveToPrivate(record.getString("mediaId"), PRIMARY, path) != 1) return blocked
        if (Files.notExists(source, NOFOLLOW_LINKS)) {
            storageResult {
                val folder = sourcePath.substringBeforeLast('/', "")
                if (folder.isNotEmpty()) albums.removeEmptyFolder(volume, "$folder/") {
                    store.deletes.removeEmptyFolder(source.parent)
                }
            }
        }
        imports.delete()
        return emptySet()
    }

    private suspend fun stage(source: Path, destination: Path, expectedSize: Long) {
        val coroutine = currentCoroutineContext()
        var complete = false
        Files.createFile(destination)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            val modified = Files.getLastModifiedTime(source, NOFOLLOW_LINKS)
            var written = 0L
            Files.newInputStream(source).use { input ->
                FileOutputStream(destination.toFile()).use { output ->
                    while (true) {
                        coroutine.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        written += count
                    }
                    output.fd.sync()
                }
            }
            val verification = MessageDigest.getInstance("SHA-256")
            Files.newInputStream(destination).use { input ->
                while (true) {
                    coroutine.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    verification.update(buffer, 0, count)
                }
            }
            if (written != expectedSize || !MessageDigest.isEqual(digest.digest(), verification.digest()) ||
                Files.getLastModifiedTime(source, NOFOLLOW_LINKS) != modified) throw IOException("Private copy verification failed")
            Files.setLastModifiedTime(destination, modified)
            complete = true
        } finally {
            if (!complete) store.deletes.removePrivateFile(destination)
        }
    }

    private fun resolveOnVolume(volume: String, path: String): Path {
        val root = store.volumeDirectory(volume).canonicalFile.toPath()
        val result = path.split('/').fold(root) { folder, name -> folder.resolve(segment(name)) }
        if (result.toFile().canonicalFile.toPath() != result) throw IOException("Unexpected storage path")
        return result
    }

    private fun segment(value: String): String {
        if (value.isEmpty() || value == "." || value == ".." || '/' in value || '\\' in value) {
            throw IOException("Invalid path segment")
        }
        return value
    }

    private fun markHidden(path: Path) {
        Files.createDirectories(path)
        val marker = path.resolve(".nomedia")
        if (Files.notExists(marker, NOFOLLOW_LINKS)) Files.createFile(marker)
        if (!Files.isRegularFile(marker, NOFOLLOW_LINKS)) throw IOException("Private scan marker unavailable")
    }

    private companion object {
        const val PRIMARY = MediaStore.VOLUME_EXTERNAL_PRIMARY
    }
}
