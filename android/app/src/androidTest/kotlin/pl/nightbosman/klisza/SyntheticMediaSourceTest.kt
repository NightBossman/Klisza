package pl.nightbosman.klisza

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pl.nightbosman.klisza.core.media.SyntheticMediaSource

@RunWith(AndroidJUnit4::class)
class SyntheticMediaSourceTest {
    @Test
    fun generatedFilesDecodeInPrivateStorageAndAreReused() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = SyntheticMediaSource.create(context)
        assertEquals(10_000, source.items.size)
        assertEquals(context.filesDir.canonicalFile, source.root.canonicalFile.parentFile)
        val assets = source.items.distinctBy { it.templateName }
        assertEquals(66, assets.size)
        val modified = assets.associate { it.assetName to File(source.root, it.assetName).lastModified() }
        for (item in assets) {
            val file = File(source.root, item.assetName)
            assertTrue(file.length() > 0)
            val uri = source.uri(item)
            assertEquals("file", uri.scheme)
            assertEquals(file.canonicalFile, File(requireNotNull(uri.path)).canonicalFile)
            if (item.durationMs == null) {
                val bitmap = requireNotNull(BitmapFactory.decodeFile(file.path))
                assertEquals(item.width, bitmap.width)
                assertEquals(item.height, bitmap.height)
                bitmap.recycle()
            } else {
                MediaMetadataRetriever().use { retriever ->
                    retriever.setDataSource(file.path)
                    assertEquals(item.width.toString(), retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
                    assertEquals(item.height.toString(), retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
                    assertEquals(item.durationMs.toString(), retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION))
                    val frame = requireNotNull(retriever.getFrameAtTime(0))
                    frame.recycle()
                }
            }
        }
        val reused = SyntheticMediaSource.create(context)
        assertEquals(source.items, reused.items)
        assertEquals(modified, assets.associate { it.assetName to File(reused.root, it.assetName).lastModified() })
        assertEquals(10_000, source.items.count { File(source.root, it.assetName).isFile })
        assertEquals(10_000, source.items.map { source.uri(it) }.toSet().size)
        assertTrue(source.root.walkTopDown().filter(File::isFile).sumOf(File::length) < 100_000_000)
    }
}
