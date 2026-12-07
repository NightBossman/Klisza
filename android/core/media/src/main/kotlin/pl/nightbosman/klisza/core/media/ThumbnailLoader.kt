package pl.nightbosman.klisza.core.media

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.media.ThumbnailUtils
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.LruCache
import android.util.Size
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import pl.nightbosman.klisza.core.model.ThumbnailMemory
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.MediaType

class ThumbnailLoader(context: Context, memoryBytes: Int = defaultMemoryBytes(context),
    private val disk: ThumbnailDiskCache? = ThumbnailDiskCache(File(context.cacheDir, "thumbnails-v1")),
    private val fetch: (ThumbnailRequest, CancellationSignal) -> Bitmap = { request, cancellation ->
        fetchThumbnail(context.applicationContext, request, cancellation)
    }) {
    private val permits = Semaphore(4)
    private val memory = object : LruCache<String, Bitmap>(memoryBytes) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun peek(request: ThumbnailRequest): Bitmap? = memory.get(request.cacheKey)
    fun clearMemory() = memory.evictAll()

    // Startup pre-warm only decodes already cached disk thumbnails so it never blocks on MediaStore.
    suspend fun preloadCached(requests: List<ThumbnailRequest>) = coroutineScope {
        val cache = disk ?: return@coroutineScope
        requests.forEach { request ->
            val key = request.cacheKey
            if (memory.get(key) == null) launch(Dispatchers.IO) {
                permits.withPermit {
                    currentCoroutineContext().ensureActive()
                    if (memory.get(key) != null) return@withPermit
                    val cached = try { cache.read(key) } catch (_: IOException) { null } ?: return@withPermit
                    try { publish(key, decode(cached, request.edgePx)) }
                    catch (_: IOException) { cache.remove(key) }
                    catch (_: IllegalArgumentException) { }
                }
            }
        }
    }

    suspend fun load(request: ThumbnailRequest): Bitmap? {
        val key = request.cacheKey
        memory.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            permits.withPermit {
                currentCoroutineContext().ensureActive()
                memory.get(key)?.let { return@withPermit it }
                try {
                    if (disk == null) return@withPermit publish(key, fetchCancellable(request))
                    val cached = try { disk.read(key) } catch (_: IOException) { null }
                    if (cached != null) {
                        try { return@withPermit publish(key, decode(cached, request.edgePx)) }
                        catch (_: IOException) { disk.remove(key) }
                    }
                    val source = fetchCancellable(request)
                    val encoded = try {
                        currentCoroutineContext().ensureActive()
                        ByteArrayOutputStream().use { output ->
                            check(source.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, output))
                            output.toByteArray()
                        }
                    } finally { source.recycle() }
                    val result = decode(encoded, request.edgePx)
                    currentCoroutineContext().ensureActive()
                    try { disk.write(key, encoded) } catch (_: IOException) { }
                    publish(key, result)
                } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: OperationCanceledException) { currentCoroutineContext().ensureActive(); null }
                    catch (_: IOException) { null }
                    catch (_: SecurityException) { null }
                    catch (_: IllegalArgumentException) { null }
            }
        }
    }

    private suspend fun fetchCancellable(request: ThumbnailRequest): Bitmap = suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationSignal()
        continuation.invokeOnCancellation { cancellation.cancel() }
        try {
            val bitmap = fetch(request, cancellation)
            continuation.resume(bitmap) { _, unused, _ -> unused.recycle() }
        } catch (error: Exception) { continuation.resumeWith(Result.failure(error)) }
    }

    private suspend fun publish(key: String, bitmap: Bitmap): Bitmap {
        currentCoroutineContext().ensureActive()
        memory.put(key, bitmap)
        return bitmap
    }

    private fun decode(data: ByteArray, edge: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
            if (info.size.width != edge || info.size.height != edge) throw IOException("Invalid thumbnail dimensions")
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
        }

    companion object {
        private fun decodeCovering(source: ImageDecoder.Source, edge: Int): Bitmap =
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = edge.toDouble() / minOf(info.size.width, info.size.height)
                val width = maxOf(edge, (info.size.width * scale).toInt())
                val height = maxOf(edge, (info.size.height * scale).toInt())
                decoder.setTargetSize(width, height)
                decoder.crop = Rect((width - edge) / 2, (height - edge) / 2, (width + edge) / 2, (height + edge) / 2)
            }

        fun defaultMemoryBytes(context: Context): Int {
            val manager = context.getSystemService(ActivityManager::class.java)
            return ThumbnailMemory.budgetBytes(manager.memoryClass, manager.isLowRamDevice)
        }

        private fun fetchThumbnail(context: Context, request: ThumbnailRequest, cancellation: CancellationSignal): Bitmap {
            val uri = Uri.parse(request.uri)
            val edge = request.edgePx
            val source = if (uri.scheme == "file") {
                val file = File(requireNotNull(uri.path))
                if (request.mediaType == MediaType.VIDEO) ThumbnailUtils.createVideoThumbnail(file, Size(edge, edge), cancellation)
                else decodeCovering(ImageDecoder.createSource(file), edge)
            } else {
                val stored = context.contentResolver.loadThumbnail(uri, Size(edge, edge), cancellation)
                // MediaStore keeps one small thumbnail; stretching it would blur large album covers.
                if (request.mediaType == MediaType.IMAGE && minOf(stored.width, stored.height) < edge) {
                    stored.recycle()
                    cancellation.throwIfCanceled()
                    decodeCovering(ImageDecoder.createSource(context.contentResolver, uri), edge)
                } else stored
            }
            val drawable = if (source.config == Bitmap.Config.HARDWARE) {
                try { source.copy(Bitmap.Config.ARGB_8888, false) } finally { source.recycle() }
            } else source
            try {
                cancellation.throwIfCanceled()
                val side = minOf(drawable.width, drawable.height)
                val left = (drawable.width - side) / 2
                val top = (drawable.height - side) / 2
                return Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888).also { result ->
                    Canvas(result).drawBitmap(drawable, Rect(left, top, left + side, top + side),
                        Rect(0, 0, edge, edge), Paint(Paint.FILTER_BITMAP_FLAG))
                }
            } finally { drawable.recycle() }
        }
    }
}
