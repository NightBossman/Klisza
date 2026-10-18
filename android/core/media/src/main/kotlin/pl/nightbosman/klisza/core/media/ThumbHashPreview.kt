package pl.nightbosman.klisza.core.media

import android.graphics.Bitmap
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.ThumbHashCodec

object ThumbHashPreview {
    private val memory = object : LruCache<List<Byte>, Bitmap>(1024 * 1024) {
        override fun sizeOf(key: List<Byte>, value: Bitmap) = value.allocationByteCount
    }

    suspend fun load(hash: ByteArray?): Bitmap? = withContext(Dispatchers.Default) {
        if (hash == null) return@withContext null
        val key = hash.toList()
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
