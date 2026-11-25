package pl.nightbosman.klisza.core.model

data class CacheFolderSample(val name: String, val width: Int, val height: Int, val bytes: Long,
    val pngOrWebpWithoutExif: Boolean)

object CacheFolderSuggestion {
    const val SAMPLE_LIMIT = 24
    private val mediaRoots = setOf("dcim", "pictures", "movies", "download")
    private val hexName = Regex("[a-f0-9]{8,64}", RegexOption.IGNORE_CASE)

    fun outsideMediaRoots(path: String): Boolean = path.substringBefore('/').lowercase() !in mediaRoots

    fun matches(path: String, gameOwner: Boolean, fileCount: Int, sample: List<CacheFolderSample>): Boolean {
        val location = outsideMediaRoots(path)
        if ((!location && !gameOwner) || sample.isEmpty()) return false
        val sizes = sample.map { it.bytes }.sorted()
        val median = sizes[sizes.size / 2]
        val smallAndUniform = fileCount >= 12 && median in 1..262_144 &&
            sizes.count { it in (median + 1) / 2..median * 2 } * 4 >= sizes.size * 3
        val stems = sample.map { it.name.substringBeforeLast('.') }
        val numbers = stems.mapNotNull { it.toLongOrNull()?.takeIf { number -> number in 0..9_999_999_999_999_999 } }.toSet()
        val generatedNames = stems.count { stem ->
            hexName.matches(stem) || stem.toLongOrNull()?.let {
                it in numbers && (it - 1 in numbers || it + 1 in numbers)
            } == true
        }
        val signals = listOf(location, gameOwner,
            sample.count { it.pngOrWebpWithoutExif } * 2 > sample.size,
            sample.count { it.width.isPowerOfTwo() && it.height.isPowerOfTwo() } * 2 > sample.size,
            generatedNames * 2 > sample.size,
            smallAndUniform)
        return signals.count { it } >= 3
    }

    private fun Int.isPowerOfTwo() = this > 1 && (this and (this - 1)) == 0
}
