package pl.nightbosman.klisza

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.cleaner.MAX_SIMILAR_DISTANCE
import pl.nightbosman.klisza.cleaner.SimilarAnalysis
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.HideScope
import pl.nightbosman.klisza.core.model.MediaStoreRecord
import pl.nightbosman.klisza.core.model.MediaType

class SimilarAnalysisDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val files = mutableListOf<File>()

    @After fun close() {
        db.close()
        files.forEach { check(it.delete()) }
    }

    @Test fun recompressedAndResizedDemoPhotosJoinTheOriginal() = runBlocking {
        val cameraPath = "DCIM/Camera/IMG_20261003_091011.jpg"
        val original = fixture(cameraPath)
        val exact = temporaryImage().apply { original.copyTo(this, overwrite = true) }
        val recompressed = temporaryImage()
        val resized = temporaryImage()
        val bitmap = requireNotNull(BitmapFactory.decodeFile(original.path))
        try {
            recompressed.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 45, it)) }
            val smaller = Bitmap.createScaledBitmap(bitmap, bitmap.width / 2, bitmap.height / 2, true)
            try { resized.outputStream().use { check(smaller.compress(Bitmap.CompressFormat.JPEG, 80, it)) } }
            finally { smaller.recycle() }
        } finally { bitmap.recycle() }
        val unrelated = fixture("large.jpg")
        val flat = temporaryImage()
        val solid = Bitmap.createBitmap(96, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
        try { flat.outputStream().use { check(solid.compress(Bitmap.CompressFormat.JPEG, 90, it)) } }
        finally { solid.recycle() }

        assertFalse(original.readBytes().contentEquals(recompressed.readBytes()))
        val corpus = listOf(cameraPath to original, "Pictures/Duplicates/exact.jpg" to exact,
            "Pictures/Duplicates/recompressed.jpg" to recompressed, "Pictures/Duplicates/resized.jpg" to resized,
            "Pictures/Duplicates/unrelated.jpg" to unrelated, "Pictures/Duplicates/flat.jpg" to flat)
        val sync = IndexSyncStore(db)
        val records = corpus.mapIndexed { index, (path, file) ->
            val id = index + 1L
            MediaStoreRecord(id, path, path.substringAfterLast('/'), MediaType.IMAGE, "image/jpeg",
                file.length(), modifiedAtMs = id, generation = id)
        }
        sync.apply("demo", records)
        val enrichment = MediaEnrichment(db, context.contentResolver, SourceAppRepository(db, { null }, { it }))
        val items = records.mapIndexed { index, record ->
            val item = requireNotNull(db.media().storeItem("demo", record.id))
            if (record.id == 3L) db.media().putItems(listOf(item.copy(enrichmentVersion = MediaEnrichmentStore.STATS_VERSION,
                width = 960, height = 640, cameraModel = "Demo camera")))
            assertTrue(enrichment.enrich(item.mediaId, Uri.fromFile(corpus[index].second)))
            requireNotNull(db.media().item(item.mediaId))
        }
        val camera = items.first()
        val originalHash = requireNotNull(camera.perceptualHash)
        assertTrue(camera.hasExif)
        assertFalse(items[2].hasExif)
        assertEquals("Demo camera", items[2].cameraModel)
        assertTrue(items[3].pixelArea < camera.pixelArea)
        assertEquals(originalHash, items[1].perceptualHash)
        assertTrue((originalHash xor requireNotNull(items[4].perceptualHash)).countOneBits() > MAX_SIMILAR_DISTANCE)
        assertNull(items.last().perceptualHash)
        val group = SimilarAnalysis(db).observeGroups().first().single()
        assertEquals(camera.mediaId, group.keeper.mediaId)
        assertEquals(items.subList(1, 4).map { it.mediaId }.toSet(), group.others.map { it.mediaId }.toSet())

        sync.apply("demo", listOf(records.first().copy(sizeBytes = camera.sizeBytes + 1)))
        val changed = requireNotNull(db.media().item(camera.mediaId))
        assertNull(changed.perceptualHash)
        assertFalse(changed.hasExif)
        assertEquals(0, changed.enrichmentVersion)
    }

    @Test fun keeperOrderAndAlbumScopesUseOnlyVisiblePhotos() = runBlocking {
        val dao = db.media()
        val camera = AlbumEntity("camera", "demo", "DCIM/Camera/", "Demo")
        val copies = AlbumEntity("copies", "demo", "Pictures/Duplicates/", "Demo")
        val hidden = AlbumEntity("hidden", "demo", "Pictures/Hidden/", "Demo", hideScope = HideScope.APP)
        listOf(camera, copies, hidden).forEach { dao.putAlbum(it) }
        fun item(id: String, storeId: Long, album: AlbumEntity, date: Long, width: Int = 960, exif: Boolean = true) =
            MediaItemEntity(id, "demo", storeId, "${album.path}$id.jpg", "$id.jpg", MediaType.IMAGE,
                "image/jpeg", album.albumId, 512L, width = width, height = 640, perceptualHash = 63L,
                takenAt = date, modifiedAtMs = 1000L, hasExif = exif)
        val keeper = item("a", 1L, camera, 10)
        val sameDate = item("b", 2L, camera, 10)
        val later = item("c", 3L, camera, 20)
        val outside = item("d", 4L, copies, 1)
        val noExif = item("e", 5L, camera, 1, exif = false)
        val smaller = item("f", 6L, camera, 1, width = 480)
        val trash = item("trash", 7L, camera, 1)
        val ignored = item("ignored", 8L, camera, 1)
        dao.putItems(listOf(keeper, sameDate, later, outside, noExif, smaller, trash, ignored,
            item("hidden", 9L, hidden, 1), item("private", 10L, camera, 1).copy(isPrivate = true),
            item("missing", 11L, camera, 1).copy(isMissing = true), item("video", 12L, camera, 1).copy(mediaType = MediaType.VIDEO)))
        db.metadata().putIgnore(CleanerIgnoreEntity(ignored.mediaId, CleanerCategory.SIMILAR, 1L))
        db.metadata().putTrash(TrashEntity(trash.mediaId, trash.albumId, trash.path, trash.displayName, "Trash/trash.jpg", 1, null))

        val analysis = SimilarAnalysis(db)
        val group = analysis.observeGroups().first().single()
        assertEquals(keeper.mediaId, group.keeper.mediaId)
        assertEquals(listOf(sameDate, later, outside, noExif, smaller).map { it.mediaId }, group.others.map { it.mediaId })
        assertEquals(listOf(sameDate, later, noExif, smaller).map { it.mediaId },
            analysis.observeGroups(camera.albumId).first().single().others.map { it.mediaId })
        assertTrue(analysis.observeGroups(copies.albumId).first().isEmpty())
    }

    private fun temporaryImage() = File.createTempFile("similar-h1-", ".jpg", context.cacheDir).also(files::add)

    private fun fixture(path: String) = temporaryImage().apply {
        instrumentation.context.assets.open(path).use { input -> outputStream().use(input::copyTo) }
    }
}
