package pl.nightbosman.klisza.core.media

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

internal object PerceptualHash {
    private const val SAMPLE = 32
    private const val FREQUENCIES = 8
    private const val MIN_VARIANCE = 16.0
    private val basis = Array(FREQUENCIES) { frequency ->
        DoubleArray(SAMPLE) { position ->
            if (frequency == 0) 1.0 / sqrt(2.0) else cos(PI * (position + 0.5) * frequency / SAMPLE)
        }
    }

    fun encode(bitmap: Bitmap): Long? {
        val sample = Bitmap.createScaledBitmap(bitmap, SAMPLE, SAMPLE, true)
        val pixels = IntArray(SAMPLE * SAMPLE)
        try { sample.getPixels(pixels, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE) }
        finally { if (sample !== bitmap) sample.recycle() }
        val luminance = DoubleArray(pixels.size) { index ->
            val pixel = pixels[index]
            val alpha = (pixel ushr 24) / 255.0
            val rgb = (0.2126 * (pixel ushr 16 and 255) + 0.7152 * (pixel ushr 8 and 255) + 0.0722 * (pixel and 255))
            rgb * alpha + 127.5 * (1 - alpha)
        }
        val mean = luminance.average()
        if (luminance.sumOf { (it - mean) * (it - mean) } / luminance.size < MIN_VARIANCE) return null

        val rows = Array(SAMPLE) { y ->
            DoubleArray(FREQUENCIES) { u ->
                basis[u].indices.sumOf { x -> (luminance[y * SAMPLE + x] - mean) * basis[u][x] }
            }
        }
        val coefficients = DoubleArray(FREQUENCIES * FREQUENCIES - 1) { index ->
            val u = (index + 1) % FREQUENCIES
            val v = (index + 1) / FREQUENCIES
            rows.indices.sumOf { y -> rows[y][u] * basis[v][y] }
        }
        val median = coefficients.sortedArray()[coefficients.size / 2]
        var hash = 0L
        coefficients.forEachIndexed { index, coefficient ->
            if (coefficient > median + 1e-6) hash = hash or (1L shl index)
        }
        return hash
    }
}
