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
        val size = pixels.size
        val luminance = DoubleArray(size)
        var sum = 0.0
        for (i in 0 until size) {
            val luma = previewLuma(pixels[i])
            luminance[i] = luma
            sum += luma
        }
        val mean = sum / size
        var varianceSum = 0.0
        for (i in 0 until size) {
            val diff = luminance[i] - mean
            luminance[i] = diff
            varianceSum += diff * diff
        }
        if (varianceSum / size < MIN_VARIANCE) return null

        val rows = DoubleArray(SAMPLE * FREQUENCIES)
        for (y in 0 until SAMPLE) {
            val rowOffset = y * SAMPLE
            val outOffset = y * FREQUENCIES
            for (u in 0 until FREQUENCIES) {
                val bu = basis[u]
                var acc = 0.0
                for (x in 0 until SAMPLE) acc += luminance[rowOffset + x] * bu[x]
                rows[outOffset + u] = acc
            }
        }
        val coeffCount = FREQUENCIES * FREQUENCIES - 1
        val coefficients = DoubleArray(coeffCount)
        for (index in 0 until coeffCount) {
            val u = (index + 1) % FREQUENCIES
            val v = (index + 1) / FREQUENCIES
            val bv = basis[v]
            var acc = 0.0
            for (y in 0 until SAMPLE) acc += rows[y * FREQUENCIES + u] * bv[y]
            coefficients[index] = acc
        }
        val median = coefficients.sortedArray()[coeffCount / 2]
        var hash = 0L
        for (index in 0 until coeffCount) {
            if (coefficients[index] > median + 1e-6) hash = hash or (1L shl index)
        }
        return hash
    }
}
