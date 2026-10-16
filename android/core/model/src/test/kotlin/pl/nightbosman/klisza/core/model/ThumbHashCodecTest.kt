package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class ThumbHashCodecTest {
    @Test fun referenceJavaScriptVectorsDecodeAndKeepTheirAspectRatio() {
        for ((hex, dimensions) in mapOf(
            "dec605658eb57c4338649710598787ef5866703f53" to (32 to 23),
            "9fa68524042666e86b07a57327bc0574a53087478778888007" to (26 to 32),
            "1ff8811d060786d509d4d993c5bb06f8652a158161a5945006" to (32 to 32),
            "dff73d09827877778888088720780d8687" to (32 to 5))) {
            val hash = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val image = requireNotNull(ThumbHashCodec.decode(hash))
            assertEquals(dimensions.first, image.width)
            assertEquals(dimensions.second, image.height)
            assertEquals(image.width * image.height * 4, image.rgba.size)
        }
    }

    @Test fun encodingMatchesTheUpstreamJavaReferenceAndDecodesJavaScriptPixels() {
        val rgba = ByteArray(4 * 3 * 4) { i -> if (i % 4 == 3) 255.toByte() else (i / 4 * 29 + i % 4 * 67).toByte() }
        val expected = "dec605658eb58c4338649810598888ef5866803f53".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertArrayEquals(expected, ThumbHashCodec.encode(4, 3, rgba))
        val jsHash = "dec605658eb57c4338649710598787ef5866703f53".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val decoded = requireNotNull(ThumbHashCodec.decode(jsHash)).rgba
        val expectedPixels = intArrayOf(0, 51, 253, 255, 71, 47, 255, 255)
        val actualPixels = decoded.take(4) + decoded.takeLast(4)
        expectedPixels.forEachIndexed { index, value -> assertTrue(kotlin.math.abs((actualPixels[index].toInt() and 255) - value) <= 1) }
    }

    @Test fun solidColorsAndTransparencySurviveEncoding() {
        for (alpha in listOf(0, 128, 255)) {
            val rgba = ByteArray(16 * 16 * 4) { i -> when (i % 4) { 0 -> 220.toByte(); 1 -> 40; 2 -> 80; else -> alpha.toByte() } }
            val hash = ThumbHashCodec.encode(16, 16, rgba)
            assertTrue(hash.size in 15..30)
            val decoded = requireNotNull(ThumbHashCodec.decode(hash))
            for (pixel in 0 until decoded.width * decoded.height) {
                assertTrue(kotlin.math.abs((decoded.rgba[pixel * 4 + 3].toInt() and 255) - alpha) <= 9)
                if (alpha > 0) assertTrue(kotlin.math.abs((decoded.rgba[pixel * 4].toInt() and 255) - 220) <= 9)
            }
        }
    }

    @Test fun rejectsInvalidInputsAndCorruptCachedHashes() {
        assertThrows(IllegalArgumentException::class.java) { ThumbHashCodec.encode(0, 1, ByteArray(0)) }
        assertThrows(IllegalArgumentException::class.java) { ThumbHashCodec.encode(101, 1, ByteArray(404)) }
        assertThrows(IllegalArgumentException::class.java) { ThumbHashCodec.encode(1, 1, ByteArray(3)) }
        assertNull(ThumbHashCodec.decode(ByteArray(4)))
        assertNull(ThumbHashCodec.decode(ByteArray(25)))
        val hash = ThumbHashCodec.encode(2, 3, ByteArray(24) { 255.toByte() })
        for (size in hash.indices) assertNull(ThumbHashCodec.decode(hash.copyOf(size)))
        assertNull(ThumbHashCodec.decode(hash + 0))
    }
}
