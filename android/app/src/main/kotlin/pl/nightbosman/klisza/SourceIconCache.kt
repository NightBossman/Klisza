package pl.nightbosman.klisza

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object SourceIconCache {
    private class Entry(val bytes: ByteArray, val size: Int, val sampleHash: Int, val image: ImageBitmap)

    private val cache = LruCache<String, Entry>(64)

    private fun sampleHash(bytes: ByteArray): Int {
        val len = bytes.size
        if (len == 0) return 0
        var h = len
        val step = (len / 8).coerceAtLeast(1)
        var i = 0
        while (i < len) {
            h = h * 31 + bytes[i]
            i += step
        }
        return h * 31 + bytes[len - 1]
    }

    fun peek(key: String, bytes: ByteArray?): ImageBitmap? {
        if (bytes == null) return null
        val entry = synchronized(cache) { cache.get(key) } ?: return null
        return if (entry.bytes === bytes || (entry.size == bytes.size && entry.sampleHash == sampleHash(bytes))) {
            entry.image
        } else null
    }

    suspend fun decode(key: String, bytes: ByteArray?): ImageBitmap? {
        if (bytes == null) return null
        peek(key, bytes)?.let { return it }
        return withContext(Dispatchers.Default) {
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            val image = bitmap.asImageBitmap()
            synchronized(cache) { cache.put(key, Entry(bytes, bytes.size, sampleHash(bytes), image)) }
            image
        }
    }
}

@Composable
internal fun rememberDecodedIcon(key: String, bytes: ByteArray?): ImageBitmap? {
    val cached = remember(key, bytes) { SourceIconCache.peek(key, bytes) }
    val decoded by produceState(cached, key, bytes) {
        value = SourceIconCache.peek(key, bytes) ?: SourceIconCache.decode(key, bytes)
    }
    return decoded
}
