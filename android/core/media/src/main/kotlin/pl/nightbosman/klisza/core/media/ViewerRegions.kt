package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import kotlin.math.ceil
import kotlin.math.floor

data class ViewerRegion(val bitmap: Bitmap, val bounds: RectF, val sample: Int)

class ViewerRegions private constructor(private val decoder: BitmapRegionDecoder, exif: ExifInterface?) : AutoCloseable {
    private val orientation = Matrix().apply {
        if (exif?.isFlipped == true) postScale(-1f, 1f)
        postRotate(exif?.rotationDegrees?.toFloat() ?: 0f)
        val bounds = RectF(0f, 0f, decoder.width.toFloat(), decoder.height.toFloat())
        mapRect(bounds)
        postTranslate(-bounds.left, -bounds.top)
    }
    private val source = Matrix().also { orientation.invert(it) }
    private val oriented = RectF(0f, 0f, decoder.width.toFloat(), decoder.height.toFloat()).apply { orientation.mapRect(this) }

    fun fitsWithin(width: Int, height: Int): Boolean = oriented.width() <= width && oriented.height() <= height

    fun decode(visible: RectF, displayWidth: Float, previous: ViewerRegion?): ViewerRegion? {
        val sample = Integer.highestOneBit((oriented.width() / displayWidth).toInt().coerceAtLeast(1))
        if (previous?.sample == sample && previous.bounds.contains(visible)) return previous
        val bounds = RectF(visible).apply {
            inset(-width() * .15f, -height() * .15f)
            intersect(0f, 0f, 1f, 1f)
            set(left * oriented.width(), top * oriented.height(), right * oriented.width(), bottom * oriented.height())
        }
        source.mapRect(bounds)
        val raw = Rect(floor(bounds.left).toInt().coerceAtLeast(0), floor(bounds.top).toInt().coerceAtLeast(0),
            ceil(bounds.right).toInt().coerceAtMost(decoder.width), ceil(bounds.bottom).toInt().coerceAtMost(decoder.height))
        if (raw.isEmpty) return null
        var safeSample = sample
        while (ceil(raw.width().toDouble() / safeSample) * ceil(raw.height().toDouble() / safeSample) > 4_194_304) {
            safeSample *= 2
        }
        if (previous?.sample == safeSample && previous.bounds.contains(visible)) return previous
        val decoded = decoder.decodeRegion(raw, BitmapFactory.Options().apply { inSampleSize = safeSample }) ?: return null
        val orientedBitmap = if (orientation.isIdentity) decoded else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, orientation, false).also {
                if (it !== decoded) decoded.recycle()
            }
        }
        val bitmap = orientedBitmap.copy(Bitmap.Config.HARDWARE, false)?.also {
            orientedBitmap.recycle()
        } ?: orientedBitmap
        bounds.set(raw)
        orientation.mapRect(bounds)
        bounds.set(bounds.left / oriented.width(), bounds.top / oriented.height(),
            bounds.right / oriented.width(), bounds.bottom / oriented.height())
        return ViewerRegion(bitmap, bounds, safeSample)
    }

    override fun close() = decoder.recycle()

    companion object {
        fun open(resolver: ContentResolver, uri: Uri): ViewerRegions? {
            val pfd = resolver.openFileDescriptor(uri, "r") ?: return null
            pfd.use { descriptor ->
                val fd = descriptor.fileDescriptor
                val exif = if (trySeek(fd, 0L)) {
                    val parsed = try { ExifInterface(fd) } catch (_: IOException) { null }
                    if (trySeek(fd, 0L)) {
                        val decoder = BitmapRegionDecoder.newInstance(descriptor) ?: return null
                        return create(decoder, parsed)
                    }
                    parsed
                } else {
                    try { resolver.openInputStream(uri)?.use { ExifInterface(it) } } catch (_: IOException) { null }
                }
                val decoder = resolver.openFileDescriptor(uri, "r")?.use { BitmapRegionDecoder.newInstance(it) }
                    ?: return null
                return create(decoder, exif)
            }
        }

        private fun create(decoder: BitmapRegionDecoder, exif: ExifInterface?): ViewerRegions? {
            if (decoder.width <= 0 || decoder.height <= 0) {
                decoder.recycle()
                return null
            }
            return ViewerRegions(decoder, exif)
        }
    }
}
