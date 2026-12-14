package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import pl.nightbosman.klisza.core.model.DetectedFormat
import pl.nightbosman.klisza.core.model.FormatDetector
import pl.nightbosman.klisza.core.model.Watermark

enum class WatermarkOutput(val mimeType: String, val extension: String, internal val compression: Bitmap.CompressFormat) {
    JPEG("image/jpeg", "jpg", Bitmap.CompressFormat.JPEG),
    PNG("image/png", "png", Bitmap.CompressFormat.PNG),
}

@Throws(IOException::class)
fun renderWatermarkCopy(resolver: ContentResolver, source: Uri, file: File, watermark: Watermark, fallbackTakenAt: Long?,
    checkCancelled: () -> Unit): WatermarkOutput {
    val format = resolver.openInputStream(source)?.use(FormatDetector::detect)
    val image = try {
        ImageDecoder.decodeBitmap(imageSource(resolver, source)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        }
    } catch (error: OutOfMemoryError) {
        throw IOException("The full-size photo cannot fit in memory", error)
    }
    val output = try {
        checkCancelled()
        val output = when (format) {
            DetectedFormat.JPEG, DetectedFormat.HEIF -> WatermarkOutput.JPEG
            DetectedFormat.PNG, DetectedFormat.GIF, DetectedFormat.BMP, DetectedFormat.TIFF -> WatermarkOutput.PNG
            else -> if (image.hasAlpha()) WatermarkOutput.PNG else WatermarkOutput.JPEG
        }
        drawWatermark(Canvas(image), image, watermark, checkCancelled)
        CancellableOutputStream(file.outputStream().buffered(), checkCancelled).use {
            if (!image.compress(output.compression, 95, it)) throw IOException("Photo encoding failed")
        }
        output
    } finally {
        image.recycle()
    }
    checkCancelled()
    copyWatermarkExif(resolver, source, file, fallbackTakenAt)
    return output
}

private fun copyWatermarkExif(resolver: ContentResolver, source: Uri, file: File, fallbackTakenAt: Long?) {
    fun read(uri: Uri) = try {
        resolver.openInputStream(uri)?.use(::ExifInterface)
    } catch (_: IOException) {
        null
    }
    val original = if (source.authority == MediaStore.AUTHORITY) {
        try { read(MediaStore.setRequireOriginal(source)) } catch (_: SecurityException) { null }
        catch (_: UnsupportedOperationException) { null }
    } else null
    val input = original ?: read(source)
    ExifInterface(file).apply {
        if (input != null) {
            for (tag in copiedExifTags) {
                input.getAttribute(tag)?.let { setAttribute(tag, it) }
            }
        }
        if (getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL).isNullOrBlank() && fallbackTakenAt != null) {
            val time = Instant.ofEpochMilli(fallbackTakenAt).atOffset(ZoneOffset.UTC)
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifDate.format(time))
            setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "+00:00")
            setAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, (time.nano / 1_000_000).toString().padStart(3, '0'))
        }
        resetOrientation()
        saveAttributes()
    }
}

private class CancellableOutputStream(out: OutputStream, private val checkCancelled: () -> Unit) : FilterOutputStream(out) {
    private var writtenSinceCheck = 0

    override fun write(b: Int) {
        out.write(b)
        if (++writtenSinceCheck >= 65_536) {
            writtenSinceCheck = 0
            checkCancelled()
        }
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        writtenSinceCheck += len
        if (writtenSinceCheck >= 65_536) {
            writtenSinceCheck = 0
            checkCancelled()
        }
    }
}

private val exifDate = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss", Locale.ROOT)

// Tags tied to the source encoding or referring to its thumbnail, motion or HDR data must be rebuilt or omitted.
private val copiedExifTags = listOf(
    "Artist", "Copyright", "ImageDescription", "UserComment", "Make", "Model", "Software",
    "CameraOwnerName", "BodySerialNumber", "LensMake", "LensModel", "LensSerialNumber", "LensSpecification",
    "DateTime", "DateTimeOriginal", "DateTimeDigitized", "OffsetTime", "OffsetTimeOriginal", "OffsetTimeDigitized",
    "SubSecTime", "SubSecTimeOriginal", "SubSecTimeDigitized",
    "ExposureTime", "FNumber", "PhotographicSensitivity", "ExposureProgram", "SpectralSensitivity",
    "SensitivityType", "StandardOutputSensitivity", "RecommendedExposureIndex", "ISOSpeed",
    "ISOSpeedLatitudeyyy", "ISOSpeedLatitudezzz", "ShutterSpeedValue", "ApertureValue", "BrightnessValue",
    "ExposureBiasValue", "MaxApertureValue", "SubjectDistance", "MeteringMode", "LightSource", "Flash",
    "FocalLength", "ExposureIndex", "SensingMethod", "FileSource", "SceneType", "ExposureMode",
    "WhiteBalance", "DigitalZoomRatio", "FocalLengthIn35mmFilm", "SceneCaptureType", "GainControl",
    "Contrast", "Saturation", "Sharpness", "SubjectDistanceRange", "FlashEnergy",
    "FocalPlaneXResolution", "FocalPlaneYResolution", "FocalPlaneResolutionUnit",
    "GPSVersionID", "GPSLatitudeRef", "GPSLatitude", "GPSLongitudeRef", "GPSLongitude", "GPSAltitudeRef",
    "GPSAltitude", "GPSTimeStamp", "GPSSatellites", "GPSStatus", "GPSMeasureMode", "GPSDOP", "GPSSpeedRef",
    "GPSSpeed", "GPSTrackRef", "GPSTrack", "GPSImgDirectionRef", "GPSImgDirection", "GPSMapDatum",
    "GPSDestLatitudeRef", "GPSDestLatitude", "GPSDestLongitudeRef", "GPSDestLongitude", "GPSDestBearingRef",
    "GPSDestBearing", "GPSDestDistanceRef", "GPSDestDistance", "GPSProcessingMethod", "GPSAreaInformation",
    "GPSDateStamp", "GPSDifferential", "GPSHPositioningError",
)
