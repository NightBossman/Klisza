package pl.nightbosman.klisza

import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.media.loadViewerImage
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.viewer.ExternalMediaKey
import pl.nightbosman.klisza.viewer.readExternalMedia

class ExternalMediaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver

    @Test fun theManifestOffersKliszaForContentImagesAndVideos() {
        fun handler(uri: Uri, mime: String) = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_VIEW).setPackage(context.packageName).setDataAndType(uri, mime),
            PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.name
        val content = Uri.parse("content://media/external/images/media/1")
        assertEquals(MainActivity::class.java.name, handler(content, "image/jpeg"))
        assertEquals(MainActivity::class.java.name, handler(content, "video/mp4"))
        assertNull(handler(content, "text/plain"))
        assertNull(handler(Uri.parse("file:///demo.jpg"), "image/jpeg"))
    }

    @Test fun theContentUriDecodesEachKindAndResolvesTheRealVolume() = runBlocking {
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val fixtures = listOf(
            Fixture(MediaStore.Images.Media.getContentUri(volume), MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                "Pictures", "demo.gif", "image/gif", MediaType.IMAGE, "animated.gif"),
            Fixture(MediaStore.Video.Media.getContentUri(volume), MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                "Movies", "demo.mp4", "video/mp4", MediaType.VIDEO, "landscape.mp4"),
        )
        for (fixture in fixtures) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fixture.name)
                put(MediaStore.MediaColumns.MIME_TYPE, fixture.mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${fixture.folder}/KliszaTestExternalMedia/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val created = requireNotNull(resolver.insert(fixture.collection, values))
            try {
                val assets = if (fixture.type == MediaType.IMAGE) instrumentation.context.assets else context.assets
                val asset = if (fixture.type == MediaType.IMAGE) fixture.asset else "demo-media/${fixture.asset}"
                assets.open(asset).use { input -> requireNotNull(resolver.openOutputStream(created)).use { input.copyTo(it) } }
                assertEquals(1, resolver.update(created, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null))
                val id = ContentUris.parseId(created)
                val requested = ContentUris.withAppendedId(fixture.combinedCollection, id)
                val media = requireNotNull(readExternalMedia(context, requested, null, "Demo"))
                assertEquals(requested, media.uri)
                assertEquals(ExternalMediaKey(volume, id), media.indexKey)
                assertEquals(fixture.type, media.fallback.mediaType)
                assertEquals(fixture.name, media.fallback.displayName)
                assertNotNull(loadViewerImage(resolver, media.uri, fixture.type, Size(160, 90)))
            } finally {
                assertEquals(1, resolver.delete(created, null, null))
            }
        }
    }

    @Test fun albumLookupReturnsOnlyVisibleRowsFromTheMatchedAlbum() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
        try {
            val dao = db.media()
            val volume = "demo"
            val album = AlbumEntity("album", volume, "Pictures/Demo", "Demo")
            val other = AlbumEntity("other", volume, "Pictures/Other", "Other")
            dao.putAlbum(album)
            dao.putAlbum(other)
            fun row(id: Long, folder: AlbumEntity) = MediaItemEntity("demo-$id", volume, id,
                "${folder.path}/demo-$id.jpg", "demo-$id.jpg", MediaType.IMAGE, "image/jpeg",
                folder.albumId, 100, modifiedAtMs = 0)
            val focus = row(1, album)
            val sibling = row(2, album)
            val privateItem = row(3, album).copy(isPrivate = true)
            dao.putItems(listOf(focus, sibling, privateItem, row(4, other)))
            val matching = dao.observeExternalAlbum(volume, 1).first()
            assertEquals(setOf(focus.mediaId, sibling.mediaId), matching.map { it.mediaId }.toSet())
            assertTrue(dao.observeExternalAlbum("other-volume", 1).first().isEmpty())
        } finally {
            db.close()
        }
    }

    private data class Fixture(val collection: Uri, val combinedCollection: Uri, val folder: String,
        val name: String, val mime: String, val type: MediaType, val asset: String)
}
