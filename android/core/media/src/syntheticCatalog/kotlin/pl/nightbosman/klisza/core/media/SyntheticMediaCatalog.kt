package pl.nightbosman.klisza.core.media

data class SyntheticMediaRecord(
    val id: Long,
    val relativePath: String,
    val assetName: String,
    val templateName: String,
    val detectedFormat: String,
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val takenAt: Long,
    val sourceApp: String?,
)

class SyntheticMediaCatalog(override val size: Int = 10_000) : AbstractList<SyntheticMediaRecord>() {
    init { require(size in 1..10_000) }

    override fun get(index: Int): SyntheticMediaRecord {
        if (index !in indices) throw IndexOutOfBoundsException("index=$index size=$size")
        val video = index % 10 == 9
        val asset = index % IMAGE_COUNT
        val portraitVideo = index % 20 == 19
        val dimensions = if (video) {
            if (portraitVideo) 180 to 320 else 320 to 180
        } else imageDimensions(asset)
        val format = if (video) { if (portraitVideo) "webm" else "mp4" } else "png"
        val templateName = if (video) { if (portraitVideo) "portrait.webm" else "landscape.mp4" } else "image-$asset.png"
        val folder = if (video) "Movies/Demo" else "Pictures/Demo-${index % 20}"
        val relativePath = "$folder/demo-${index.toString().padStart(5, '0')}.$format"
        return SyntheticMediaRecord(
            id = index.toLong() + 1,
            relativePath = relativePath,
            assetName = relativePath,
            templateName = templateName,
            detectedFormat = format,
            width = dimensions.first,
            height = dimensions.second,
            durationMs = if (video) { if (portraitVideo) 1_000L else 2_000L } else null,
            takenAt = 1_791_028_800_000L - index * 600_000L,
            sourceApp = null,
        )
    }

    companion object {
        const val IMAGE_COUNT = 64

        fun imageDimensions(asset: Int): Pair<Int, Int> {
            require(asset in 0 until IMAGE_COUNT)
            return when (asset % 3) {
                0 -> 480 to 320
                1 -> 320 to 480
                else -> 512 to 512
            }
        }
    }
}
