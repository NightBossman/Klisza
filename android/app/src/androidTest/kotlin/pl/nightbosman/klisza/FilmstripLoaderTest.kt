package pl.nightbosman.klisza

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import pl.nightbosman.klisza.core.media.FILMSTRIP_FRAME_COUNT
import pl.nightbosman.klisza.core.media.FILMSTRIP_FRAME_EDGE
import pl.nightbosman.klisza.core.media.FilmstripLoader
import pl.nightbosman.klisza.core.media.ThumbnailDiskCache
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.ThumbnailRequest

class FilmstripLoaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun keyframesSurviveReopeningAndAChangedFileVersionMissesTheCache() = runBlocking {
        val directory = createTempDirectory(context.cacheDir.toPath(), "filmstrip-test-").toFile()
        try {
            val source = File(directory, "landscape.mp4")
            context.assets.open("demo-media/landscape.mp4").use { input -> source.outputStream().use(input::copyTo) }
            val uri = Uri.fromFile(source)
            val request = ThumbnailRequest(uri.toString(), "test", 1L, 1L, source.length(), mediaType = MediaType.VIDEO)
            val cacheDirectory = File(directory, "cache")
            val loader = FilmstripLoader(context, ThumbnailDiskCache(cacheDirectory))
            val strip = checkNotNull(loader.load(uri, request.cacheKey))
            assertEquals(FILMSTRIP_FRAME_COUNT * FILMSTRIP_FRAME_EDGE, strip.width)
            assertEquals(FILMSTRIP_FRAME_EDGE, strip.height)
            assertSame(strip, loader.peek(request.cacheKey))

            check(source.delete())
            val reopened = FilmstripLoader(context, ThumbnailDiskCache(cacheDirectory))
            assertNull(reopened.peek(request.cacheKey))
            assertEquals(strip.width, checkNotNull(reopened.load(uri, request.cacheKey)).width)
            assertNull(reopened.load(uri, request.copy(generation = 2L).cacheKey))
        } finally {
            check(directory.deleteRecursively())
        }
    }
}
