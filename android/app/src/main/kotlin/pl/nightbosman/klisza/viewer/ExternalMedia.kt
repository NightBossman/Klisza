package pl.nightbosman.klisza.viewer

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaAccess
import pl.nightbosman.klisza.core.model.MediaSort
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import pl.nightbosman.klisza.core.model.isTrashPath

internal data class ExternalMediaKey(val volume: String, val id: Long)

internal data class ExternalMedia(val uri: Uri, val fallback: GridMediaItem, val indexKey: ExternalMediaKey?)

internal fun externalViewerPages(indexKey: ExternalMediaKey?, fallback: GridMediaItem, album: List<GridMediaItem>,
    access: MediaAccess, sort: MediaSort): ExternalViewerPages {
    val focus = indexKey?.let { key ->
        album.firstOrNull { it.volumeName == key.volume && it.mediaStoreId == key.id && it.mediaType == fallback.mediaType }
    } ?: return ExternalViewerPages(listOf(fallback), fallback.mediaId, indexed = false)
    val readable = album.filter {
        it.mediaId == focus.mediaId || when (it.mediaType) {
            MediaType.IMAGE -> access.images
            MediaType.VIDEO -> access.videos
        }
    }
    return ExternalViewerPages(sort.sorted(readable), focus.mediaId, indexed = true)
}

internal data class ExternalViewerPages(val items: List<GridMediaItem>, val startId: String, val indexed: Boolean)

internal suspend fun readExternalMedia(context: Context, uri: Uri?, requestedMime: String?, unnamed: String): ExternalMedia? =
    withContext(Dispatchers.IO) {
        if (uri?.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) return@withContext null
        if (uri.authority == "${context.packageName}.private-media") return@withContext null
        if (uri.authority == "com.android.externalstorage.documents" && providerValue {
                isHiddenStoragePath(DocumentsContract.getDocumentId(uri).substringAfter(':', ""))
            } == true) return@withContext null
        val resolver = context.contentResolver
        val reported = providerValue { resolver.getType(uri) }
        val mime = reported?.takeUnless { it == "application/octet-stream" } ?: requestedMime
        val type = when {
            mime?.startsWith("image/") == true -> MediaType.IMAGE
            mime?.startsWith("video/") == true -> MediaType.VIDEO
            else -> return@withContext null
        }
        val mediaUri = providerValue {
            when {
                uri.authority == MediaStore.AUTHORITY -> uri
                DocumentsContract.isDocumentUri(context, uri) -> MediaStore.getMediaUri(context, uri)
                else -> null
            }
        }
        var displayName: String? = null
        var sizeBytes: Long? = null
        var relativePath: String? = null
        var volumeName: String? = null
        var takenAt: Long? = null
        var modifiedAtMs = 0L
        var durationMs: Long? = null
        var width = 0
        var height = 0
        fun readMediaFields(row: android.database.Cursor) {
            fun longOrNull(name: String) = row.getColumnIndex(name).takeIf { it >= 0 && !row.isNull(it) }?.let(row::getLong)
            fun intOrZero(name: String) = row.getColumnIndex(name).takeIf { it >= 0 && !row.isNull(it) }?.let(row::getInt) ?: 0
            takenAt = longOrNull(MediaStore.MediaColumns.DATE_TAKEN)?.takeIf { it > 0 } ?: takenAt
            modifiedAtMs = longOrNull(MediaStore.MediaColumns.DATE_MODIFIED)?.takeIf { it > 0 }?.times(1_000L) ?: modifiedAtMs
            if (type == MediaType.VIDEO) durationMs = longOrNull(MediaStore.MediaColumns.DURATION)?.takeIf { it >= 0 } ?: durationMs
            width = intOrZero(MediaStore.MediaColumns.WIDTH).takeIf { it > 0 } ?: width
            height = intOrZero(MediaStore.MediaColumns.HEIGHT).takeIf { it > 0 } ?: height
        }
        val mediaFields = arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.DATE_TAKEN, MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DURATION, MediaStore.MediaColumns.WIDTH, MediaStore.MediaColumns.HEIGHT)
        if (mediaUri != null && mediaUri == uri) {
            val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE) + mediaFields
            providerValue {
                resolver.query(uri, columns, null, null, null)?.use { row ->
                    if (!row.moveToFirst()) return@use
                    displayName = row.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let(row::getString)
                    sizeBytes = row.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !row.isNull(it) }?.let(row::getLong)
                    relativePath = row.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH).takeIf { it >= 0 }?.let(row::getString)
                    volumeName = row.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME).takeIf { it >= 0 }?.let(row::getString)
                    readMediaFields(row)
                }
            }
        } else {
            val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            providerValue {
                resolver.query(uri, columns, null, null, null)?.use { row ->
                    if (!row.moveToFirst()) return@use
                    displayName = row.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let(row::getString)
                    sizeBytes = row.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !row.isNull(it) }?.let(row::getLong)
                }
            }
            if (mediaUri != null) {
                providerValue {
                    resolver.query(mediaUri, mediaFields, null, null, null)?.use { row ->
                        if (!row.moveToFirst()) return@use
                        relativePath = row.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH).takeIf { it >= 0 }?.let(row::getString)
                        volumeName = row.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME).takeIf { it >= 0 }?.let(row::getString)
                        readMediaFields(row)
                    }
                }
            }
        }
        if (relativePath != null && isHiddenStoragePath(relativePath.orEmpty())) return@withContext null
        val item = GridMediaItem(mediaId = "external", volumeName = "", mediaStoreId = null, path = "",
            displayName = displayName?.takeIf { it.isNotBlank() } ?: unnamed,
            mediaType = type, sizeBytes = sizeBytes?.takeIf { it >= 0 } ?: -1,
            generationModified = 0, modifiedAtMs = modifiedAtMs, takenAt = takenAt ?: modifiedAtMs.takeIf { it > 0 },
            durationMs = durationMs, mimeType = mime.orEmpty(), width = width, height = height)
        ExternalMedia(uri, item, mediaUri?.let { indexKeyFromVolume(it, volumeName) })
    }

private fun isHiddenStoragePath(path: String) =
    path.startsWith(PRIVATE_ALBUM_PATH, ignoreCase = true) || isTrashPath(path)

private fun indexKeyFromVolume(uri: Uri, volume: String?): ExternalMediaKey? {
    if (uri.authority != MediaStore.AUTHORITY || volume == null) return null
    val segments = uri.pathSegments
    val collection = segments.drop(1).dropLast(1)
    if (collection !in listOf(listOf("images", "media"), listOf("video", "media"), listOf("file"), listOf("downloads"))) return null
    val id = segments.last().toLongOrNull()?.takeIf { it > 0 } ?: return null
    return ExternalMediaKey(volume, id)
}

private inline fun <T> providerValue(read: () -> T): T? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: RuntimeException) {
    null
}
