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
import pl.nightbosman.klisza.core.model.TRASH_PATH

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
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val metadata = providerValue {
            resolver.query(uri, columns, null, null, null)?.use { row ->
                if (!row.moveToFirst()) return@use null
                val name = row.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let(row::getString)
                val bytes = row.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !row.isNull(it) }?.let(row::getLong)
                name to bytes
            }
        }
        val item = GridMediaItem(mediaId = "external", volumeName = "", mediaStoreId = null, path = "",
            displayName = metadata?.first?.takeIf { it.isNotBlank() } ?: unnamed,
            mediaType = type, sizeBytes = metadata?.second?.takeIf { it >= 0 } ?: -1,
            generationModified = 0, modifiedAtMs = 0, takenAt = null, durationMs = null, mimeType = mime.orEmpty())
        val mediaUri = providerValue {
            when {
                uri.authority == MediaStore.AUTHORITY -> uri
                DocumentsContract.isDocumentUri(context, uri) -> MediaStore.getMediaUri(context, uri)
                else -> null
            }
        }
        if (mediaUri != null && providerValue {
                resolver.query(mediaUri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { row ->
                    row.moveToFirst() && isHiddenStoragePath(row.getString(0).orEmpty())
                }
            } == true) return@withContext null
        ExternalMedia(uri, item, mediaUri?.let { resolver.indexKey(it) })
    }

private fun isHiddenStoragePath(path: String) =
    path.startsWith(PRIVATE_ALBUM_PATH, ignoreCase = true) || path.startsWith(TRASH_PATH, ignoreCase = true)

private fun ContentResolver.indexKey(uri: Uri): ExternalMediaKey? {
    if (uri.authority != MediaStore.AUTHORITY) return null
    val segments = uri.pathSegments
    val collection = segments.drop(1).dropLast(1)
    if (collection !in listOf(listOf("images", "media"), listOf("video", "media"), listOf("file"), listOf("downloads"))) return null
    val id = segments.last().toLongOrNull()?.takeIf { it > 0 } ?: return null
    val column = MediaStore.MediaColumns.VOLUME_NAME
    val volume = providerValue {
        query(uri, arrayOf(column), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } ?: return null
    return ExternalMediaKey(volume, id)
}

private inline fun <T> providerValue(read: () -> T): T? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: RuntimeException) {
    null
}
