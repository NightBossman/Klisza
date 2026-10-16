package pl.nightbosman.klisza.albums

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.MediaItemEntity
import kotlin.coroutines.resume

internal suspend fun loadFolderCover(context: Context, item: MediaItemEntity): Bitmap? = withContext(Dispatchers.IO) {
    val id = item.mediaStoreId ?: return@withContext null
    if (item.volumeName == "synthetic") return@withContext android.graphics.BitmapFactory.decodeFile(item.path)
    suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationSignal()
        continuation.invokeOnCancellation { cancellation.cancel() }
        val bitmap = try {
            val uri = ContentUris.withAppendedId(MediaStore.Files.getContentUri(item.volumeName), id)
            context.contentResolver.loadThumbnail(uri, Size(256, 256), cancellation)
        } catch (_: java.io.IOException) { null
        } catch (_: SecurityException) { null
        } catch (_: IllegalArgumentException) { null
        } catch (_: android.os.OperationCanceledException) { null }
        continuation.resume(bitmap)
    }
}
