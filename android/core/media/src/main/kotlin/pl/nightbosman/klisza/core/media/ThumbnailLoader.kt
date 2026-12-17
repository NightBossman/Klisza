package pl.nightbosman.klisza.core.media

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.media.ThumbnailUtils
import android.net.Uri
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
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.ThumbnailMemory
import pl.nightbosman.klisza.core.model.ThumbnailRequest

private data class MemoryKey(val uri: String, val mediaId: String, val generation: Long,
    val modifiedAtMs: Long, val sizeBytes: Long, val edgePx: Int, val mediaType: MediaType)

private fun ThumbnailRequest.memoryKey() =
    MemoryKey(uri, mediaId, generation, modifiedAtMs, sizeBytes, edgePx, mediaType)

private fun MemoryKey.matchesVersion(request: ThumbnailRequest) = uri == request.uri && mediaId == request.mediaId &&
    generation == request.generation && modifiedAtMs == request.modifiedAtMs &&
    sizeBytes == request.sizeBytes && mediaType == request.mediaType

class ThumbnailLoader(context: Context, memoryBytes: Int = defaultMemoryBytes(context),
    private val disk: ThumbnailDiskCache? = ThumbnailDiskCache(File(context.cacheDir, "thumbnails-v1")),
    private val fetch: (ThumbnailRequest, CancellationSignal) -> Bitmap = { request, cancellation ->
        fetchThumbnail(context.applicationContext, request, cancellation)
    }) {
    private val fetchPermits = Semaphore(4)
    private val diskPermits = Semaphore(4)
    private val inFlightScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightLock = Any()
    private val inFlight = HashMap<MemoryKey, InFlightLoad>()
    private val entryOverheadBytes = if (memoryBytes >= 8 * 1024 * 1024) 32 * 1024 else 0

    private class InFlightLoad(val deferred: Deferred<Bitmap?>, var waiters: Int = 1)
    private val indexLock = Any()
    private val byMedia = HashMap<String, MutableList<MemoryKey>>()
    private val memory = object : LruCache<MemoryKey, Bitmap>(memoryBytes) {
        override fun sizeOf(key: MemoryKey, value: Bitmap) = value.allocationByteCount + entryOverheadBytes
        override fun entryRemoved(evicted: Boolean, key: MemoryKey, oldValue: Bitmap, newValue: Bitmap?) {
            if (newValue != null) return
            synchronized(indexLock) {
                val list = byMedia[key.mediaId] ?: return
                list.remove(key)
                if (list.isEmpty()) byMedia.remove(key.mediaId)
            }
        }
    }

    fun peek(request: ThumbnailRequest): Bitmap? = memory.get(request.memoryKey())

    // Returns exact size first, then another in-RAM resolution of the same file version to prevent blur flashes.
    fun peekBest(request: ThumbnailRequest): Bitmap? {
        val exact = memory.get(request.memoryKey())
        if (exact != null) return exact
        val fallbackKey = synchronized(indexLock) {
            val entries = byMedia[request.mediaId] ?: return null
            var bestHigher: MemoryKey? = null
            var bestLower: MemoryKey? = null
            for (key in entries) {
                if (!key.matchesVersion(request)) continue
                if (key.edgePx >= request.edgePx) {
                    if (bestHigher == null || key.edgePx < bestHigher.edgePx) bestHigher = key
                } else {
                    if (bestLower == null || key.edgePx > bestLower.edgePx) bestLower = key
                }
            }
            bestHigher ?: bestLower
        } ?: return null
        return memory.get(fallbackKey)
    }

    fun clearMemory() = memory.evictAll()

    // Keep recent thumbnails warm across mild trims and brief app switches; evict fully only under pressure.
    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> memory.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> memory.trimToSize(memory.maxSize() / 2)
        }
    }

    // Startup pre-warm only decodes already cached disk thumbnails so it never blocks on MediaStore.
    suspend fun preloadCached(requests: List<ThumbnailRequest>) = coroutineScope {
        val cache = disk ?: return@coroutineScope
        requests.forEach { request ->
            val memKey = request.memoryKey()
            if (memory.get(memKey) == null) launch(Dispatchers.IO) {
                diskPermits.withPermit {
                    currentCoroutineContext().ensureActive()
                    if (memory.get(memKey) != null) return@withPermit
                    val diskKey = request.cacheKey
                    val cached = try { cache.read(diskKey) } catch (_: IOException) { null } ?: return@withPermit
                    try { publish(memKey, decode(cached, request.edgePx)) }
                    catch (_: IOException) { cache.remove(diskKey) }
                    catch (_: IllegalArgumentException) { }
                }
            }
        }
    }

    suspend fun load(request: ThumbnailRequest): Bitmap? {
        val memKey = request.memoryKey()
        memory.get(memKey)?.let { return it }
        val entry = synchronized(inFlightLock) {
            val existing = inFlight[memKey]
            if (existing != null && existing.deferred.isActive) {
                existing.waiters++
                existing
            } else {
                val created = InFlightLoad(inFlightScope.async { loadUncached(request, memKey) })
                inFlight[memKey] = created
                created.deferred.invokeOnCompletion {
                    synchronized(inFlightLock) { if (inFlight[memKey] === created) inFlight.remove(memKey) }
                }
                created
            }
        }
        return try {
            entry.deferred.await()
        } catch (cancelled: CancellationException) {
            val shouldCancel = synchronized(inFlightLock) {
                entry.waiters--
                if (entry.waiters <= 0) {
                    if (inFlight[memKey] === entry) inFlight.remove(memKey)
                    true
                } else false
            }
            if (shouldCancel) {
                entry.deferred.cancel()
            }
            throw cancelled
        } finally {
            synchronized(inFlightLock) {
                if (entry.deferred.isCompleted && inFlight[memKey] === entry) inFlight.remove(memKey)
            }
        }
    }

    private suspend fun loadUncached(request: ThumbnailRequest, memKey: MemoryKey): Bitmap? {
        return try {
            if (disk != null) {
                val diskHit = diskPermits.withPermit {
                    currentCoroutineContext().ensureActive()
                    memory.get(memKey)?.let { return@withPermit it }
                    val diskKey = request.cacheKey
                    val cached = try { disk.read(diskKey) } catch (_: IOException) { null }
                    if (cached != null) {
                        try { publish(memKey, decode(cached, request.edgePx)) }
                        catch (_: IOException) { disk.remove(diskKey); null }
                    } else null
                }
                if (diskHit != null) return diskHit
            }
            val fetched = fetchPermits.withPermit {
                currentCoroutineContext().ensureActive()
                memory.get(memKey)?.let { return@loadUncached it }
                val source = fetchCancellable(request)
                if (disk == null) {
                    val hardware = toHardware(source)
                    return@loadUncached publish(memKey, hardware)
                }
                val result: Bitmap
                val encoded: ByteArray
                try {
                    currentCoroutineContext().ensureActive()
                    encoded = ByteArrayOutputStream(16_384).use { output ->
                        check(source.compress(Bitmap.CompressFormat.WEBP_LOSSY, webpQuality(request.edgePx), output))
                        output.toByteArray()
                    }
                    currentCoroutineContext().ensureActive()
                    result = source.copy(Bitmap.Config.HARDWARE, false) ?: decode(encoded, request.edgePx)
                } finally { source.recycle() }
                result to encoded
            }
            // Publish to RAM and release fetch permits before queuing disk writes behind diskPermits.
            val published = publish(memKey, fetched.first)
            val cache = disk
            if (cache != null) {
                val diskKey = request.cacheKey
                diskPermits.withPermit {
                    currentCoroutineContext().ensureActive()
                    try { cache.write(diskKey, fetched.second) } catch (_: IOException) { }
                }
            }
            published
        } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: OperationCanceledException) { currentCoroutineContext().ensureActive(); null }
            catch (_: IOException) { null }
            catch (_: SecurityException) { null }
            catch (_: IllegalArgumentException) { null }
    }

    private suspend fun fetchCancellable(request: ThumbnailRequest): Bitmap = suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationSignal()
        continuation.invokeOnCancellation { cancellation.cancel() }
        try {
            val bitmap = fetch(request, cancellation)
            continuation.resume(bitmap) { _, unused, _ -> unused.recycle() }
        } catch (error: Exception) { continuation.resumeWith(Result.failure(error)) }
    }

    private suspend fun publish(key: MemoryKey, bitmap: Bitmap): Bitmap {
        currentCoroutineContext().ensureActive()
        synchronized(indexLock) {
            val list = byMedia.getOrPut(key.mediaId) { ArrayList(3) }
            if (key !in list) list.add(key)
        }
        memory.put(key, bitmap)
        return bitmap
    }

    private fun toHardware(source: Bitmap): Bitmap {
        if (source.config == Bitmap.Config.HARDWARE && !source.isMutable) return source
        val hardware = source.copy(Bitmap.Config.HARDWARE, false)
        if (hardware != null) {
            source.recycle()
            return hardware
        }
        return source
    }

    private fun decode(data: ByteArray, edge: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
            if (info.size.width != edge || info.size.height != edge) throw IOException("Invalid thumbnail dimensions")
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
        }

    companion object {
        private fun webpQuality(edgePx: Int): Int = when {
            edgePx >= 270 -> 85
            edgePx >= 120 -> 80
            else -> 75
        }

        private fun decodeCovering(source: ImageDecoder.Source, edge: Int): Bitmap =
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                if (info.size.width <= 0 || info.size.height <= 0) throw IOException("Empty image dimensions")
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = edge.toDouble() / minOf(info.size.width, info.size.height)
                val width = maxOf(edge, (info.size.width * scale).toInt())
                val height = maxOf(edge, (info.size.height * scale).toInt())
                decoder.setTargetSize(width, height)
                decoder.crop = Rect((width - edge) / 2, (height - edge) / 2, (width + edge) / 2, (height + edge) / 2)
            }

        fun defaultMemoryBytes(context: Context): Int {
            val manager = context.getSystemService(ActivityManager::class.java)
            return ThumbnailMemory.hardwareBudgetBytes(manager.memoryClass, manager.largeMemoryClass, manager.isLowRamDevice)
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
            if (drawable.width == edge && drawable.height == edge && drawable.config == Bitmap.Config.ARGB_8888) {
                return drawable
            }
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
