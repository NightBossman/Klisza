package pl.nightbosman.klisza.core.model

import java.security.MessageDigest

/** Covers larger than a 4-column tile ask for their own edge, rounded up to a 90 px step to keep cache keys stable. */
fun coverEdgePx(sizePx: Int): Int? = if (sizePx <= 1080 / GridDensity.COLS_4.columns) null else (sizePx + 89) / 90 * 90

data class ThumbnailRequest(val uri: String, val mediaId: String, val generation: Long,
    val modifiedAtMs: Long, val sizeBytes: Long, val density: GridDensity = GridDensity.COLS_4,
    val mediaType: MediaType = MediaType.IMAGE, val coverEdgePx: Int? = null) {
    val edgePx: Int get() = coverEdgePx ?: (1080 / density.columns)
    val cacheKey: String get() {
        val digest = MessageDigest.getInstance("SHA-256")
        listOf("1", uri, mediaId, generation.toString(), modifiedAtMs.toString(), sizeBytes.toString(),
            edgePx.toString(), mediaType.name).forEach { value ->
            val bytes = value.toByteArray(Charsets.UTF_8)
            digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.size).array())
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

object ThumbnailMemory {
    fun budgetBytes(memoryClassMb: Int, lowRam: Boolean): Int =
        ((memoryClassMb.toLong() * 1024 * 1024) / if (lowRam) 16 else 8)
            .coerceIn(8L * 1024 * 1024, 96L * 1024 * 1024).toInt()
}
