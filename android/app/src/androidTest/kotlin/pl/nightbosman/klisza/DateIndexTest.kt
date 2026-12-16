package pl.nightbosman.klisza

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class DateIndexTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val zone = ZoneId.of("Europe/Warsaw")
    private val policy = DatePolicy(Instant.parse("2026-10-26T12:00:00Z"), zone)
    private val store = IndexSyncStore(db) { policy }
    private val migrationName = "date-index-b6-test.db"
    @get:Rule val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MediaIndex::class.java)
    @After fun close() { db.close(); context.deleteDatabase(migrationName) }
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()
    private fun record(id: Long, name: String, taken: Long? = 0, modified: Long = 0, generation: Long = 1) =
        MediaStoreRecord(id, "Pictures/Demo/$name", name, MediaType.IMAGE, "image/jpeg", 100,
            takenAtMs = taken, modifiedAtMs = modified, generation = generation)

    @Test fun syncStoresDateOnlyPrecisionAndLeavesUndatedAtTheEnd() = runBlocking {
        store.apply("demo", listOf(record(1, "IMG-20261025-WA0001.jpg"), record(2, "undated.jpg"),
            record(3, "IMG_20261025_133000.jpg", taken = ms("2099-01-01T00:00:00Z"))))
        val items = db.media().observeVisibleItems().first()
        assertEquals(listOf(3L, 1L, 2L), items.map { it.mediaStoreId })
        val whatsapp = items[1]
        assertEquals(LocalDate.of(2026, 10, 25).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), whatsapp.takenAt)
        assertEquals(whatsapp.fileNameTakenAtMs, whatsapp.takenAt)
        assertFalse(whatsapp.takenAtHasTime)
        assertFalse(whatsapp.isSuspiciousDate)
        assertTrue(items[2].undated)
        assertTrue(items[2].isSuspiciousDate)
        assertFalse(items[2].takenAtHasTime)
        assertTrue(items[0].takenAtHasTime)
    }

    @Test fun syncKeepsBothUtcOccurrencesOfTheRepeatedHourAndNameMilliseconds() = runBlocking {
        val name = "Screenshot_2026-10-25-02-30-00-785_com.instagram.android.jpg"
        store.apply("demo", listOf(record(1, name, ms("2026-10-25T00:30:00Z")),
            record(2, name, ms("2026-10-25T01:30:00Z"))))
        val first = db.media().storeItem("demo", 1)!!
        val second = db.media().storeItem("demo", 2)!!
        assertEquals(ms("2026-10-25T00:30:00.785Z"), first.takenAt)
        assertEquals(ms("2026-10-25T01:30:00.785Z"), second.takenAt)
        assertEquals(first.fileNameTakenAtMs, second.fileNameTakenAtMs)
        assertEquals(listOf(second.mediaId, first.mediaId), db.media().observeVisibleItems().first().map { it.mediaId })
    }

    @Test fun changedGenerationDropsOldExifButKeepsIdentityAndFavorite() = runBlocking {
        val original = record(1, "IMG-20260920-WA0001.jpg")
        store.apply("demo", listOf(original))
        val item = db.media().storeItem("demo", 1)!!
        val exif = ms("2026-09-01T10:00:00Z")
        db.media().putItems(listOf(item.copy(exifTakenAtMs = exif, takenAt = exif, takenAtHasTime = true, enrichmentVersion = 1)))
        db.metadata().putFavorite(FavoriteEntity(item.mediaId, 1))
        store.apply("demo", listOf(original))
        assertEquals(exif, db.media().item(item.mediaId)!!.takenAt)
        store.apply("demo", listOf(original.copy(generation = 2)))
        val changed = db.media().item(item.mediaId)!!
        assertNull(changed.exifTakenAtMs)
        assertEquals(item.takenAt, changed.takenAt)
        assertFalse(changed.takenAtHasTime)
        assertEquals(0, changed.enrichmentVersion)
        assertNotNull(db.metadata().favorite(item.mediaId))
    }

    @Test fun migrationFromTwoRepairsCachedDatesWithoutResettingSyncOrMetadata() = runBlocking {
        migrations.createDatabase(migrationName, 2).apply {
            execSQL("INSERT INTO index_sync VALUES ('demo', 'v1', 42)")
            execSQL("INSERT INTO albums (albumId, volumeName, path, name, folderClass, archiveToCiemnia, newItemsPolicy) VALUES ('album', 'demo', 'Pictures/Demo/', 'Demo', 'OWN', 1, 'AUTO')")
            val insert = "INSERT INTO media_items (mediaId, volumeName, mediaStoreId, path, displayName, mediaType, mimeType, albumId, sizeBytes, width, height, rotationDegrees, modifiedAtMs, takenAt, isSuspiciousDate, generationModified, isPrivate, isMissing, enrichmentVersion) VALUES (?, 'demo', ?, 'Pictures/Demo/demo.jpg', ?, 'IMAGE', 'image/jpeg', 'album', 100, 0, 0, 0, 0, 0, 0, 42, 0, 0, 0)"
            execSQL(insert, arrayOf("whatsapp", 1, "IMG-20260920-WA0001.jpg"))
            execSQL(insert, arrayOf("undated", 2, "undated.jpg"))
            execSQL("INSERT INTO favorites VALUES ('whatsapp', 123)")
            close()
        }
        migrations.runMigrationsAndValidate(migrationName, 3, true, MediaIndex.MIGRATION_2_3).use { db ->
            db.query("SELECT generation FROM index_sync WHERE volumeName = 'demo'").use {
                assertTrue(it.moveToFirst())
                assertEquals(42L, it.getLong(0))
            }
        }
        val migrated = MediaIndex.open(context, migrationName)
        try {
            val item = migrated.media().item("whatsapp")!!
            val expected = DatePolicy(Instant.now(), ZoneId.systemDefault()).resolve(
                fileName = FileNameParser.parse(item.displayName), modifiedAtMs = 0)
            assertEquals(expected.takenAt, item.takenAt)
            assertFalse(item.takenAtHasTime)
            assertTrue(migrated.media().item("undated")!!.undated)
            assertTrue(migrated.media().item("undated")!!.isSuspiciousDate)
            // Only the later full resync for download dates resets it (D-433).
            assertEquals(-1L, migrated.media().sync("demo")!!.generation)
            assertEquals(FavoriteEntity("whatsapp", 123), migrated.metadata().favorite("whatsapp"))
            assertTrue(migrated.media().album("album")!!.archiveToCiemnia)
        } finally { migrated.close() }
        val reopened = MediaIndex.open(context, migrationName)
        try {
            assertFalse(reopened.media().item("whatsapp")!!.takenAtHasTime)
            assertTrue(reopened.media().item("undated")!!.undated)
        } finally { reopened.close() }
    }
}
