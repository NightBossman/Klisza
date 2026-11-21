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
    val coordinates: MediaCoordinates? = null, val colorSpace: String? = null, val hdr: Boolean? = null)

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
    val format = readMetadata { resolver.openInputStream(uri)?.use(FormatDetector::detect)?.name }
    val details = if (type == MediaType.VIDEO) {
        readMetadata {
            MediaMetadataRetriever().use { source ->
                source.setDataSource(context, uri)
                source.details()
            }
        } ?: MediaDetails()
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        readMetadata { resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        fun exifAt(source: Uri) = readMetadata { resolver.openInputStream(source)?.use(::ExifInterface) }
        val original = if (includePhotoLocation && uri.authority == MediaStore.AUTHORITY) {
            readMetadata { MediaStore.setRequireOriginal(uri) }?.let(::exifAt)
        } else null
        val exif = original ?: exifAt(uri)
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
    details.copy(format = format, fullPath = path?.takeIf { it.startsWith('/') })
}

private fun ExifInterface.camera(): CameraMetadata? {
    fun text(tag: String) = getAttribute(tag)?.trim()?.takeIf(String::isNotEmpty)
    fun number(tag: String) = getAttributeDouble(tag, 0.0).takeIf { it.isFinite() && it > 0 }
    val camera = CameraMetadata(text(ExifInterface.TAG_MAKE), text(ExifInterface.TAG_MODEL),
        text(ExifInterface.TAG_LENS_MODEL) ?: text(ExifInterface.TAG_LENS_MAKE),
        getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0).takeIf { it > 0 },
        number(ExifInterface.TAG_F_NUMBER), number(ExifInterface.TAG_EXPOSURE_TIME), number(ExifInterface.TAG_FOCAL_LENGTH))
    return camera.takeUnless {
        listOf(it.make, it.model, it.lens, it.iso, it.aperture, it.exposureSeconds, it.focalLengthMm).all { value -> value == null }
    }
}

private fun MediaMetadataRetriever.details(): MediaDetails {
    fun number(key: Int) = extractMetadata(key)?.toIntOrNull()
    val standard = when (number(MediaMetadataRetriever.METADATA_KEY_COLOR_STANDARD)) {
        MediaFormat.COLOR_STANDARD_BT709 -> "BT.709"
        MediaFormat.COLOR_STANDARD_BT601_NTSC -> "BT.601 (NTSC)"
        MediaFormat.COLOR_STANDARD_BT601_PAL -> "BT.601 (PAL)"
        MediaFormat.COLOR_STANDARD_BT2020 -> "BT.2020"
        else -> null
    }
    val transfer = number(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)
    val location = extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
        ?.let(videoLocation::matchEntire)?.groupValues
    return MediaDetails(dimensions = detailsDimensions(number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
        number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT), number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)),
        coordinates = location?.let { coordinates(it[1].toDoubleOrNull(), it[2].toDoubleOrNull()) },
        colorSpace = standard, hdr = transfer?.let {
            it == MediaFormat.COLOR_TRANSFER_ST2084 || it == MediaFormat.COLOR_TRANSFER_HLG
        })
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
