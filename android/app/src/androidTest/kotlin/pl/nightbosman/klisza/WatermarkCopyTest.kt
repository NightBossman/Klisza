package pl.nightbosman.klisza

import android.content.ContentUris
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import androidx.exifinterface.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.files.WatermarkExporter
import pl.nightbosman.klisza.core.files.WatermarkResult
import pl.nightbosman.klisza.core.files.WatermarkSource
import pl.nightbosman.klisza.core.media.drawWatermark
import pl.nightbosman.klisza.core.model.ExifDateParser
import pl.nightbosman.klisza.core.model.Watermark
import java.time.ZoneOffset

class WatermarkCopyTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val exporter = WatermarkExporter(context)
    private val folder = "Pictures/Klisza-Watermark-tests/"
    private val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val name = "d6-${UUID.randomUUID()}"
    private val stamp = Watermark(text = "Klisza", sizePercent = 10, transparency = 0)

    @After fun clean() {
        entries().values.forEach { resolver.delete(it, null, null) }
    }

    @Test fun rotatedJpegPublishesBesideOriginalWithOriginalExifDate() = runBlocking {
        val original = source()
        val bytes = bytes(original)
        assertEquals(WatermarkResult.SAVED, exporter.save(WatermarkSource(original, null), stamp))
        val copy = entries().getValue("${name}_wm.jpg")
        val exif = exif(copy)
        assertEquals(ExifInterface.ORIENTATION_NORMAL, exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0))
        assertEquals("2020:06:17 14:30:52", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        assertEquals("+02:00", exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL))
        assertEquals("123", exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL))
        assertEquals("Demo", exif.getAttribute(ExifInterface.TAG_MODEL))
        val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(copy).use { BitmapFactory.decodeStream(it, null, dimensions) }
        assertEquals(400, dimensions.outWidth)
        assertEquals(500, dimensions.outHeight)
        assertArrayEquals(bytes, bytes(original))
    }

    @Test fun sameBytesAreSkippedAndDifferentWatermarkUsesNumberedSuffix() = runBlocking {
        val original = WatermarkSource(source(), null)
        assertEquals(WatermarkResult.SAVED, exporter.save(original, stamp))
        val first = entries().getValue("${name}_wm.jpg")
        val before = bytes(first)
        assertEquals(WatermarkResult.ALREADY_EXISTS, exporter.save(original, stamp))
        assertEquals(WatermarkResult.SAVED, exporter.save(original, stamp.copy(text = "Drugie")))
        assertEquals(setOf("$name.jpg", "${name}_wm.jpg", "${name}_wm (2).jpg"), entries().keys)
        assertArrayEquals(before, bytes(first))
    }

    @Test fun pngKeepsTransparencyAndResolvedDateWhenExifOriginallyHadNoDate() = runBlocking {
        val takenAt = 1_600_000_000_123L
        val original = source(png = true)
        assertEquals(WatermarkResult.SAVED, exporter.save(WatermarkSource(original, takenAt), stamp))
        val copy = entries().getValue("${name}_wm.png")
        val parsed = exif(copy).run {
            assertEquals(ExifInterface.ORIENTATION_NORMAL, getAttributeInt(ExifInterface.TAG_ORIENTATION, 0))
            ExifDateParser.parse(getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL), getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL),
                ZoneOffset.UTC)
        }
        assertEquals(takenAt, parsed)
        val bitmap = requireNotNull(resolver.openInputStream(copy).use { BitmapFactory.decodeStream(it) })
        try {
            assertEquals(0, Color.alpha(bitmap.getPixel(0, 0)))
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun stoppingDuringEncodingDoesNotPublishOrChangeTheOriginal() = runBlocking {
        val original = source()
        val before = bytes(original)
        var checks = 0
        assertEquals(WatermarkResult.STOPPED, exporter.save(WatermarkSource(original, null), stamp) { ++checks >= 3 })
        assertEquals(mapOf("$name.jpg" to original), entries())
        assertArrayEquals(before, bytes(original))
    }

    @Test fun automaticColorUsesBrightnessUnderTheText() {
        val bitmap = Bitmap.createBitmap(240, 120, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.BLACK)
            canvas.drawRect(120f, 0f, 240f, 120f, Paint().apply { color = Color.WHITE })
            drawWatermark(canvas, bitmap, stamp.copy(x = 0f, y = .5f))
            drawWatermark(canvas, bitmap, stamp.copy(x = 1f, y = .5f))
            val blackSide = (0 until 120).any { x -> (40..80).any { y -> Color.red(bitmap.getPixel(x, y)) > 200 } }
            val whiteSide = (120 until 240).any { x -> (40..80).any { y -> Color.red(bitmap.getPixel(x, y)) < 55 } }
            assertTrue(blackSide)
            assertTrue(whiteSide)
        } finally {
            bitmap.recycle()
        }
    }

    private fun source(png: Boolean = false): Uri {
        val file = File.createTempFile("d6-source-", if (png) ".png" else ".jpg", context.cacheDir)
        try {
            val options = BitmapFactory.Options().apply { inSampleSize = 16; inMutable = true }
            val bitmap = instrumentation.context.assets.open("large.jpg").use {
                requireNotNull(BitmapFactory.decodeStream(it, null, options))
            }
            try {
                if (png) {
                    bitmap.setHasAlpha(true)
                    bitmap.setPixel(0, 0, Color.TRANSPARENT)
                }
                val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                file.outputStream().use { check(bitmap.compress(format, 95, it)) }
            } finally {
                bitmap.recycle()
            }
            if (!png) ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, "6")
                setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2020:06:17 14:30:52")
                setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "+02:00")
                setAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, "123")
                setAttribute(ExifInterface.TAG_MODEL, "Demo")
                saveAttributes()
            }
            val values = ContentValues().apply {
                put(DISPLAY_NAME, if (png) "$name.png" else "$name.jpg")
                put(RELATIVE_PATH, folder)
                put(MIME_TYPE, if (png) "image/png" else "image/jpeg")
                put(IS_PENDING, 1)
            }
            val uri = requireNotNull(resolver.insert(collection, values))
            file.inputStream().use { input -> requireNotNull(resolver.openOutputStream(uri)).use(input::copyTo) }
            assertEquals(1, resolver.update(uri, ContentValues().apply { put(IS_PENDING, 0) }, null, null))
            return uri
        } finally {
            file.delete()
        }
    }

    private fun entries(): Map<String, Uri> =
        requireNotNull(resolver.query(collection, arrayOf(_ID, DISPLAY_NAME), "$RELATIVE_PATH = ? AND $DISPLAY_NAME LIKE ?",
            arrayOf(folder, "$name%"), null)).use {
            buildMap { while (it.moveToNext()) put(it.getString(1), ContentUris.withAppendedId(collection, it.getLong(0))) }
        }

    private fun bytes(uri: Uri) = requireNotNull(resolver.openInputStream(uri)).use { it.readBytes() }
    private fun exif(uri: Uri) = requireNotNull(resolver.openInputStream(uri)).use(::ExifInterface)
}
