package pl.nightbosman.klisza

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.nightbosman.klisza.core.media.TextureMetadata
import pl.nightbosman.klisza.core.model.CacheFolderSample
import pl.nightbosman.klisza.core.model.CacheFolderSuggestion

class CacheFolderCorpusTest {
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    @Test fun demoMediaGameFolderIsSuggestedAndCameraIsNot() {
        val cache = "Android/media/pl.klisza.demo.game/cache/"
        val textures = readFolder(cache)
        assertTrue(textures.size >= 2)
        assertTrue(textures.all { it.pngOrWebpWithoutExif })
        assertTrue(CacheFolderSuggestion.matches(cache, false, textures.size, textures))
        val camera = "DCIM/Camera/"
        val photos = readFolder(camera)
        assertTrue(photos.isNotEmpty())
        assertFalse(CacheFolderSuggestion.matches(camera, false, photos.size, photos))
    }

    private fun readFolder(path: String): List<CacheFolderSample> =
        requireNotNull(assets.list(path.trimEnd('/'))).map { name ->
            val bytes = assets.open(path + name).use { it.readBytes() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            CacheFolderSample(name, bounds.outWidth, bounds.outHeight, bytes.size.toLong(),
                bytes.inputStream().use(TextureMetadata::isPngOrWebpWithoutExif))
        }
}
