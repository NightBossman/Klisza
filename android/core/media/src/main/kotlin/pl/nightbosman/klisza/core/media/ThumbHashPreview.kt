package pl.nightbosman.klisza.core.media

import android.graphics.Bitmap
import android.util.LruCache
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.ThumbHashCodec

object ThumbHashPreview {
    private val memory = object : LruCache<ByteBuffer, Bitmap>(1024 * 1024) {
        override fun sizeOf(key: ByteBuffer, value: Bitmap) = value.allocationByteCount
    }

    fun cached(hash: ByteArray?): Bitmap? = hash?.let { memory.get(ByteBuffer.wrap(it)) }

    suspend fun load(hash: ByteArray?): Bitmap? = withContext(Dispatchers.Default) {
        if (hash == null) return@withContext null
        val key = ByteBuffer.wrap(hash.copyOf())
        memory.get(key)?.let { return@withContext it }
        val image = ThumbHashCodec.decode(hash) ?: return@withContext null
        val pixels = IntArray(image.width * image.height) { index ->
            val offset = index * 4
            ((image.rgba[offset + 3].toInt() and 255) shl 24) or
                ((image.rgba[offset].toInt() and 255) shl 16) or
                ((image.rgba[offset + 1].toInt() and 255) shl 8) or
                (image.rgba[offset + 2].toInt() and 255)
        }
        coroutineContext.ensureActive()
        val software = Bitmap.createBitmap(pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        val bitmap = try { software.copy(Bitmap.Config.HARDWARE, false) } finally { software.recycle() }
        coroutineContext.ensureActive()
        memory.put(key, bitmap)
        bitmap
    }
}
