package pl.nightbosman.klisza.core.model

import com.madebyevan.thumbhash.ThumbHash

data class ThumbHashImage(val width: Int, val height: Int, val rgba: ByteArray)

object ThumbHashCodec {
    fun encode(width: Int, height: Int, rgba: ByteArray): ByteArray {
        require(width in 1..100 && height in 1..100)
        require(rgba.size == width * height * 4)
        return ThumbHash.rgbaToThumbHash(width, height, rgba)
    }

    fun decode(hash: ByteArray): ThumbHashImage? {
        if (hash.size < 5) return null
        val alpha = hash[2].toInt() and 128 != 0
        val shortSide = hash[3].toInt() and 7
        if (shortSide == 0 || alpha && shortSide > 5) return null
        val landscape = hash[4].toInt() and 128 != 0
        val longSide = if (alpha) 5 else 7
        val nx = maxOf(3, if (landscape) longSide else shortSide)
        val ny = maxOf(3, if (landscape) shortSide else longSide)
        var ac = 10 + if (alpha) 14 else 0
        for (y in 0 until ny) for (x in 0 until nx) {
            if ((x != 0 || y != 0) && x * ny < nx * (ny - y)) ac++
        }
        val expected = (if (alpha) 6 else 5) + (ac + 1) / 2
        if (hash.size != expected) return null
        val image = ThumbHash.thumbHashToRGBA(hash)
        return ThumbHashImage(image.width, image.height, image.rgba)
    }
}
