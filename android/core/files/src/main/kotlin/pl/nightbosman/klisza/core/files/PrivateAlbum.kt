package pl.nightbosman.klisza.core.files

import android.content.Context
import android.content.ContentUris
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import org.json.JSONObject
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import pl.nightbosman.klisza.core.model.numberedFileName

class PrivateAlbum internal constructor(private val context: Context, database: MediaIndex,
    private val storageMutex: Mutex, private val store: AlbumMediaStore) {
    private val dao = database.media()
    private val metadata = database.metadata()
    private val albums = AlbumRepository(database)
    private val imports = AtomicFile(File(context.noBackupFilesDir, "private-import.json"))
    private val exports = AtomicFile(File(context.noBackupFilesDir, "private-export.json"))

    suspend fun add(ids: Set<String>): AlbumTransferResult = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!Environment.isExternalStorageManager()) return@withContext AlbumTransferResult(0, 0, ids.size)
            var completed = 0
            if (storageResult { recover().isEmpty() } != true) return@withContext AlbumTransferResult(0, 0, ids.size)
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

    suspend fun takeOut(ids: Set<String>, albumId: String, unlocked: () -> Boolean): AlbumTransferResult =
        storageMutex.withLock {
            withContext(Dispatchers.IO) {
                val failed = AlbumTransferResult(0, 0, ids.size)
                if (!unlocked() || !Environment.isExternalStorageManager()) return@withContext failed
                if (storageResult { recover().isEmpty() } != true) return@withContext failed
                val target = dao.album(albumId)?.takeIf {
                    it.missingSinceMs == null && it.volumeName in store.volumes() &&
                        !it.path.startsWith(PRIVATE_ALBUM_PATH, ignoreCase = true)
                } ?: return@withContext failed
                var completed = 0
                for (id in ids) {
                    currentCoroutineContext().ensureActive()
                    if (!unlocked()) break
                    val item = dao.item(id)?.takeIf { it.isPrivate && !it.isMissing && it.path.startsWith(PRIVATE_ALBUM_PATH) }
                        ?: continue
                    if (metadata.trash(id) != null) continue
                    if (storageResult { exportItem(item, target, unlocked) } == true) completed++
                    if (exports.readRecord() != null) break
                }
                AlbumTransferResult(completed, 0, ids.size - completed)
            }
        }

    private suspend fun exportItem(item: MediaItemEntity, target: AlbumEntity, unlocked: () -> Boolean): Boolean {
        val origin = resolveOnVolume(PRIMARY, item.path)
        if (!Files.isRegularFile(origin, NOFOLLOW_LINKS)) return false
        val folder = if (target.path.isEmpty()) store.volumeDirectory(target.volumeName).canonicalFile.toPath()
            else resolveOnVolume(target.volumeName, target.path.trimEnd('/'))
        Files.createDirectories(folder)
        val takenNames = store.targetFiles(target).mapTo(mutableSetOf()) { it.name.lowercase() }
        Files.newDirectoryStream(folder).use { entries -> entries.forEach { takenNames += it.fileName.toString().lowercase() } }
        var name = segment(item.displayName)
        var suffix = 2
        while (name.lowercase() in takenNames) name = numberedFileName(item.displayName, suffix++)
        val destination = folder.resolve(name)
        val size = Files.size(origin)
        val modified = Files.getLastModifiedTime(origin, NOFOLLOW_LINKS).toMillis()
        val row = MediaRow(item.path.substringBeforeLast('/') + '/', item.displayName, size, 0, modified,
            item.mediaStoreTakenAtMs ?: item.takenAt, origin.toString(), false)
        val root = store.volumeDirectory(target.volumeName).canonicalFile.toPath()
        val indexedFolder = generateSequence(folder) { it.parent }.takeWhile { it != root }
            .none { Files.exists(it.resolve(".nomedia"), NOFOLLOW_LINKS) }
        val moveOnVolume = target.volumeName == PRIMARY && indexedFolder
        val coroutine = currentCoroutineContext()
        val pending = if (moveOnVolume) null else {
            if (size > store.availableBytes(target.volumeName) || !unlocked()) return false
            store.stageCopy(item, Uri.fromFile(origin.toFile()), row, target, name, null, coroutine::ensureActive)
        }
        return withContext(NonCancellable) {
            var recorded = false
            try {
                if (!unlocked() || Files.size(origin) != size ||
                    Files.getLastModifiedTime(origin, NOFOLLOW_LINKS).toMillis() != modified) return@withContext false
                val record = JSONObject().put("mediaId", item.mediaId).put("albumId", target.albumId)
                    .put("volume", target.volumeName).put("source", item.path).put("target", target.path + name)
                    .put("size", size).put("modified", modified)
                pending?.let { record.put("uri", it.toString()) }
                exports.writeRecord(record)
                recorded = true
                if (pending == null) Files.move(origin, destination) else store.publish(pending, row)
                if (recoverExports().isNotEmpty() && pending == null && Files.notExists(origin, NOFOLLOW_LINKS) &&
                    Files.isRegularFile(destination, NOFOLLOW_LINKS) && dao.item(item.mediaId)?.isPrivate == true) {
                    Files.move(destination, origin)
                    MediaScannerConnection.scanFile(context, arrayOf(destination.toString()), null, null)
                    exports.delete()
                }
                dao.item(item.mediaId)?.isPrivate == false
            } finally {
                if (!recorded && pending != null) store.deletes.discardPendingCopy(pending)
            }
        }
    }

    internal suspend fun recover(): Set<String> = recoverImports() + recoverExports()

    private suspend fun recoverExports(): Set<String> {
        val record = exports.readRecord() ?: return emptySet()
        val volume = record.getString("volume")
        val blocked = setOf(PRIMARY, volume)
        if (!Environment.isExternalStorageManager() || !store.volumes().containsAll(blocked)) return blocked
        val item = dao.item(record.getString("mediaId")) ?: return blocked
        val source = resolveOnVolume(PRIMARY, record.getString("source"))
        val target = resolveOnVolume(volume, record.getString("target"))
        val targetPath = record.getString("target")
        val name = target.fileName.toString()
        val folder = targetPath.removeSuffix(name)
        val uri = if (record.has("uri")) Uri.parse(record.getString("uri")) else {
            if (Files.exists(source, NOFOLLOW_LINKS) || !Files.isRegularFile(target, NOFOLLOW_LINKS)) {
                exports.delete()
                return emptySet()
            }
            store.publishedUri(volume, item.mediaType, folder, name) ?: scan(target, item.mimeType) ?: return blocked
        }
        val row = store.row(uri)
        if (row == null || row.pending || row.path != targetPath) {
            if (Files.notExists(source, NOFOLLOW_LINKS)) return blocked
            if (row?.pending == true && row.path == targetPath) store.deletes.discardPendingCopy(uri)
            exports.delete()
            return emptySet()
        }
        if (Files.exists(source, NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(source, NOFOLLOW_LINKS) || Files.size(source) != record.getLong("size") ||
                Files.getLastModifiedTime(source, NOFOLLOW_LINKS).toMillis() != record.getLong("modified")) {
                exports.delete()
                return emptySet()
            }
            if (!store.deletes.removePrivateFile(source)) return blocked
        }
        val albumId = record.getString("albumId")
        if (dao.moveFromPrivate(item.mediaId, albumId, volume, ContentUris.parseId(uri), row.path, row.name,
                row.generation) != 1) return blocked
        albums.restoreAfterWrite(albumId)
        storageResult { store.deletes.removeEmptyFolder(source.parent) }
        exports.delete()
        return emptySet()
    }

    private suspend fun scan(path: Path, mime: String): Uri? = withTimeoutOrNull(5_000L) {
        suspendCancellableCoroutine { continuation ->
            MediaScannerConnection.scanFile(context, arrayOf(path.toString()), arrayOf(mime)) { _, uri ->
                continuation.resume(uri)
            }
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
