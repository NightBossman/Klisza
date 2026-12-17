package pl.nightbosman.klisza.core.media

import android.content.ComponentCallbacks2
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.LruCache
import android.util.Size
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.MediaType

private val priorityDecoders = Dispatchers.IO.limitedParallelism(2)
private val prefetchDecoders = Dispatchers.IO.limitedParallelism(1)

data class ViewerImage(val bitmap: Bitmap, val animated: Boolean = false)

data class ViewerImageKey(
    val uri: Uri,
    val generation: Long,
    val modifiedAtMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val type: MediaType,
)

class ViewerImageCache(publicBytes: Int = 48 * 1024 * 1024, privateBytes: Int = 24 * 1024 * 1024) {
    private val entryOverheadBytes = 32 * 1024
    private val publicMemory = createCache(publicBytes)
    // Private full-screen images stay segregated so locking evicts them immediately.
    private val privateMemory = createCache(privateBytes)

    private fun createCache(maxBytes: Int) = object : LruCache<ViewerImageKey, ViewerImage>(maxBytes) {
        override fun sizeOf(key: ViewerImageKey, value: ViewerImage) = value.bitmap.allocationByteCount + entryOverheadBytes
    }

    private fun store(private: Boolean) = if (private) privateMemory else publicMemory

    fun peek(key: ViewerImageKey, private: Boolean): ViewerImage? = store(private).get(key)

    /** Matches by URI and target size so external fallback-to-indexed switches avoid re-decoding. */
    fun peekByUri(uri: Uri, width: Int, height: Int, type: MediaType, private: Boolean): ViewerImage? {
        val cache = store(private)
        val matched = cache.snapshot().keys.firstOrNull {
            it.uri == uri && it.width == width && it.height == height && it.type == type
        } ?: return null
        return cache.get(matched)
    }

    fun put(key: ViewerImageKey, image: ViewerImage, private: Boolean) {
        store(private).put(key, image)
    }

    fun clearPrivateMemory() = privateMemory.evictAll()

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                publicMemory.evictAll()
                privateMemory.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                publicMemory.trimToSize(publicMemory.maxSize() / 2)
                privateMemory.trimToSize(privateMemory.maxSize() / 2)
            }
        }
    }
}

suspend fun loadViewerImage(resolver: ContentResolver, uri: Uri, type: MediaType, size: Size,
    priority: Boolean = true): ViewerImage? =
    decodeViewerMedia(priority) {
        val file = viewerFile(uri)
        if (type == MediaType.VIDEO) {
            val signal = CancellationSignal()
            val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause is CancellationException) signal.cancel()
            }
            val thumbnail = try {
                if (file == null) resolver.loadThumbnail(uri, size, signal)
                else ThumbnailUtils.createVideoThumbnail(file, size, signal)
            } finally {
                handle?.dispose()
            }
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
    if (width <= 0 || height <= 0 || size.width <= 0 || size.height <= 0) return
    val scale = minOf(1.0, size.width.toDouble() / width, size.height.toDouble() / height)
    setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
}

internal suspend fun <T> decodeViewerMedia(priority: Boolean = true, decode: suspend () -> T?): T? =
    withContext(if (priority) priorityDecoders else prefetchDecoders) {
        try {
            decode()
        } catch (_: OperationCanceledException) {
            currentCoroutineContext().ensureActive()
            null
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
