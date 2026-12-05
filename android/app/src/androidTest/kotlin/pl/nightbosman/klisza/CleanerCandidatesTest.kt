package pl.nightbosman.klisza

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.cleaner.Cleaner
import pl.nightbosman.klisza.cleaner.DuplicateAnalysis
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.HideScope
import pl.nightbosman.klisza.core.model.MediaType

class CleanerCandidatesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()

    @After fun close() = db.close()

    @Test fun timedCategoriesRespectOpenHistoryAlbumDatesAndPersistentIgnores() = runBlocking {
        val screenshots = AlbumEntity("screenshots", "demo", "Pictures/Screenshots/", "Screenshots")
        val camera = AlbumEntity("camera", "demo", "DCIM/Camera/", "Camera")
        val hidden = AlbumEntity("hidden", "demo", "Pictures/Hidden/", "Hidden", hideScope = HideScope.APP)
        val now = Duration.ofDays(200).toMillis()
        val old = Duration.ofDays(1).toMillis()
        val settings = AppSettings(cleanerLargeBytes = 50)
        val dao = db.media()
        listOf(screenshots, camera, hidden).forEach { dao.putAlbum(it) }
        fun item(id: Long, album: AlbumEntity, size: Long, date: Long = old, type: MediaType = MediaType.IMAGE) =
            MediaItemEntity("demo-$id", "demo", id, "${album.path}demo-$id.jpg", "demo-$id.jpg", type, "image/jpeg",
                album.albumId, size, modifiedAtMs = date, takenAt = date, sourceApp = "pl.demo.source")
        dao.putItems(listOf(item(1, screenshots, 100), item(2, screenshots, 60, now),
            item(3, camera, 200, type = MediaType.VIDEO), item(4, camera, 90, type = MediaType.VIDEO),
            item(5, hidden, 300), item(6, camera, 50), item(7, camera, 100).copy(isPrivate = true)))
        db.metadata().recordOpen("demo-1", now)
        db.metadata().recordOpen("demo-4", now - Duration.ofDays(60).toMillis())
        fun cleaner(installed: Long) = Cleaner(db, DuplicateAnalysis(db, { error("Unexpected read") }, {}), installed) { now }
        val active = cleaner(old)
        suspend fun ids(category: CleanerCategory, album: String? = null) = active.observe(settings, album).first()
            .categories.single { it.category == category }.suggested.map { it.mediaId }.toList()
        val collecting = cleaner(now).observe(settings, null).first().categories
            .single { it.category == CleanerCategory.UNOPENED_LARGE }
        assertEquals(60, collecting.daysRemaining)
        assertEquals(now, collecting.countedSinceMs)
        assertEquals(listOf("demo-3", "demo-4", "demo-2"), collecting.suggested.map { it.mediaId }.toList())
        assertEquals(listOf("demo-3", "demo-4", "demo-2"), ids(CleanerCategory.UNOPENED_LARGE))
        assertEquals(null, active.observe(settings, null).first().categories
            .single { it.category == CleanerCategory.UNOPENED_LARGE }.countedSinceMs)
        assertEquals(listOf("demo-1"), ids(CleanerCategory.OLD_SCREENSHOTS, screenshots.albumId))
        assertTrue(ids(CleanerCategory.OLD_SCREENSHOTS, camera.albumId).isEmpty())
        assertEquals(listOf("demo-3", "demo-4"), ids(CleanerCategory.LARGE_VIDEOS))
        active.ignore(CleanerCategory.LARGE_VIDEOS, setOf("demo-3", "demo-4"))
        assertTrue(ids(CleanerCategory.LARGE_VIDEOS).isEmpty())
        assertEquals(listOf("demo-3", "demo-4", "demo-2"), ids(CleanerCategory.UNOPENED_LARGE))
        active.clearIgnores()
        assertEquals(listOf("demo-3", "demo-4"), ids(CleanerCategory.LARGE_VIDEOS))
    }
}
