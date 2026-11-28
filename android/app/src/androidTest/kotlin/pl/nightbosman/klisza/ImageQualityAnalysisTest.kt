package pl.nightbosman.klisza

import android.net.Uri
import android.util.Log
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.cleaner.ImageQualityAnalysis
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.HideScope
import pl.nightbosman.klisza.core.model.MediaStoreRecord
import pl.nightbosman.klisza.core.model.MediaType

class ImageQualityAnalysisTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val files = mutableListOf<File>()
    private val analysis = ImageQualityAnalysis(db)

    @After fun close() {
        db.close()
        files.forEach { check(it.delete()) }
    }

    @Test fun detectsDarkBlurredAndTinyDemoImagesFromIndexedPreviews() = runBlocking {
        val paths = listOf("DCIM/Camera/IMG_20261003_091011.jpg",
            "Pictures/Cleaner/dark.jpg", "Pictures/Cleaner/blurry.jpg", "Pictures/Cleaner/tiny.png")
        val fixtures = paths.map { path ->
            File.createTempFile("quality-h1-", "." + path.substringAfterLast('.'), context.cacheDir).also { file ->
                files += file
                instrumentation.context.assets.open(path).use { input -> file.outputStream().use(input::copyTo) }
            }
        }
        val sync = IndexSyncStore(db)
        val enrichment = MediaEnrichment(db, context.contentResolver, SourceAppRepository(db, { null }, { it }))
        val records = paths.mapIndexed { index, path ->
            val id = index + 1L
            val mime = if (path.endsWith(".png")) "image/png" else "image/jpeg"
            MediaStoreRecord(id, path, path.substringAfterLast('/'), MediaType.IMAGE, mime, fixtures[index].length(),
                modifiedAtMs = id, generation = id)
        }
        sync.apply("demo", records)
        val items = records.mapIndexed { index, record ->
            val item = requireNotNull(db.media().storeItem("demo", record.id))
            assertTrue(enrichment.enrich(item, Uri.fromFile(fixtures[index])))
            requireNotNull(db.media().item(item.mediaId)).also {
                Log.i("KliszaDemoQuality", "${it.displayName} brightness=${it.meanBrightness} variance=${it.laplacianVariance}")
            }
        }
        val (sharp, dark, blurry, tiny) = items
        assertEquals(listOf(dark.mediaId), analysis.observeDark().first().map { it.mediaId })
        val blurryIds = analysis.observeBlurry().first().map { it.mediaId }
        assertTrue(blurry.mediaId in blurryIds)
        assertFalse(sharp.mediaId in blurryIds)
        assertFalse(tiny.mediaId in blurryIds)
        val tinyPx = AppSettings().cleanerTinyPx
        assertEquals(listOf(tiny.mediaId), analysis.observeTiny(tinyPx).first().map { it.mediaId })
        assertTrue(analysis.observeDark(sharp.albumId).first().isEmpty())
        assertTrue(analysis.observeTiny(tinyPx, sharp.albumId).first().isEmpty())
        assertEquals(listOf(dark.mediaId), analysis.observeDark(dark.albumId).first().map { it.mediaId })
        assertEquals(listOf(tiny.mediaId), analysis.observeTiny(tinyPx, tiny.albumId).first().map { it.mediaId })

        sync.apply("demo", listOf(records[1].copy(generation = 99)))
        assertTrue(analysis.observeDark().first().isEmpty())
    }

    @Test fun candidatesRespectStrictThresholdsAvailabilityAndCategoryIgnores() = runBlocking {
        val dao = db.media()
        val meta = db.metadata()
        val album = AlbumEntity("demo", "demo", "Pictures/Demo/", "Demo")
        val hidden = AlbumEntity("hidden", "demo", "Pictures/Hidden/", "Hidden", hideScope = HideScope.APP)
        listOf(album, hidden).forEach { dao.putAlbum(it) }
        fun item(id: String, storeId: Long) = MediaItemEntity(id, album.volumeName, storeId, "${album.path}$id.png",
            "$id.png", MediaType.IMAGE, "image/png", album.albumId, 42L, width = 199, height = 10,
            modifiedAtMs = 1, meanBrightness = 0.07, laplacianVariance = 15.0)

        val candidate = item("valid", 1)
        val boundary = item("boundary", 2).copy(width = 200, meanBrightness = 0.08, laplacianVariance = 16.0)
        val unknown = item("unknown", 3).copy(height = 0, meanBrightness = null, laplacianVariance = null)
        val trash = item("trash", 4)
        val ignored = item("ignored", 5)
        dao.putItems(listOf(candidate, boundary, unknown, trash, ignored,
            item("hidden", 6).copy(albumId = hidden.albumId, path = "${hidden.path}hidden.png"),
            item("private", 7).copy(isPrivate = true), item("missing", 8).copy(isMissing = true),
            item("video", 9).copy(mediaType = MediaType.VIDEO)))
        meta.putTrash(TrashEntity(trash.mediaId, trash.albumId, trash.path, trash.displayName, "Trash/trash.png", 1, null))
        meta.putIgnore(CleanerIgnoreEntity(ignored.mediaId, CleanerCategory.DARK, 1))

        assertEquals(listOf(candidate.mediaId), analysis.observeDark().first().map { it.mediaId })
        assertEquals(listOf(ignored.mediaId, candidate.mediaId), analysis.observeBlurry().first().map { it.mediaId })
        assertEquals(listOf(ignored.mediaId, candidate.mediaId), analysis.observeTiny(200).first().map { it.mediaId })
        assertTrue(analysis.observeTiny(199).first().isEmpty())
        assertEquals(listOf(boundary.mediaId, ignored.mediaId, candidate.mediaId),
            analysis.observeTiny(201).first().map { it.mediaId })
    }
}
