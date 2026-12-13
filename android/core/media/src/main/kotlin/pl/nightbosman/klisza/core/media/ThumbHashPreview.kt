package pl.nightbosman.klisza.core.media

import android.graphics.Bitmap
import android.util.LruCache
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.ThumbHashCodec

object ThumbHashPreview {
    private val memory = object : LruCache<ByteBuffer, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: ByteBuffer, value: Bitmap) = value.allocationByteCount
    }

    fun cached(hash: ByteArray?): Bitmap? = hash?.let { memory.get(ByteBuffer.wrap(it)) }

    suspend fun load(hash: ByteArray?): Bitmap? = withContext(Dispatchers.Default) {
        if (hash == null) return@withContext null
        memory.get(ByteBuffer.wrap(hash))?.let { return@withContext it }
        val image = ThumbHashCodec.decode(hash) ?: return@withContext null
        val count = image.width * image.height
        val rgba = image.rgba
        val pixels = IntArray(count)
        var offset = 0
        for (index in 0 until count) {
            pixels[index] = ((rgba[offset + 3].toInt() and 255) shl 24) or
                ((rgba[offset].toInt() and 255) shl 16) or
                ((rgba[offset + 1].toInt() and 255) shl 8) or
                (rgba[offset + 2].toInt() and 255)
            offset += 4
        }
        coroutineContext.ensureActive()
        // Tiny 32x24 previews stay in ARGB_8888 to avoid hundreds of gralloc allocations per fast scroll.
        val bitmap = Bitmap.createBitmap(pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        coroutineContext.ensureActive()
        memory.put(ByteBuffer.wrap(hash.copyOf()), bitmap)
        bitmap
    }
}
