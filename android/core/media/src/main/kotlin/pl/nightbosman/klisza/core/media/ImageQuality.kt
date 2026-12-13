package pl.nightbosman.klisza.core.media

internal data class ImageQuality(val meanBrightness: Double, val laplacianVariance: Double?) {
    companion object {
        fun measure(pixels: IntArray, width: Int, height: Int): ImageQuality {
            val size = pixels.size
            val luma = DoubleArray(size)
            var totalLuma = 0.0
            for (i in 0 until size) {
                val value = previewLuma(pixels[i])
                luma[i] = value
                totalLuma += value
            }
            val brightness = if (size == 0) Double.NaN else (totalLuma / size) / 255.0
            if (width < 3 || height < 3) return ImageQuality(brightness, null)

            var sum = 0.0
            var sumOfSquares = 0.0
            for (y in 1 until height - 1) {
                val row = y * width
                for (x in 1 until width - 1) {
                    val i = row + x
                    val laplacian = luma[i - width] + luma[i + width] + luma[i - 1] + luma[i + 1] - 4.0 * luma[i]
                    sum += laplacian
                    sumOfSquares += laplacian * laplacian
                }
            }
            val count = (width - 2) * (height - 2)
            val mean = sum / count
            return ImageQuality(brightness, (sumOfSquares / count - mean * mean).coerceAtLeast(0.0))
        }
    }
}

internal fun previewLuma(argb: Int): Double {
    val luma = 0.2126 * (argb ushr 16 and 255) + 0.7152 * (argb ushr 8 and 255) + 0.0722 * (argb and 255)
    val a = argb ushr 24
    if (a == 255) return luma
    val alpha = a / 255.0
    return luma * alpha + 127.5 * (1.0 - alpha)
}
