package pl.nightbosman.klisza

import android.graphics.RectF
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.media.ViewerRegions
import pl.nightbosman.klisza.core.media.loadMotionPhoto
import pl.nightbosman.klisza.core.media.loadViewerAnimation
import pl.nightbosman.klisza.core.media.loadViewerImage
import pl.nightbosman.klisza.core.model.MediaType

class ViewerMediaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val directory = File(context.cacheDir, "viewer-media-tests").apply { mkdirs() }

    @After fun clean() {
        directory.listFiles()?.forEach { check(it.delete()) }
        check(directory.delete())
    }

    private fun fixture(name: String, outputName: String = name): File = File(directory, outputName).also { file ->
        instrumentation.context.assets.open(name).use { input -> file.outputStream().use(input::copyTo) }
    }

    @Test fun gifAndWebpUseTheHeaderAndLoopAtViewportSize() = runBlocking {
        for (name in listOf("animated.gif", "animated.webp")) {
            val uri = Uri.fromFile(fixture(name, "$name.jpg"))
            val size = Size(32, 18)
            val image = requireNotNull(loadViewerImage(resolver, uri, MediaType.IMAGE, size))
            assertTrue(image.animated)
            assertEquals(32, image.bitmap.width)
            assertEquals(18, image.bitmap.height)
            val animation = requireNotNull(loadViewerAnimation(resolver, uri, size))
            assertEquals(AnimatedImageDrawable.REPEAT_INFINITE, animation.repeatCount)
            assertEquals(32, animation.intrinsicWidth)
            assertEquals(18, animation.intrinsicHeight)
        }
    }

    @Test fun fiftyMegapixelsUseSampledAndFullDetailRegionsWithExifOrientation() = runBlocking {
        val file = fixture("large.jpg")
        ExifInterface(file).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
        val uri = Uri.fromFile(file)
        val preview = requireNotNull(loadViewerImage(resolver, uri, MediaType.IMAGE, Size(1000, 1600)))
        assertEquals(Size(1000, 1250), Size(preview.bitmap.width, preview.bitmap.height))
        requireNotNull(ViewerRegions.open(resolver, uri)).use { regions ->
            val visible = RectF(.2f, .3f, .7f, .6f)
            val sampled = requireNotNull(regions.decode(visible, 1500f, null))
            assertEquals(4, sampled.sample)
            assertTrue(sampled.bitmap.width.toLong() * sampled.bitmap.height <= 4_194_304L)
            assertTrue(sampled.bounds.contains(visible))
            assertSame(sampled, regions.decode(RectF(.21f, .32f, .68f, .58f), 1500f, sampled))
            val detail = requireNotNull(regions.decode(RectF(.4f, .4f, .5f, .5f), 6400f, sampled))
            assertEquals(1, detail.sample)
            assertTrue(detail.bitmap.height > detail.bitmap.width)
            assertTrue(detail.bounds.contains(.45f, .45f))
        }
    }

    @Test fun modernAndLegacyMotionPhotosExposeOnlyTheEmbeddedVideo() = runBlocking {
        val video = context.assets.open("demo-media/landscape.mp4").use { it.readBytes() }
        val extra = byteArrayOf(2, 4, 6, 8)
        val directory = """<box:Directory><rdf:Seq>
            <rdf:li><box:Item info:Mime="image/jpeg" info:Semantic="Primary"/></rdf:li>
            <rdf:li><box:Item info:Mime="image/jpeg" info:Semantic="GainMap" info:Length="${extra.size}"/></rdf:li>
            <rdf:li><box:Item info:Mime="video/mp4" info:Semantic="MotionPhoto" info:Length="${video.size}"/></rdf:li>
            </rdf:Seq></box:Directory>"""
        val modern = motionFixture("modern.jpg", "camera:MotionPhoto=\"1\"", directory)
        modern.appendBytes(extra)
        val legacy = motionFixture("legacy.jpg", "camera:MicroVideo=\"1\" camera:MicroVideoOffset=\"${video.size}\"")
        for (file in listOf(modern, legacy)) {
            val expectedOffset = file.length()
            file.appendBytes(video)
            val clip = requireNotNull(loadMotionPhoto(resolver, Uri.fromFile(file)))
            assertEquals(expectedOffset, clip.offset)
            assertEquals(video.size.toLong(), clip.length)
            val extractor = MediaExtractor()
            try {
                file.inputStream().use { extractor.setDataSource(it.fd, clip.offset, clip.length) }
                assertTrue((0 until extractor.trackCount).any {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                })
            } finally { extractor.release() }
        }
    }

    @Test fun disabledOrOutOfBoundsMotionMetadataDoesNotExposeAClip() = runBlocking {
        val disabled = motionFixture("disabled.jpg", """camera:MotionPhoto="0" camera:MicroVideo="1" camera:MicroVideoOffset="99"""")
        val outside = motionFixture("outside.jpg", """camera:MicroVideo="1" camera:MicroVideoOffset="9000000000"""")
        assertNull(loadMotionPhoto(resolver, Uri.fromFile(disabled)))
        assertNull(loadMotionPhoto(resolver, Uri.fromFile(outside)))
    }

    private fun motionFixture(name: String, attributes: String, children: String = ""): File =
        fixture("large.jpg", name).also { file ->
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_XMP, """<x:xmpmeta xmlns:x="adobe:ns:meta/">
                    <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"><rdf:Description
                    xmlns:camera="http://ns.google.com/photos/1.0/camera/"
                    xmlns:box="http://ns.google.com/photos/1.0/container/"
                    xmlns:info="http://ns.google.com/photos/1.0/container/item/"
                    $attributes>$children</rdf:Description></rdf:RDF></x:xmpmeta>""")
                saveAttributes()
            }
        }
}
