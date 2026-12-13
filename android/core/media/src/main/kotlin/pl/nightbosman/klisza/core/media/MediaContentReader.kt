package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.exifinterface.media.ExifInterface
import java.io.BufferedInputStream
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.*

data class MediaContentMetadata(
    val detectedFormat: DetectedFormat?,
    val dimensions: MediaDimensions?,
    val thumbHash: ByteArray?,
    val exifTakenAtMs: Long? = null,
    val isAnimated: Boolean = false,
    val isMotionPhoto: Boolean = false,
    val isHdr: Boolean = false,
    val stats: MediaStatsMetadata = MediaStatsMetadata(),
    val cleanerImage: CleanerImageMetadata? = null,
)

data class MediaStatsMetadata(val cameraModel: String? = null, val videoFrameRate: Int? = null)
data class CleanerImageMetadata(
    val perceptualHash: Long?,
    val hasExif: Boolean,
    val cameraModel: String?,
    val meanBrightness: Double?,
    val laplacianVariance: Double?,
)

class MediaContentReader(private val resolver: ContentResolver,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() }) {
    suspend fun read(uri: Uri, mediaType: MediaType): MediaContentMetadata = withContext(dispatcher) {
        var format: DetectedFormat? = null
        var exifTakenAtMs: Long? = null
        var motion = false
        var hdr = false
        var animated = false
        var stats = MediaStatsMetadata()
        var hasExif = false
        var perceptualHash: Long? = null
        var quality: ImageQuality? = null
        val dimensions: MediaDimensions?
        val preview: Bitmap?
        if (mediaType == MediaType.VIDEO) {
            val videoResult = readVideoWithFormat(uri) { video ->
                val transfer = video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()
                hdr = transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG
                stats = MediaStatsMetadata(videoFrameRate = video.averageFrameRate())
            }
            format = videoResult.first
            dimensions = videoResult.second
            preview = videoResult.third
        } else {
            val (detected, exif) = readFormatAndExif(uri)
            format = detected
            currentCoroutineContext().ensureActive()
            exif?.let {
                hasExif = it.hasEmbeddedExif()
                stats = MediaStatsMetadata(cameraModel = it.cameraModel())
                exifTakenAtMs = ExifDateParser.parse(it.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                    it.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                    it.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL), zone())
                val traits = XmpTraits.read(it.getAttribute(ExifInterface.TAG_XMP))
                motion = traits.motion; hdr = traits.hdr
            }
            val decoded = decodeImageAndTraits(uri, exif)
            animated = decoded.animated
            hdr = hdr || decoded.hdr
            dimensions = decoded.dimensions
            preview = decoded.preview
        }
        val hash = preview?.let { bitmap ->
            try {
                currentCoroutineContext().ensureActive()
                val pixels = bitmap.readPixels()
                if (mediaType == MediaType.IMAGE) {
                    perceptualHash = PerceptualHash.encode(bitmap)
                    quality = ImageQuality.measure(pixels, bitmap.width, bitmap.height)
                }
                encode(bitmap.width, bitmap.height, pixels)
            } finally { bitmap.recycle() }
        }
        currentCoroutineContext().ensureActive()
        val cleanerImage = if (mediaType == MediaType.IMAGE) {
            CleanerImageMetadata(perceptualHash, hasExif, stats.cameraModel, quality?.meanBrightness, quality?.laplacianVariance)
        } else null
        MediaContentMetadata(format, dimensions, hash, exifTakenAtMs, animated, motion, hdr, stats, cleanerImage)
    }

    suspend fun readCleanerImage(uri: Uri, includeSimilarity: Boolean): CleanerImageMetadata = withContext(dispatcher) {
        val exif = readExif(uri)
        var hash: Long? = null
        val preview = decodeImageAndTraits(uri, exif).preview
        val quality = preview?.let { bitmap ->
            try {
                currentCoroutineContext().ensureActive()
                if (includeSimilarity) hash = PerceptualHash.encode(bitmap)
                ImageQuality.measure(bitmap.readPixels(), bitmap.width, bitmap.height)
            } finally { bitmap.recycle() }
        }
        CleanerImageMetadata(hash, includeSimilarity && exif?.hasEmbeddedExif() == true, exif?.cameraModel(),
            quality?.meanBrightness, quality?.laplacianVariance)
    }

    suspend fun readStats(uri: Uri, mediaType: MediaType): MediaStatsMetadata = withContext(dispatcher) {
        when (mediaType) {
            MediaType.IMAGE -> MediaStatsMetadata(cameraModel = readExif(uri)?.cameraModel())
            MediaType.VIDEO -> MediaStatsMetadata(videoFrameRate = withVideo(uri) { it.averageFrameRate() })
        }
    }

    private fun readExif(uri: Uri): ExifInterface? {
        val asset = try { resolver.openAssetFileDescriptor(uri, "r") } catch (_: IOException) { null }
        if (asset != null) {
            asset.use {
                if (it.startOffset == 0L && trySeek(it.fileDescriptor, 0L)) {
                    return try { ExifInterface(it.fileDescriptor) } catch (_: IOException) { null }
                }
            }
        }
        return open(uri).use { try { ExifInterface(it) } catch (_: IOException) { null } }
    }

    private fun readFormatAndExif(uri: Uri): Pair<DetectedFormat?, ExifInterface?> {
        val asset = try { resolver.openAssetFileDescriptor(uri, "r") } catch (_: IOException) { null }
        if (asset != null) {
            asset.use {
                val fd = it.fileDescriptor
                if (it.startOffset == 0L && trySeek(fd, 0L)) {
                    val format = FormatDetector.detect(BufferedInputStream(NonClosingFdStream(fd), 256))
                    if (trySeek(fd, 0L)) {
                        val exif = try { ExifInterface(fd) } catch (_: IOException) { null }
                        return format to exif
                    }
                    return format to readExif(uri)
                }
            }
        }
        val format = open(uri).use { FormatDetector.detect(it) }
        return format to readExif(uri)
    }

    private class DecodedImage(val dimensions: MediaDimensions?, val preview: Bitmap?, val animated: Boolean, val hdr: Boolean)

    private fun decodeImageAndTraits(uri: Uri, exif: ExifInterface?): DecodedImage {
        val rotation = exif?.rotationDegrees ?: 0
        var animated = false
        var hdr = false
        var displayWidth = 0
        var displayHeight = 0
        try {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                animated = info.isAnimated
                hdr = Build.VERSION.SDK_INT >= 34 &&
                    (info.colorSpace == ColorSpace.get(ColorSpace.Named.BT2020_HLG) ||
                        info.colorSpace == ColorSpace.get(ColorSpace.Named.BT2020_PQ))
                displayWidth = info.size.width
                displayHeight = info.size.height
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                val maxSide = maxOf(displayWidth, displayHeight)
                if (maxSide > 100) {
                    val scale = 100.0 / maxSide
                    decoder.setTargetSize(maxOf(1, (displayWidth * scale).toInt()), maxOf(1, (displayHeight * scale).toInt()))
                }
            }
            val rawWidth = if (rotation % 180 == 0) displayWidth else displayHeight
            val rawHeight = if (rotation % 180 == 0) displayHeight else displayWidth
            val dimensions = if (rawWidth > 0 && rawHeight > 0) MediaDimensions(rawWidth, rawHeight, rotation) else null
            return DecodedImage(dimensions, bitmap, animated, hdr)
        } catch (_: ImageDecoder.DecodeException) {
            return decodeImageFallback(uri, exif, animated, hdr)
        }
    }

    private fun decodeImageFallback(uri: Uri, exif: ExifInterface?, animated: Boolean, hdr: Boolean): DecodedImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val rotation = exif?.rotationDegrees ?: 0
        val dimensions = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            MediaDimensions(bounds.outWidth, bounds.outHeight, rotation)
        } else return DecodedImage(null, null, animated, hdr)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(dimensions.width, dimensions.height)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = open(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: return DecodedImage(dimensions, null, animated, hdr)
        val transform = Matrix().apply {
            if (exif?.isFlipped == true) postScale(-1f, 1f)
            postRotate(rotation.toFloat())
        }
        val oriented = try { Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true) }
            catch (error: Throwable) { bitmap.recycle(); throw error }
        if (oriented !== bitmap) bitmap.recycle()
        return DecodedImage(dimensions, fitPreview(oriented), animated, hdr)
    }

    private fun readVideoWithFormat(uri: Uri, readMetadata: (MediaMetadataRetriever) -> Unit):
        Triple<DetectedFormat?, MediaDimensions?, Bitmap?> {
        val descriptor = resolver.openAssetFileDescriptor(uri, "r") ?: throw IOException("Media provider unavailable")
        descriptor.use { asset ->
            val format = if (trySeek(asset.fileDescriptor, asset.startOffset)) {
                val detected = FormatDetector.detect(BufferedInputStream(NonClosingFdStream(asset.fileDescriptor), 256))
                trySeek(asset.fileDescriptor, asset.startOffset)
                detected
            } else open(uri).use { FormatDetector.detect(it) }
            val result = try {
                MediaMetadataRetriever().use { retriever ->
                    setVideoSource(retriever, asset)
                    readMetadata(retriever)
                    val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    val validRotation = rotation == 0 || rotation == 90 || rotation == 180 || rotation == 270
                    val dimensions = if (width > 0 && height > 0 && validRotation) MediaDimensions(width, height, rotation) else null
                    // The platform returns a frame with the video's rotation already applied.
                    val frame = try { retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 100, 100) }
                        catch (_: IllegalStateException) { null }
                        catch (_: IllegalArgumentException) { null }
                    dimensions to frame?.let(::fitPreview)
                }
            } catch (_: IllegalArgumentException) { null to null }
            return Triple(format, result.first, result.second)
        }
    }

    private fun <T> withVideo(uri: Uri, read: (MediaMetadataRetriever) -> T): T? = try {
        MediaMetadataRetriever().use { retriever ->
            val descriptor = resolver.openAssetFileDescriptor(uri, "r") ?: throw IOException("Media provider unavailable")
            descriptor.use {
                setVideoSource(retriever, it)
                read(retriever)
            }
        }
    } catch (_: IllegalArgumentException) { null }

    private fun setVideoSource(retriever: MediaMetadataRetriever, descriptor: AssetFileDescriptor) {
        if (descriptor.declaredLength >= 0) retriever.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.declaredLength)
        else retriever.setDataSource(descriptor.fileDescriptor)
    }

    private fun trySeek(fd: FileDescriptor, offset: Long): Boolean = try {
        Os.lseek(fd, offset, OsConstants.SEEK_SET)
        true
    } catch (_: ErrnoException) {
        false
    }

    private class NonClosingFdStream(fd: FileDescriptor) : InputStream() {
        private val delegate = FileInputStream(fd)
        override fun read(): Int = delegate.read()
        override fun read(b: ByteArray, off: Int, len: Int): Int = delegate.read(b, off, len)
        override fun skip(n: Long): Long = delegate.skip(n)
        override fun close() = Unit
    }

    private fun ExifInterface.cameraModel() = getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf(String::isNotEmpty)

    // ExifInterface can synthesize values without having read an embedded tag.
    private fun ExifInterface.hasEmbeddedExif() = EMBEDDED_EXIF_TAGS.any { tag ->
        getAttributeRange(tag)?.firstOrNull()?.let { it >= 0 } == true
    }

    private fun MediaMetadataRetriever.averageFrameRate(): Int? {
        val frames = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull()
        val durationMs = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        if (frames == null || frames <= 0 || durationMs == null || durationMs <= 0) return null
        return (frames * 1_000.0 / durationMs).roundToInt().takeIf { it > 0 }
    }

    private fun open(uri: Uri) = resolver.openInputStream(uri) ?: throw IOException("Media provider unavailable")

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (maxOf(width, height) / sample > 200) sample *= 2
        return sample
    }

    private fun fitPreview(bitmap: Bitmap): Bitmap {
        if (maxOf(bitmap.width, bitmap.height) <= 100) return bitmap
        val scale = 100.0 / maxOf(bitmap.width, bitmap.height)
        return try {
            Bitmap.createScaledBitmap(bitmap, maxOf(1, (bitmap.width * scale).toInt()), maxOf(1, (bitmap.height * scale).toInt()), true)
        } finally { bitmap.recycle() }
    }

    private fun Bitmap.readPixels(): IntArray =
        IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private fun encode(width: Int, height: Int, pixels: IntArray): ByteArray {
        val rgba = ByteArray(pixels.size * 4)
        var offset = 0
        for (i in pixels.indices) {
            val argb = pixels[i]
            rgba[offset] = (argb ushr 16).toByte()
            rgba[offset + 1] = (argb ushr 8).toByte()
            rgba[offset + 2] = argb.toByte()
            rgba[offset + 3] = (argb ushr 24).toByte()
            offset += 4
        }
        return ThumbHashCodec.encode(width, height, rgba)
    }

    private companion object {
        val EMBEDDED_EXIF_TAGS = listOf(ExifInterface.TAG_EXIF_VERSION, ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME, ExifInterface.TAG_ORIENTATION, ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL, ExifInterface.TAG_LENS_MODEL, ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_GPS_VERSION_ID,
            ExifInterface.TAG_USER_COMMENT, ExifInterface.TAG_SOFTWARE)
    }
}
