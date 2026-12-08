package pl.nightbosman.klisza.core.model

import java.security.MessageDigest

/** Covers larger than a 4-column tile ask for their own edge, rounded up to a 90 px step to keep cache keys stable. */
fun coverEdgePx(sizePx: Int): Int? = if (sizePx <= 1080 / GridDensity.COLS_4.columns) null else (sizePx + 89) / 90 * 90

data class ThumbnailRequest(val uri: String, val mediaId: String, val generation: Long,
    val modifiedAtMs: Long, val sizeBytes: Long, val density: GridDensity = GridDensity.COLS_4,
    val mediaType: MediaType = MediaType.IMAGE, val coverEdgePx: Int? = null) {
    val edgePx: Int get() = coverEdgePx ?: (1080 / density.columns)
    // Lazy SHA-256 keeps disk filenames deterministic without hashing on UI-thread RAM peeks.
    val cacheKey: String by lazy(LazyThreadSafetyMode.PUBLICATION) { computeCacheKey() }

    fun matchesVersion(other: ThumbnailRequest): Boolean = uri == other.uri && mediaId == other.mediaId &&
        generation == other.generation && modifiedAtMs == other.modifiedAtMs &&
        sizeBytes == other.sizeBytes && mediaType == other.mediaType

    private fun computeCacheKey(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val length = ByteArray(4)
        fun updateField(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            val n = bytes.size
            length[0] = (n ushr 24).toByte()
            length[1] = (n ushr 16).toByte()
            length[2] = (n ushr 8).toByte()
            length[3] = n.toByte()
            digest.update(length)
            digest.update(bytes)
        }
        updateField("1"); updateField(uri); updateField(mediaId); updateField(generation.toString())
        updateField(modifiedAtMs.toString()); updateField(sizeBytes.toString())
        updateField(edgePx.toString()); updateField(mediaType.name)
        val raw = digest.digest()
        val chars = CharArray(raw.size * 2)
        for (i in raw.indices) {
            val v = raw[i].toInt() and 0xff
            chars[i * 2] = HEX[v ushr 4]
            chars[i * 2 + 1] = HEX[v and 0x0f]
        }
        return String(chars)
    }

    private companion object {
        private val HEX = "0123456789abcdef".toCharArray()
    }
}

object ThumbnailMemory {
    fun budgetBytes(memoryClassMb: Int, lowRam: Boolean): Int =
        ((memoryClassMb.toLong() * 1024 * 1024) / if (lowRam) 16 else 8)
            .coerceIn(8L * 1024 * 1024, 96L * 1024 * 1024).toInt()

    // Hardware bitmaps live in native graphics memory, so non-low-RAM phones can keep ~10 screens warm.
    fun hardwareBudgetBytes(memoryClassMb: Int, largeMemoryClassMb: Int, lowRam: Boolean): Int {
        if (lowRam) return budgetBytes(memoryClassMb, true)
        val referenceMb = maxOf(memoryClassMb, largeMemoryClassMb)
        return ((referenceMb.toLong() * 1024 * 1024) / 5)
            .coerceIn(16L * 1024 * 1024, 96L * 1024 * 1024).toInt()
    }
}
