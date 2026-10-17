package pl.nightbosman.klisza.core.media

import java.io.File
import java.io.IOException

class ThumbnailDiskCache(private val directory: File, private val maxBytes: Long = 512_000_000) {
    private val entries = LinkedHashMap<String, Long>(16, 0.75f, true)
    private var initialized = false
    private var bytes = 0L
    init { require(maxBytes > 0) }

    @Synchronized fun read(key: String): ByteArray? {
        initialize()
        val length = entries[key] ?: return null
        val file = entry(key)
        return try {
            if (length > MAX_ENTRY_BYTES || file.length() != length) throw IOException("Invalid thumbnail")
            file.readBytes().also { file.setLastModified(System.currentTimeMillis()) }
        } catch (_: IOException) { remove(key); null }
    }

    @Synchronized fun write(key: String, data: ByteArray) {
        val target = entry(key)
        initialize()
        if (data.size > minOf(maxBytes, MAX_ENTRY_BYTES)) return
        val temporary = File(directory, "$key.tmp")
        try {
            temporary.outputStream().use { it.write(data) }
            if (!temporary.renameTo(target)) throw IOException("Thumbnail publication failed")
            bytes -= entries.put(key, data.size.toLong()) ?: 0
            bytes += data.size
            trim()
        } finally { temporary.delete() }
    }

    @Synchronized fun remove(key: String) {
        initialize()
        if (entry(key).delete() || !entry(key).exists()) bytes -= entries.remove(key) ?: 0
    }

    private fun initialize() {
        if (initialized) return
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Thumbnail cache unavailable")
        directory.listFiles()?.sortedBy { it.lastModified() }?.forEach { file ->
            if (file.name.matches(Regex("[a-f0-9]{64}\\.webp")) && file.length() <= MAX_ENTRY_BYTES) {
                entries[file.name.removeSuffix(".webp")] = file.length()
                bytes += file.length()
            } else file.delete()
        }
        initialized = true
        trim()
    }

    private fun trim() {
        val oldest = entries.iterator()
        while (bytes > maxBytes && oldest.hasNext()) {
            val (key, length) = oldest.next()
            if (entry(key).delete() || !entry(key).exists()) { bytes -= length; oldest.remove() }
        }
    }

    private fun entry(key: String): File {
        require(key.matches(Regex("[a-f0-9]{64}")))
        return File(directory, "$key.webp")
    }

    companion object { private const val MAX_ENTRY_BYTES = 4_000_000L }
}
