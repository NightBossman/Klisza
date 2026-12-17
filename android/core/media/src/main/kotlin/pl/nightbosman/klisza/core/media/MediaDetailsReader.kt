package pl.nightbosman.klisza.core.media

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.BufferedInputStream
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.ExifDateParser
import pl.nightbosman.klisza.core.model.FormatDetector
import pl.nightbosman.klisza.core.model.MediaDimensions
import pl.nightbosman.klisza.core.model.MediaType

data class MediaCoordinates(val latitude: Double, val longitude: Double)

data class CameraMetadata(val make: String?, val model: String?, val lens: String?, val iso: Int?,
    val aperture: Double?, val exposureSeconds: Double?, val focalLengthMm: Double?)

data class MediaDetails(val format: String? = null, val fullPath: String? = null,
    val dimensions: MediaDimensions? = null, val exifTakenAtMs: Long? = null, val camera: CameraMetadata? = null,
    val coordinates: MediaCoordinates? = null, val colorSpace: String? = null, val hdr: Boolean? = null,
    val durationMs: Long? = null, val frameRate: Double? = null, val bitrateBps: Long? = null)

suspend fun readMediaDetails(context: Context, uri: Uri, type: MediaType, includePhotoLocation: Boolean,
    zone: ZoneId): MediaDetails = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val path = when (uri.scheme) {
        "file" -> uri.path
        "content" -> readMetadata {
            resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }
        else -> null
    }
    val preferredUri = if (includePhotoLocation && uri.authority == MediaStore.AUTHORITY) {
        readMetadata { MediaStore.setRequireOriginal(uri) }
    } else null
    val asset = preferredUri?.let { readMetadata { resolver.openAssetFileDescriptor(it, "r") } }
        ?: readMetadata { resolver.openAssetFileDescriptor(uri, "r") }
    var format: String? = null
    val details = if (type == MediaType.VIDEO) {
        asset?.use { descriptor ->
            val fd = descriptor.fileDescriptor
            if (trySeek(fd, descriptor.startOffset)) {
                format = readMetadata { FormatDetector.detect(BufferedInputStream(NonClosingFdStream(fd), 256))?.name }
                trySeek(fd, descriptor.startOffset)
            }
            readMetadata {
                MediaMetadataRetriever().use { source ->
                    if (descriptor.declaredLength >= 0) {
                        source.setDataSource(fd, descriptor.startOffset, descriptor.declaredLength)
                    } else source.setDataSource(fd)
                    source.details(includePhotoLocation)
                }
            }
        } ?: readMetadata {
            MediaMetadataRetriever().use { source ->
                source.setDataSource(context, uri)
                source.details(includePhotoLocation)
            }
        } ?: MediaDetails()
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        var exif: ExifInterface? = null
        var usedSingleFd = false
        asset?.use { descriptor ->
            val fd = descriptor.fileDescriptor
            if (descriptor.startOffset == 0L && trySeek(fd, 0L)) {
                usedSingleFd = true
                format = readMetadata { FormatDetector.detect(BufferedInputStream(NonClosingFdStream(fd), 256))?.name }
                if (trySeek(fd, 0L)) readMetadata { BitmapFactory.decodeFileDescriptor(fd, null, bounds) }
                if (trySeek(fd, 0L)) exif = readMetadata { ExifInterface(fd) }
            }
        }
        if (!usedSingleFd) {
            format = readMetadata { resolver.openInputStream(uri)?.use(FormatDetector::detect)?.name }
            readMetadata { resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
            fun exifAt(source: Uri) = readMetadata { resolver.openInputStream(source)?.use(::ExifInterface) }
            exif = preferredUri?.let(::exifAt) ?: exifAt(uri)
        }
        val color = bounds.outColorSpace
        val hdrColor = Build.VERSION.SDK_INT >= 34 && color != null &&
            (color == ColorSpace.get(ColorSpace.Named.BT2020_HLG) || color == ColorSpace.get(ColorSpace.Named.BT2020_PQ))
        val hdrXmp = XmpTraits.read(exif?.getAttribute(ExifInterface.TAG_XMP)).hdr
        MediaDetails(dimensions = detailsDimensions(bounds.outWidth, bounds.outHeight, exif?.rotationDegrees),
            exifTakenAtMs = exif?.let {
                ExifDateParser.parse(it.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                    it.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                    it.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL), zone)
            },
            camera = exif?.camera(),
            coordinates = if (includePhotoLocation) exif?.latLong?.let { coordinates(it[0], it[1]) } else null,
            colorSpace = color?.name,
            hdr = if (hdrColor || hdrXmp) true else false.takeIf { bounds.outWidth > 0 })
    }
    if (format == null) format = readMetadata { resolver.openInputStream(uri)?.use(FormatDetector::detect)?.name }
    details.copy(format = format, fullPath = path?.takeIf { it.startsWith('/') })
}

private fun ExifInterface.camera(): CameraMetadata? {
    fun text(tag: String) = getAttribute(tag)?.trim()?.takeIf(String::isNotEmpty)
    fun number(tag: String) = getAttributeDouble(tag, 0.0).takeIf { it.isFinite() && it > 0 }
    val make = text(ExifInterface.TAG_MAKE)
    val model = text(ExifInterface.TAG_MODEL)
    val lens = text(ExifInterface.TAG_LENS_MODEL) ?: text(ExifInterface.TAG_LENS_MAKE)
    val iso = getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0).takeIf { it > 0 }
    val aperture = number(ExifInterface.TAG_F_NUMBER)
    val exposure = number(ExifInterface.TAG_EXPOSURE_TIME)
    val focal = number(ExifInterface.TAG_FOCAL_LENGTH)
    if (make == null && model == null && lens == null && iso == null &&
        aperture == null && exposure == null && focal == null) return null
    return CameraMetadata(make, model, lens, iso, aperture, exposure, focal)
}

private fun MediaMetadataRetriever.details(includeLocation: Boolean): MediaDetails {
    fun number(key: Int) = extractMetadata(key)?.toIntOrNull()
    val standard = when (number(MediaMetadataRetriever.METADATA_KEY_COLOR_STANDARD)) {
        MediaFormat.COLOR_STANDARD_BT709 -> "BT.709"
        MediaFormat.COLOR_STANDARD_BT601_NTSC -> "BT.601 (NTSC)"
        MediaFormat.COLOR_STANDARD_BT601_PAL -> "BT.601 (PAL)"
        MediaFormat.COLOR_STANDARD_BT2020 -> "BT.2020"
        else -> null
    }
    val transfer = number(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)
    val location = if (includeLocation) extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
        ?.let(videoLocation::matchEntire)?.groupValues else null
    val durationMs = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0L }
    val captureFps = extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
        ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    val frameCount = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull()?.takeIf { it > 0L }
    val frameRate = captureFps ?: if (frameCount != null && durationMs != null) {
        (frameCount * 1_000.0 / durationMs).takeIf { it.isFinite() && it > 0.0 }
    } else null
    val bitrateBps = extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.takeIf { it > 0L }
    return MediaDetails(dimensions = detailsDimensions(number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
        number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT), number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)),
        coordinates = location?.let { coordinates(it[1].toDoubleOrNull(), it[2].toDoubleOrNull()) },
        colorSpace = standard, hdr = transfer?.let {
            it == MediaFormat.COLOR_TRANSFER_ST2084 || it == MediaFormat.COLOR_TRANSFER_HLG
        }, durationMs = durationMs, frameRate = frameRate, bitrateBps = bitrateBps)
}

private val videoLocation = Regex("([+-][0-9]+(?:\\.[0-9]+)?)([+-][0-9]+(?:\\.[0-9]+)?)(?:[+-][0-9]+(?:\\.[0-9]+)?)?/?")

private fun coordinates(latitude: Double?, longitude: Double?): MediaCoordinates? =
    if (latitude != null && longitude != null && latitude in -90.0..90.0 && longitude in -180.0..180.0)
        MediaCoordinates(latitude, longitude) else null

private fun detailsDimensions(width: Int?, height: Int?, rotation: Int?): MediaDimensions? =
    if (width != null && height != null && width > 0 && height > 0)
        MediaDimensions(width, height, rotation?.takeIf { it in 0..270 && it % 90 == 0 } ?: 0) else null

private inline fun <T> readMetadata(read: () -> T?): T? = try {
    read()
} catch (error: CancellationException) {
    throw error
} catch (_: IOException) {
    null
} catch (_: RuntimeException) {
    null
}
