package pl.nightbosman.klisza

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.media.MediaContentReader
import pl.nightbosman.klisza.core.media.SyntheticMediaSource
import pl.nightbosman.klisza.core.model.*

class MediaContentReaderTest {
    @Test fun explicitXmpTraitsAreReadWithoutGuessingFromFileName() = runBlocking {
        val file = image("motion.jpg", Bitmap.CompressFormat.JPEG)
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_XMP, "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"><rdf:Description xmlns:c=\"http://ns.google.com/photos/1.0/camera/\" xmlns:h=\"http://ns.adobe.com/hdr-gain-map/1.0/\" c:MotionPhoto=\"1\" h:Version=\"1.0\"/></rdf:RDF></x:xmpmeta>")
            saveAttributes()
        }
        val result = reader.read(Uri.fromFile(file), MediaType.IMAGE)
        assertTrue(result.isMotionPhoto); assertTrue(result.isHdr); assertFalse(result.isAnimated)
        ExifInterface(file).apply { setAttribute(ExifInterface.TAG_XMP, null); saveAttributes() }
        val ordinary = reader.read(Uri.fromFile(file), MediaType.IMAGE)
        assertFalse(ordinary.isMotionPhoto); assertFalse(ordinary.isHdr)
    }
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.cacheDir, "content-reader-b6-tests").apply { mkdirs() }
    private val reader = MediaContentReader(context.contentResolver)
    @After fun clean() { directory.listFiles()?.forEach { check(it.delete()) }; check(directory.delete()) }

    private suspend fun image(name: String, format: Bitmap.CompressFormat): File {
        val source = SyntheticMediaSource.create(context)
        val bitmap = requireNotNull(BitmapFactory.decodeFile(File(source.root, source.items[0].assetName).path))
        val file = File(directory, name)
        try { file.outputStream().use { check(bitmap.compress(format, 90, it)) } } finally { bitmap.recycle() }
        return file
    }

    @Test fun readsDimensionsAndHashFromContentWithMisleadingExtension() = runBlocking {
        val file = image("actually-webp.jpg", Bitmap.CompressFormat.WEBP_LOSSLESS)
        val result = reader.read(Uri.fromFile(file), MediaType.IMAGE)
        assertEquals(DetectedFormat.WEBP, result.detectedFormat)
        assertEquals(MediaDimensions(480, 320), result.dimensions)
        val hash = requireNotNull(result.thumbHash)
        assertTrue(hash.size in 15..30)
        val decoded = requireNotNull(ThumbHashCodec.decode(hash))
        assertTrue(decoded.width > decoded.height)
        assertTrue(decoded.width <= 32)
        assertArrayEquals(hash, reader.read(Uri.fromFile(file), MediaType.IMAGE).thumbHash)
    }

    @Test fun allExifOrientationsKeepRawDimensionsAndRotatePreviewOnce() = runBlocking {
        val file = image("oriented.jpg", Bitmap.CompressFormat.JPEG)
        for (orientation in 1..8) {
            ExifInterface(file).apply { setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString()); saveAttributes() }
            val result = reader.read(Uri.fromFile(file), MediaType.IMAGE)
            assertEquals(DetectedFormat.JPEG, result.detectedFormat)
            val dimensions = requireNotNull(result.dimensions)
            assertEquals(480, dimensions.width)
            assertEquals(320, dimensions.height)
            assertEquals(153_600L, dimensions.pixelArea)
            assertEquals(if (orientation >= 5) 320 else 480, dimensions.displayWidth)
            val preview = requireNotNull(ThumbHashCodec.decode(requireNotNull(result.thumbHash)))
            assertEquals(orientation >= 5, preview.height > preview.width)
        }
    }

    @Test fun readsOriginalExifDateWithOffsetAndSubsecondsFromTheFile() = runBlocking {
        val file = image("original-date.jpg", Bitmap.CompressFormat.JPEG)
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:10:03 03:50:09")
            setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "+02:00")
            setAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, "785")
            setAttribute(ExifInterface.TAG_MODEL, "Demo")
            saveAttributes()
        }
        val uri = Uri.fromFile(file)
        val result = reader.read(uri, MediaType.IMAGE)
        assertEquals(java.time.Instant.parse("2026-10-03T01:50:09.785Z").toEpochMilli(), result.exifTakenAtMs)
        assertEquals("Demo", result.stats.cameraModel)
        assertEquals(result.stats, reader.readStats(uri, MediaType.IMAGE))
    }

    @Test fun missingAndInvalidExifDatesRemainAbsentWithoutLosingOtherMetadata() = runBlocking {
        val file = image("no-original-date.jpg", Bitmap.CompressFormat.JPEG)
        assertNull(reader.read(Uri.fromFile(file), MediaType.IMAGE).exifTakenAtMs)
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:02:30 03:50:09")
            saveAttributes()
        }
        val result = reader.read(Uri.fromFile(file), MediaType.IMAGE)
        assertNull(result.exifTakenAtMs)
        assertNotNull(result.thumbHash)
    }

    @Test fun readsBothVideoContainersAndHonorsTheTrackRotation() = runBlocking {
        for ((asset, format) in mapOf("landscape.mp4" to DetectedFormat.MP4, "portrait.webm" to DetectedFormat.WEBM)) {
            val file = File(directory, asset)
            context.assets.open("demo-media/$asset").use { input -> file.outputStream().use(input::copyTo) }
            val result = reader.read(Uri.fromFile(file), MediaType.VIDEO)
            assertEquals(format, result.detectedFormat)
            assertEquals(if (format == DetectedFormat.MP4) MediaDimensions(320, 180) else MediaDimensions(180, 320), result.dimensions)
            assertNotNull(ThumbHashCodec.decode(requireNotNull(result.thumbHash)))
            if (format == DetectedFormat.MP4) {
                assertEquals(10, result.stats.videoFrameRate)
                assertEquals(result.stats, reader.readStats(Uri.fromFile(file), MediaType.VIDEO))
                val bytes = file.readBytes()
                val type = (4 until bytes.size - 80).first { String(bytes, it, 4, Charsets.US_ASCII) == "tkhd" }
                val matrix = intArrayOf(0, 65536, 0, -65536, 0, 0, 0, 0, 1 shl 30)
                val buffer = ByteBuffer.wrap(bytes)
                matrix.forEachIndexed { i, value -> buffer.putInt(type - 4 + 48 + i * 4, value) }
                file.writeBytes(bytes)
                val rotated = reader.read(Uri.fromFile(file), MediaType.VIDEO)
                assertEquals(MediaDimensions(320, 180, 90), rotated.dimensions)
                assertEquals(180, rotated.dimensions!!.displayWidth)
                val preview = requireNotNull(ThumbHashCodec.decode(requireNotNull(rotated.thumbHash)))
                assertTrue(preview.height > preview.width)
            }
        }
    }

    @Test fun corruptAndUnsupportedImagesDoNotInventDimensionsOrPreview() = runBlocking {
        val file = File(directory, "broken.png").apply { writeText("not an image") }
        val result = reader.read(Uri.fromFile(file), MediaType.IMAGE)
        assertNull(result.detectedFormat)
        assertNull(result.dimensions)
        assertNull(result.thumbHash)
        assertThrows(java.io.FileNotFoundException::class.java) {
            runBlocking { reader.read(Uri.fromFile(File(directory, "missing.jpg")), MediaType.IMAGE) }
        }
        Unit
    }
}
