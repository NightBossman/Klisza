package pl.nightbosman.klisza.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

const val FILMSTRIP_FRAME_COUNT = 15
const val FILMSTRIP_FRAME_EDGE = 144
private const val FILMSTRIP_WIDTH = FILMSTRIP_FRAME_COUNT * FILMSTRIP_FRAME_EDGE

class FilmstripLoader(context: Context,
    private val disk: ThumbnailDiskCache = ThumbnailDiskCache(File(context.cacheDir, "filmstrips-v2"), 64L * 1024 * 1024)) {
    private val context = context.applicationContext
    private val memory = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    // Private filmstrips stay in RAM only and are cleared on lock.
    private val privateMemory = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val decoder = Mutex()

    fun peek(key: String): Bitmap? = memory.get(key)

    fun peekPrivate(key: String): Bitmap? = privateMemory.get(key)

    fun clearPrivateMemory() = privateMemory.evictAll()

    fun clearMemory() {
        memory.evictAll()
        privateMemory.evictAll()
    }

    suspend fun load(uri: Uri, key: String?, onReady: ((Bitmap) -> Unit)? = null): Bitmap? = withContext(Dispatchers.IO) {
        if (key == null) return@withContext decoder.withLock { generate(uri, null, null) }
        peek(key)?.let { return@withContext it }
        read(key)?.let { cached ->
            currentCoroutineContext().ensureActive()
            memory.put(key, cached)
            return@withContext cached
        }
        decoder.withLock {
            peek(key)?.let { return@withLock it }
            read(key)?.let { cached ->
                currentCoroutineContext().ensureActive()
                memory.put(key, cached)
                return@withLock cached
            }
            generate(uri, key, onReady)
        }
    }

    suspend fun loadPrivate(uri: Uri, key: String): Bitmap? = withContext(Dispatchers.IO) {
        peekPrivate(key)?.let { return@withContext it }
        decoder.withLock {
            peekPrivate(key)?.let { return@withLock it }
            val image = generate(uri, null, null) ?: return@withLock null
            currentCoroutineContext().ensureActive()
            privateMemory.put(key, image)
            image
        }
    }

    private fun read(key: String): Bitmap? = try {
        disk.read(key)?.let { data ->
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
                    if (info.size.width != FILMSTRIP_WIDTH || info.size.height != FILMSTRIP_FRAME_EDGE) {
                        throw IOException("Invalid filmstrip dimensions")
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
                }
            } catch (_: IOException) {
                disk.remove(key)
                null
            }
        }
    } catch (_: IOException) { null }

    private suspend fun generate(uri: Uri, key: String?, onReady: ((Bitmap) -> Unit)?): Bitmap? {
        val filmstrip = Bitmap.createBitmap(FILMSTRIP_WIDTH, FILMSTRIP_FRAME_EDGE, Bitmap.Config.ARGB_8888)
        var recycleSource = true
        try {
            if (!drawFrames(uri, Canvas(filmstrip))) return null
            currentCoroutineContext().ensureActive()
            val hardware = filmstrip.copy(Bitmap.Config.HARDWARE, false)
            val result = if (hardware != null) hardware else {
                recycleSource = false
                filmstrip
            }
            // Publish the hardware copy before WebP compression and disk write so the UI renders immediately.
            if (key != null) {
                memory.put(key, result)
                onReady?.invoke(result)
                try {
                    val output = ByteArrayOutputStream(65_536)
                    if (filmstrip.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, output)) {
                        currentCoroutineContext().ensureActive()
                        disk.write(key, output.toByteArray())
                    }
                } catch (_: IOException) { }
            }
            return result
        } finally {
            if (recycleSource) filmstrip.recycle()
        }
    }

    private suspend fun drawFrames(uri: Uri, canvas: Canvas): Boolean = try {
        MediaMetadataRetriever().use { source ->
            source.setDataSource(context, uri)
            val durationMs = source.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: return@use false
            if (durationMs !in 1..Long.MAX_VALUE / 1_000) return@use false
            val lastUs = (durationMs * 1_000 - 1).coerceAtLeast(0L)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val srcRect = Rect()
            val dstRect = Rect()
            var lastTimestampUs = -1L
            var cachedFrame: Bitmap? = null
            var decodedAny = false
            val missingLeading = ArrayList<Int>(4)
            fun blit(index: Int, frame: Bitmap) {
                val side = minOf(frame.width, frame.height).coerceAtLeast(1)
                val left = (frame.width - side) / 2
                val top = (frame.height - side) / 2
                val destination = index * FILMSTRIP_FRAME_EDGE
                srcRect.set(left, top, left + side, top + side)
                dstRect.set(destination, 0, destination + FILMSTRIP_FRAME_EDGE, FILMSTRIP_FRAME_EDGE)
                canvas.drawBitmap(frame, srcRect, dstRect, paint)
            }
            try {
                for (index in 0 until FILMSTRIP_FRAME_COUNT) {
                    currentCoroutineContext().ensureActive()
                    val timestampUs = (lastUs.toDouble() * index / (FILMSTRIP_FRAME_COUNT - 1)).toLong()
                    val frame = if (timestampUs == lastTimestampUs && cachedFrame != null) cachedFrame else {
                        val decoded = source.getScaledFrameAtTime(timestampUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            FILMSTRIP_FRAME_EDGE * 2, FILMSTRIP_FRAME_EDGE * 2)
                            ?: if (cachedFrame == null && timestampUs == lastUs) source.getScaledFrameAtTime(
                                timestampUs, MediaMetadataRetriever.OPTION_PREVIOUS_SYNC,
                                FILMSTRIP_FRAME_EDGE * 2, FILMSTRIP_FRAME_EDGE * 2) else null
                        if (decoded != null) {
                            cachedFrame?.recycle()
                            cachedFrame = decoded
                            lastTimestampUs = timestampUs
                            decoded
                        } else cachedFrame
                    }
                    if (frame == null || frame.width <= 0 || frame.height <= 0) {
                        missingLeading.add(index)
                        continue
                    }
                    if (!decodedAny) {
                        decodedAny = true
                        for (missing in missingLeading) blit(missing, frame)
                        missingLeading.clear()
                    }
                    blit(index, frame)
                }
                decodedAny
            } finally {
                cachedFrame?.recycle()
            }
        }
    } catch (_: IOException) { false }
        catch (_: SecurityException) { false }
        catch (_: IllegalArgumentException) { false }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: IllegalStateException) { false }
}
