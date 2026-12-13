package pl.nightbosman.klisza.core.media

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

object TextureMetadata {
    const val MAX_BYTES = 2_097_152
    private const val PNG_HEADER = 0x89504e47.toInt()
    private const val PNG_HEADER_END = 0x0d0a1a0a
    private const val PNG_EXIF = 0x65584966
    private const val PNG_IMAGE = 0x49444154
    private const val PNG_END = 0x49454e44
    private const val RIFF_HEADER = 0x52494646
    private const val WEBP_HEADER = 0x57454250
    private const val WEBP_EXIF = 0x45584946
    private const val WEBP_LOSSY_IMAGE = 0x56503820
    private const val WEBP_LOSSLESS_IMAGE = 0x5650384c
    private const val WEBP_ANIMATION_FRAME = 0x414e4d46

    fun isPngOrWebpWithoutExif(stream: InputStream): Boolean {
        val buffered = if (stream is BufferedInputStream) stream else BufferedInputStream(stream, 4096)
        val input = DataInputStream(buffered)
        return try {
            when (input.readInt()) {
                PNG_HEADER -> input.readInt() == PNG_HEADER_END && input.pngWithoutExif()
                RIFF_HEADER -> input.webpWithoutExif()
                else -> false
            }
        } catch (_: IOException) {
            false
        }
    }

    private fun DataInputStream.pngWithoutExif(): Boolean {
        var remaining = MAX_BYTES - 8
        var image = false
        while (remaining >= 12) {
            val size = readInt()
            val tag = readInt()
            if (size !in 0..(remaining - 12) || tag == PNG_EXIF) return false
            if (tag == PNG_IMAGE) image = true
            if (skipBytes(size + 4) != size + 4) return false
            if (tag == PNG_END) return image && size == 0
            remaining -= size + 12
        }
        return false
    }

    private fun DataInputStream.webpWithoutExif(): Boolean {
        val size = Integer.reverseBytes(readInt())
        if (size !in 12..(MAX_BYTES - 8) || readInt() != WEBP_HEADER) return false
        var remaining = size - 4
        var image = false
        while (remaining >= 8) {
            val tag = readInt()
            val chunk = Integer.reverseBytes(readInt())
            if (chunk !in 0..(remaining - 8) || tag == WEBP_EXIF) return false
            if (tag == WEBP_LOSSY_IMAGE || tag == WEBP_LOSSLESS_IMAGE || tag == WEBP_ANIMATION_FRAME) image = true
            val padded = chunk + (chunk and 1)
            if (padded > remaining - 8 || skipBytes(padded) != padded) return false
            remaining -= padded + 8
        }
        return image && remaining == 0
    }
}
