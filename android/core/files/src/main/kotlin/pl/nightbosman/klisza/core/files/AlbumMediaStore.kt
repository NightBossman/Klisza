package pl.nightbosman.klisza.core.files

import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE
import android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
import android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
import android.provider.MediaStore.MediaColumns.*
import android.util.Base64
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.AlbumTransferFile
import pl.nightbosman.klisza.core.model.MediaType

internal class AlbumMediaStore(private val context: Context) {
    private val resolver = context.contentResolver
    private val storage = context.getSystemService(StorageManager::class.java)
    private val volumeLock = Any()
    private var cachedVolumesAt = 0L
    private var cachedVolumeDirs: Map<String, File> = emptyMap()
    private var cachedCanonicalRoots: Map<String, Path> = emptyMap()
    val deletes = DeleteCoordinator.Storage(resolver)

    fun volumes(): Set<String> = MediaStore.getExternalVolumeNames(context)

    fun availableBytes(volume: String): Long {
        return StatFs(volumeDirectory(volume).absolutePath).availableBytes
    }

    fun pathExists(volume: String, directory: String, name: String): Boolean {
        val parent = File(volumeDirectory(volume), directory)
        return File(parent, name).exists() || parent.list().orEmpty().any { it.equals(name, ignoreCase = true) }
    }

    fun volumeDirectory(volume: String): File {
        val now = SystemClock.elapsedRealtime()
        synchronized(volumeLock) {
            if (now - cachedVolumesAt < VOLUME_CACHE_TTL_MS) {
                cachedVolumeDirs[volume]?.let { return it }
            }
        }
        val fresh = buildMap {
            for (entry in storage.storageVolumes) {
                val name = entry.mediaStoreVolumeName ?: continue
                val dir = entry.directory ?: continue
                put(name, dir)
            }
        }
        synchronized(volumeLock) {
            cachedVolumeDirs = fresh
            cachedCanonicalRoots = emptyMap()
            cachedVolumesAt = now
        }
        return fresh[volume] ?: throw IOException("Storage volume unavailable")
    }

    fun canonicalRoot(volume: String): Path {
        val dir = volumeDirectory(volume)
        synchronized(volumeLock) {
            cachedCanonicalRoots[volume]?.let { return it }
        }
        val canonical = dir.canonicalFile.toPath()
        synchronized(volumeLock) {
            if (cachedVolumeDirs[volume] == dir) cachedCanonicalRoots = cachedCanonicalRoots + (volume to canonical)
        }
        return canonical
    }

    fun resolvePath(volume: String, path: String): Path {
        val root = canonicalRoot(volume)
        val resolved = path.split('/').fold(root) { parent, name -> parent.resolve(storageSegment(name)) }
        if (resolved.toFile().canonicalFile.toPath() != resolved) throw IOException("Unexpected storage path")
        return resolved
    }

    fun markHidden(folder: Path) {
        Files.createDirectories(folder)
        val marker = folder.resolve(".nomedia")
        if (Files.notExists(marker, NOFOLLOW_LINKS)) Files.createFile(marker)
        if (!Files.isRegularFile(marker, NOFOLLOW_LINKS)) throw IOException("Scan marker unavailable")
    }

    suspend fun scan(path: Path, mime: String? = null): Uri? = withTimeoutOrNull(5_000L) {
        suspendCancellableCoroutine { continuation ->
            MediaScannerConnection.scanFile(context, arrayOf(path.toString()), mime?.let { arrayOf(it) }) { _, uri ->
                continuation.resume(uri)
            }
        }
    }

    fun sourceUri(item: MediaItemEntity): Uri = ContentUris.withAppendedId(
        collection(item.volumeName, item.mediaType), requireNotNull(item.mediaStoreId))

    fun publishedUri(volume: String, mediaType: MediaType, folder: String, name: String): Uri? {
        val uri = collection(volume, mediaType)
        return resolver.query(uri, arrayOf(_ID), "$RELATIVE_PATH = ? AND $DISPLAY_NAME = ? AND $IS_PENDING = 0 AND $IS_TRASHED = 0",
            arrayOf(folder, name), null)?.use { rows ->
            if (rows.moveToFirst()) ContentUris.withAppendedId(uri, rows.getLong(0)) else null
        }
    }

    fun row(uri: Uri): MediaRow? = (resolver.query(uri,
        arrayOf(RELATIVE_PATH, DISPLAY_NAME, SIZE, GENERATION_MODIFIED, DATE_MODIFIED, DATE_TAKEN, DATA, IS_PENDING),
        null, null, null) ?: throw IOException("MediaStore unavailable")).use { rows ->
        if (!rows.moveToFirst()) null else MediaRow(rows.getString(0).orEmpty(), rows.getString(1), rows.getLong(2),
            rows.getLong(3), rows.getLong(4) * 1000, rows.getLong(5).takeUnless { rows.isNull(5) },
            rows.getString(6), rows.getInt(7) == 1)
    }

    fun targetFiles(album: AlbumEntity): List<AlbumTransferFile<Uri>> = targetFilesWithVersions(album).first

    fun targetFilesWithVersions(album: AlbumEntity): Pair<List<AlbumTransferFile<Uri>>, Map<Uri, Long>> {
        val files = MediaStore.Files.getContentUri(album.volumeName)
        return resolver.query(files, arrayOf(_ID, DISPLAY_NAME, SIZE, MEDIA_TYPE, GENERATION_MODIFIED),
            "$RELATIVE_PATH = ? COLLATE NOCASE", arrayOf(album.path), null)?.use { rows ->
            val items = ArrayList<AlbumTransferFile<Uri>>(rows.count.coerceAtLeast(0))
            val generations = HashMap<Uri, Long>(rows.count.coerceAtLeast(0) * 2)
            while (rows.moveToNext()) {
                val collection = when (rows.getInt(3)) {
                    MEDIA_TYPE_IMAGE -> collection(album.volumeName, MediaType.IMAGE)
                    MEDIA_TYPE_VIDEO -> collection(album.volumeName, MediaType.VIDEO)
                    else -> files
                }
                val uri = ContentUris.withAppendedId(collection, rows.getLong(0))
                items.add(AlbumTransferFile(uri, rows.getString(1), rows.getLong(2)))
                generations[uri] = rows.getLong(4)
            }
            items to generations
        } ?: throw IOException("Album unavailable")
    }

    fun writeRequests(items: List<MediaItemEntity>): List<PendingIntent> = items.asSequence()
        .filter { it.ownerPackageName != context.packageName }.map(::sourceUri)
        .filter { context.checkUriPermission(it, Process.myPid(), Process.myUid(),
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED }
        .chunked(2000).map { MediaStore.createWriteRequest(resolver, it) }.toList()

    fun hash(uri: Uri, checkCancelled: () -> Unit): String? = try {
        originalStream(uri).use { Base64.encodeToString(it.sha256(checkCancelled), Base64.NO_WRAP) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    }

    fun originalHash(item: MediaItemEntity, checkCancelled: () -> Unit): String {
        val uri = sourceUri(item)
        fun checkVersion() {
            checkCancelled()
            val row = row(uri)
            if (row == null || row.pending || row.path != item.path || row.generation != item.generationModified ||
                row.modifiedAtMs != item.modifiedAtMs || row.size != item.sizeBytes) {
                throw IOException("Original media changed")
            }
        }
        checkVersion()
        val digest = originalStream(uri).use { it.sha256(checkCancelled, item.sizeBytes) }
        checkVersion()
        return digest.toHexString()
    }

    fun move(uri: Uri, source: MediaRow, target: AlbumEntity, name: String, related: Uri?): MediaRow {
        val values = ContentValues().apply { put(RELATIVE_PATH, target.path); put(DISPLAY_NAME, name) }
        val extras = Bundle().apply {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, "$GENERATION_MODIFIED = ? AND $IS_TRASHED = 0")
            putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(source.generation.toString()))
            related?.let { putParcelable(MediaStore.QUERY_ARG_RELATED_URI, it) }
        }
        val updated = resolver.update(uri, values, extras)
        if (updated != 1) throw IOException("Source changed before move")
        return row(uri)?.takeIf { it.folder == target.path } ?: throw IOException("Move destination unavailable")
    }

    fun stageCopy(item: MediaItemEntity, uri: Uri, source: MediaRow, target: AlbumEntity, name: String,
        related: Uri?, checkCancelled: () -> Unit): Uri {
        val values = ContentValues().apply {
            put(RELATIVE_PATH, target.path)
            put(DISPLAY_NAME, name)
            put(MIME_TYPE, item.mimeType)
            put(IS_PENDING, 1)
            source.takenAtMs?.let { put(DATE_TAKEN, it) }
        }
        val extras = Bundle().apply { related?.let { putParcelable(MediaStore.QUERY_ARG_RELATED_URI, it) } }
        val pending = resolver.insert(collection(target.volumeName, item.mediaType), values, extras)
            ?: throw IOException("Destination unavailable")
        var complete = false
        try {
            val destination = row(pending)?.takeIf { it.name == name && it.folder == target.path }
                ?: throw IOException("Destination allocation changed")
            val expectedHash = writeCopy(uri, pending, source.size, checkCancelled)
            val actualHash = originalStream(pending).use { it.sha256(checkCancelled) }
            if (!MessageDigest.isEqual(expectedHash, actualHash)) throw IOException("Copy verification failed")
            val path = destination.diskPath ?: throw IOException("Destination cannot preserve modification time")
            if (source.modifiedAtMs > 0 && !File(path).setLastModified(source.modifiedAtMs)) {
                throw IOException("Could not restore modification time")
            }
            complete = true
            return pending
        } finally {
            if (!complete) deletes.discardPendingCopy(pending)
        }
    }

    fun publish(uri: Uri, source: MediaRow? = null): MediaRow {
        val values = ContentValues().apply { put(IS_PENDING, 0) }
        if (resolver.update(uri, values, "$IS_PENDING = 1", null) != 1) throw IOException("Copy publication failed")
        val ready = row(uri) ?: throw IOException("Published copy unavailable")
        if (source != null && ready.modifiedAtMs != source.modifiedAtMs) {
            ready.diskPath?.let { File(it).setLastModified(source.modifiedAtMs) }
        }
        return ready
    }

    private fun writeCopy(from: Uri, to: Uri, size: Long, checkCancelled: () -> Unit): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var written = 0L
        originalStream(from).use { input ->
            val descriptor = resolver.openFileDescriptor(to, "w") ?: throw IOException("Destination stream unavailable")
            ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { output ->
                while (true) {
                    checkCancelled()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    written += count
                }
                output.fd.sync()
            }
        }
        if (written != size) throw IOException("Source size changed during copy")
        return digest.digest()
    }

    fun openOriginalFile(item: MediaItemEntity): ParcelFileDescriptor =
        resolver.openFileDescriptor(MediaStore.setRequireOriginal(sourceUri(item)), "r")
            ?: throw IOException("Original file unavailable")

    private fun originalStream(uri: Uri) = resolver.openInputStream(if (uri.scheme == "file") uri else MediaStore.setRequireOriginal(uri))
        ?: throw IOException("Original stream unavailable")

    private fun collection(volume: String, mediaType: MediaType) = when (mediaType) {
        MediaType.IMAGE -> MediaStore.Images.Media.getContentUri(volume)
        MediaType.VIDEO -> MediaStore.Video.Media.getContentUri(volume)
    }

    private companion object {
        const val VOLUME_CACHE_TTL_MS = 5_000L
    }
}

internal data class MediaRow(val folder: String, val name: String, val size: Long, val generation: Long,
    val modifiedAtMs: Long, val takenAtMs: Long?, val diskPath: String?, val pending: Boolean) {
    val path get() = folder + name
}

internal fun storageSegment(value: String): String {
    if (value.isEmpty() || value == "." || value == ".." || '/' in value || '\\' in value) {
        throw IOException("Invalid path segment")
    }
    return value
}
