package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.media.ThumbnailUtils
import android.net.Uri
import android.util.Size
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.MediaType

private val viewerDecoders = Dispatchers.IO.limitedParallelism(2)

data class ViewerImage(val bitmap: Bitmap, val animated: Boolean = false)

suspend fun loadViewerImage(resolver: ContentResolver, uri: Uri, type: MediaType, size: Size): ViewerImage? =
    decodeViewerMedia {
        val file = viewerFile(uri)
        if (type == MediaType.VIDEO) {
            val thumbnail = if (file == null) resolver.loadThumbnail(uri, size, null)
                else ThumbnailUtils.createVideoThumbnail(file, size, null)
            ViewerImage(thumbnail)
        } else {
            var animated = false
            val bitmap = ImageDecoder.decodeBitmap(imageSource(resolver, uri)) { decoder, info, _ ->
                animated = info.isAnimated
                decoder.fit(info, size)
                decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
            }
            ViewerImage(bitmap, animated)
        }
    }

suspend fun loadViewerAnimation(resolver: ContentResolver, uri: Uri, size: Size): AnimatedImageDrawable? =
    decodeViewerMedia {
        (ImageDecoder.decodeDrawable(imageSource(resolver, uri)) { decoder, info, _ ->
            decoder.fit(info, size)
        } as? AnimatedImageDrawable)?.apply { repeatCount = AnimatedImageDrawable.REPEAT_INFINITE }
    }

private fun viewerFile(uri: Uri): File? =
    uri.takeIf { it.scheme == ContentResolver.SCHEME_FILE }?.path?.let(::File)

internal fun imageSource(resolver: ContentResolver, uri: Uri): ImageDecoder.Source =
    viewerFile(uri)?.let { ImageDecoder.createSource(it) } ?: ImageDecoder.createSource(resolver, uri)

internal fun ImageDecoder.fit(info: ImageDecoder.ImageInfo, size: Size) {
    val width = info.size.width
    val height = info.size.height
    val scale = minOf(1.0, size.width.toDouble() / width, size.height.toDouble() / height)
    setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
}

internal suspend fun <T> decodeViewerMedia(decode: () -> T?): T? =
    withContext(viewerDecoders) {
        try {
            decode()
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
