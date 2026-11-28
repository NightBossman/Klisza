package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.ImageDecoder
import android.graphics.ColorSpace
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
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
        val format = open(uri).use { FormatDetector.detect(it) }
        currentCoroutineContext().ensureActive()
        var exifTakenAtMs: Long? = null
        var motion = false
        var hdr = false
        var animated = false
        var stats = MediaStatsMetadata()
        var hasExif = false
        var perceptualHash: Long? = null
        var quality: ImageQuality? = null
        if (mediaType == MediaType.IMAGE) {
            val traits = imageTraits(uri)
            animated = traits.first; hdr = traits.second
        }
        val (dimensions, preview) = if (mediaType == MediaType.VIDEO) readVideo(uri) { video ->
            val transfer = video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()
            hdr = transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG
            stats = MediaStatsMetadata(videoFrameRate = video.averageFrameRate())
        } else readImage(uri) { exif ->
            hasExif = exif.hasEmbeddedExif()
            stats = MediaStatsMetadata(cameraModel = exif.cameraModel())
            exifTakenAtMs = ExifDateParser.parse(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL), zone())
            val traits = XmpTraits.read(exif.getAttribute(ExifInterface.TAG_XMP))
            motion = traits.motion; hdr = hdr || traits.hdr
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
        var exif: ExifInterface? = null
        var hash: Long? = null
        val (_, preview) = readImage(uri) { exif = it }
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

    private fun readExif(uri: Uri): ExifInterface? =
        open(uri).use { try { ExifInterface(it) } catch (_: IOException) { null } }

    private fun readImage(uri: Uri, readExif: (ExifInterface) -> Unit): Pair<MediaDimensions?, Bitmap?> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val exif = readExif(uri)
        exif?.let(readExif)
        val rotation = exif?.rotationDegrees ?: 0
        val dimensions = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            MediaDimensions(bounds.outWidth, bounds.outHeight, rotation)
        } else null
        if (dimensions == null) return null to null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(dimensions.width, dimensions.height)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = open(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: return dimensions to null
        val transform = Matrix().apply {
            if (exif?.isFlipped == true) postScale(-1f, 1f)
            postRotate(rotation.toFloat())
        }
        val oriented = try { Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true) }
            catch (error: Throwable) { bitmap.recycle(); throw error }
        if (oriented !== bitmap) bitmap.recycle()
        return dimensions to fitPreview(oriented)
    }

    private fun readVideo(uri: Uri, readMetadata: (MediaMetadataRetriever) -> Unit): Pair<MediaDimensions?, Bitmap?> =
        withVideo(uri) { retriever ->
            readMetadata(retriever)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val dimensions = if (width > 0 && height > 0 && rotation in listOf(0, 90, 180, 270)) MediaDimensions(width, height, rotation) else null
            // The platform returns a frame with the video's rotation already applied.
            val frame = try { retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 100, 100) }
                catch (_: IllegalStateException) { null }
                catch (_: IllegalArgumentException) { null }
            dimensions to frame?.let(::fitPreview)
        } ?: (null to null)

    private fun <T> withVideo(uri: Uri, read: (MediaMetadataRetriever) -> T): T? = try {
        MediaMetadataRetriever().use { retriever ->
            val descriptor = resolver.openAssetFileDescriptor(uri, "r") ?: throw IOException("Media provider unavailable")
            descriptor.use {
                if (it.declaredLength >= 0) retriever.setDataSource(it.fileDescriptor, it.startOffset, it.declaredLength)
                else retriever.setDataSource(it.fileDescriptor)
                read(retriever)
            }
        }
    } catch (_: IllegalArgumentException) { null }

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

    // Stopping after the header avoids allocating a second image or retaining an animated drawable.
    private fun imageTraits(uri: Uri): Pair<Boolean, Boolean> {
        var traits = false to false
        try {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(resolver, uri)) { _, info, _ ->
                traits = info.isAnimated to (Build.VERSION.SDK_INT >= 34 &&
                    (info.colorSpace == ColorSpace.get(ColorSpace.Named.BT2020_HLG) ||
                    info.colorSpace == ColorSpace.get(ColorSpace.Named.BT2020_PQ)))
                throw HeaderRead()
            }
        } catch (_: HeaderRead) { }
        catch (_: ImageDecoder.DecodeException) { }
        return traits
    }

    private class HeaderRead : RuntimeException(null, null, false, false)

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
        pixels.forEachIndexed { index, argb ->
            rgba[index * 4] = (argb ushr 16).toByte()
            rgba[index * 4 + 1] = (argb ushr 8).toByte()
            rgba[index * 4 + 2] = argb.toByte()
            rgba[index * 4 + 3] = (argb ushr 24).toByte()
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
