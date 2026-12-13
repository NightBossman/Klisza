package pl.nightbosman.klisza.core.media

import java.io.File
import java.io.IOException

class ThumbnailDiskCache(private val directory: File, private val maxBytes: Long = 512_000_000) {
    private val lock = Any()
    private val initLock = Any()
    private val entries = LinkedHashMap<String, Long>(16, 0.75f, true)
    @Volatile private var initialized = false
    private var bytes = 0L
    init { require(maxBytes > 0) }

    // Cold startup reads cached files directly without waiting for a full directory scan.
    fun read(key: String): ByteArray? {
        val file = entry(key)
        if (!file.isFile) return null
        val length = file.length()
        if (length <= 0 || length > MAX_ENTRY_BYTES) {
            remove(key)
            return null
        }
        return try {
            val data = file.readBytes()
            if (data.size.toLong() != length) return null
            val now = System.currentTimeMillis()
            if (now - file.lastModified() >= MTIME_TOUCH_INTERVAL_MS) file.setLastModified(now)
            if (initialized) synchronized(lock) { entries[key] }
            data
        } catch (_: IOException) {
            if (!file.exists()) {
                if (initialized) synchronized(lock) { bytes -= entries.remove(key) ?: 0 }
            } else remove(key)
            null
        }
    }

    fun write(key: String, data: ByteArray) {
        val target = entry(key)
        if (data.size > minOf(maxBytes, MAX_ENTRY_BYTES)) return
        ensureInitialized()
        val temporary = File(directory, "$key.${System.nanoTime()}.tmp")
        try {
            temporary.outputStream().use { it.write(data) }
            if (!temporary.renameTo(target)) throw IOException("Thumbnail publication failed")
        } finally { temporary.delete() }
        synchronized(lock) {
            bytes -= entries.put(key, data.size.toLong()) ?: 0
            bytes += data.size
            trim()
        }
    }

    fun remove(key: String) {
        synchronized(lock) {
            if (entry(key).delete() || !entry(key).exists()) bytes -= entries.remove(key) ?: 0
        }
    }

    private fun ensureInitialized() {
        if (initialized) return
        synchronized(initLock) {
            if (initialized) return
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Thumbnail cache unavailable")
            val scanned = ArrayList<ScannedEntry>()
            directory.listFiles()?.forEach { file ->
                val name = file.name
                val length = file.length()
                if (name.endsWith(".webp") && isHexKey(name, name.length - 5) && length in 1..MAX_ENTRY_BYTES) {
                    scanned.add(ScannedEntry(name.substring(0, 64), length, file.lastModified()))
                } else file.delete()
            }
            scanned.sortBy { it.lastModified }
            synchronized(lock) {
                for (item in scanned) {
                    entries[item.key] = item.length
                    bytes += item.length
                }
                initialized = true
                trim()
            }
        }
    }

    private fun trim() {
        val oldest = entries.iterator()
        while (bytes > maxBytes && oldest.hasNext()) {
            val (key, length) = oldest.next()
            if (entry(key).delete() || !entry(key).exists()) { bytes -= length; oldest.remove() }
        }
    }

    private fun entry(key: String): File {
        require(isHexKey(key, key.length))
        return File(directory, "$key.webp")
    }

    private fun isHexKey(value: String, length: Int): Boolean {
        if (length != 64) return false
        for (index in 0 until 64) {
            val c = value[index]
            if (c !in '0'..'9' && c !in 'a'..'f') return false
        }
        return true
    }

    private class ScannedEntry(val key: String, val length: Long, val lastModified: Long)

    companion object {
        private const val MAX_ENTRY_BYTES = 4_000_000L
        private const val MTIME_TOUCH_INTERVAL_MS = 60_000L
    }
}
