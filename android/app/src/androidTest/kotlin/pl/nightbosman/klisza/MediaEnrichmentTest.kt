package pl.nightbosman.klisza

import android.graphics.BitmapFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.media.AndroidSourceApps
import pl.nightbosman.klisza.core.media.SyntheticMediaSource
import pl.nightbosman.klisza.core.model.*

class MediaEnrichmentTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val sync = IndexSyncStore(db)
    private val store = MediaEnrichmentStore(db)
    private val cacheName = "source-cache-b6-test.db"
    private fun record(id: Long = 1, generation: Long = 1, name: String = "photo.jpg") = MediaStoreRecord(
        id, "Pictures/Demo/$name", name, MediaType.IMAGE, "image/jpeg", 100,
        modifiedAtMs = 1_791_028_800_000, generation = generation, ownerPackageName = "com.example.source")
    @After fun close() { db.close(); context.deleteDatabase(cacheName) }

    @Test fun contentHashTracksTheCurrentFileAndExcludesPrivateTrashAndMissingItems() = runBlocking {
        val records = (1L..5L).map { record(it, name = "photo-$it.jpg") }
        sync.apply("demo", records)
        val dao = db.media()
        val items = records.map { requireNotNull(dao.storeItem("demo", it.id)) }
        val (current, copy, private, trashed, missing) = items
        dao.putItems(listOf(private.copy(isPrivate = true), missing.copy(isMissing = true)))
        db.metadata().putTrash(TrashEntity(trashed.mediaId, trashed.albumId, trashed.path, trashed.displayName,
            "trash/4.jpg", 1, null))
        assertEquals(setOf(current.mediaId, copy.mediaId), dao.pendingContentHashes().map { it.mediaId }.toSet())

        val hash = "a".repeat(64)
        assertTrue(store.applyContentHash(current, hash))
        sync.apply("demo", listOf(records.first().copy(generation = 2)))
        assertNull(dao.item(current.mediaId)?.contentHash)
        assertFalse(store.applyContentHash(current, hash))
        assertFalse(store.applyContentHash(private, hash))
        assertFalse(store.applyContentHash(trashed, hash))
        assertFalse(store.applyContentHash(missing, hash))
    }

    @Test fun sourceNamesAndIconsSurviveReopeningAndAnUninstalledLookup() = runBlocking {
        val database = MediaIndex.open(context, cacheName)
        val bytes = byteArrayOf(1, 2, 3)
        try {
            SourceAppRepository(database, { SourceAppInfo("Demo", bytes) }, { it }, { 123 }).resolve("com.example.source")
        } finally { database.close() }
        val reopened = MediaIndex.open(context, cacheName)
        try {
            val cached = SourceAppRepository(reopened, { null }, { "Fallback" }, { 456 }).resolve("com.example.source", refresh = true)
            assertEquals("Demo", cached.label)
            assertArrayEquals(bytes, cached.icon)
            assertEquals(123L, cached.updatedAtMs)
        } finally { reopened.close() }
    }

    @Test fun concurrentLookupsShareOneCacheAndFallbackCanBeRefreshed() = runBlocking {
        var calls = 0
        val repository = SourceAppRepository(db, { calls++; delay(10); SourceAppInfo("Demo", byteArrayOf(7)) }, { it })
        (1..10).map { async { repository.resolve("com.example.source") } }.awaitAll()
        assertEquals(1, calls)
        val unavailable = SourceAppRepository(db, { null }, { "Instagram" })
        val fallback = unavailable.resolve("com.instagram.android")
        assertEquals("Instagram", fallback.label)
        assertNull(fallback.icon)
        val installed = SourceAppRepository(db, { SourceAppInfo("Installed", byteArrayOf(9)) }, { it })
        assertEquals("Instagram", installed.resolve("com.instagram.android").label)
        val refreshed = installed.resolve("com.instagram.android", refresh = true)
        assertEquals("Installed", refreshed.label)
        assertArrayEquals(byteArrayOf(9), refreshed.icon)
    }

    @Test fun androidLookupHasRealLabelsAndPngIconsAndKnownFallbacks() = runBlocking {
        val android = AndroidSourceApps(context)
        val info = requireNotNull(android.lookup(context.packageName))
        assertEquals("Klisza", info.label)
        val icon = requireNotNull(BitmapFactory.decodeStream(ByteArrayInputStream(requireNotNull(info.icon))))
        try { assertEquals(64, icon.width); assertEquals(64, icon.height) } finally { icon.recycle() }
        assertNotNull(android.lookup("com.android.settings"))
        assertNull(android.lookup("pl.klisza.demo.missing"))
        assertEquals("Instagram", android.fallbackLabel("com.instagram.android"))
        assertEquals("Ekran główny", android.fallbackLabel("com.miui.home"))
        assertEquals("Panel systemowy", android.fallbackLabel("com.android.systemui"))
        assertEquals("pl.klisza.demo.missing", android.fallbackLabel("pl.klisza.demo.missing"))
    }

    @Test fun syncCachesScreenshotSourceOnceBeforePublishingTheRows() = runBlocking {
        val rows = listOf(record(1, name = "Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg"),
            record(2, name = "Screenshot_bad.jpg"), record(3, name = "other.jpg"))
        var calls = 0
        val sources = SourceAppRepository(db, { calls++; SourceAppInfo("Demo", byteArrayOf(8)) }, { it })
        val source = object : MediaStoreSource {
            override suspend fun volumes() = setOf("demo")
            override suspend fun version(volume: String) = MediaStoreVersion("v1", 1)
            override suspend fun presentIds(volume: String) = rows.map { it.id }.toSet()
            override suspend fun readChanges(volume: String, after: Long?, through: Long, consume: suspend (List<MediaStoreRecord>) -> Unit) {
                if (after == null) consume(rows)
            }
        }
        val indexSync = IndexSync(db, source, sourceApps = sources)
        indexSync.synchronize()
        assertEquals(InitialIndexState.Ready(3), indexSync.state.value)
        assertEquals("com.instagram.android", db.media().storeItem("demo", 1)!!.sourceApp)
        assertNull(db.media().storeItem("demo", 2)!!.sourceApp)
        assertEquals("com.example.source", db.media().storeItem("demo", 3)!!.sourceApp)
        assertNotNull(db.metadata().sourceApp("com.instagram.android"))
        indexSync.synchronize()
        assertEquals(2, calls)
    }

    @Test fun metadataFillsOnlyMissingDimensionsAndKeepsDatesAndFavorites() = runBlocking {
        sync.apply("demo", listOf(record(1), record(2).copy(width = 640, height = 480)))
        val missing = db.media().storeItem("demo", 1)!!
        val known = db.media().storeItem("demo", 2)!!
        db.metadata().putFavorite(FavoriteEntity(missing.mediaId, 42))
        val hash = ThumbHashCodec.encode(1, 1, byteArrayOf(30, 40, 50, -1))
        assertTrue(store.apply(missing, DetectedFormat.WEBP, MediaDimensions(4000, 3000, 90), hash))
        assertTrue(store.apply(known, DetectedFormat.JPEG, MediaDimensions(4000, 3000, 270), hash))
        val result = db.media().item(missing.mediaId)!!
        assertEquals(4000, result.width)
        assertEquals(3000, result.height)
        assertEquals(90, result.rotationDegrees)
        assertEquals(12_000_000L, result.pixelArea)
        assertEquals("WEBP", result.detectedFormat)
        assertArrayEquals(hash, result.thumbHash)
        assertEquals(missing.takenAt, result.takenAt)
        assertEquals(0, result.enrichmentVersion)
        assertNotNull(db.metadata().favorite(missing.mediaId))
        assertEquals(640, db.media().item(known.mediaId)!!.width)
        assertEquals(480, db.media().item(known.mediaId)!!.height)
    }

    @Test fun staleResultsCannotOverwriteChangedMovedMissingPrivateOrTrashedItems() = runBlocking {
        sync.apply("demo", (1L..6).map { record(it) })
        val snapshots = (1L..6).map { db.media().storeItem("demo", it)!! }
        sync.apply("demo", listOf(record(1, 2)))
        db.media().putItems(listOf(snapshots[1].copy(path = "Pictures/Moved/photo.jpg"),
            snapshots[2].copy(isMissing = true), snapshots[3].copy(isPrivate = true),
            snapshots[5].copy(modifiedAtMs = snapshots[5].modifiedAtMs + 1)))
        val trashed = snapshots[4]
        db.metadata().putTrash(TrashEntity(trashed.mediaId, trashed.albumId, trashed.path, trashed.displayName, "trash/photo.jpg", 1, null))
        for (snapshot in snapshots) {
            assertFalse(store.apply(snapshot, DetectedFormat.JPEG, MediaDimensions(20, 30), byteArrayOf(1)))
            assertNull(db.media().item(snapshot.mediaId)!!.detectedFormat)
        }
    }

    @Test fun completeEnrichmentPersistsExifPolicyAndResumesOnlyChangedFiles() = runBlocking {
        // A camera file keeps its EXIF date; app-saved files are dated on arrival instead (D-433).
        fun camera(generation: Long = 1) = record(generation = generation).copy(ownerPackageName = "com.android.camera")
        sync.apply("demo", listOf(camera()))
        val original = db.media().storeItem("demo", 1)!!
        val exif = java.time.Instant.parse("2026-10-03T01:50:09.785Z").toEpochMilli()
        assertTrue(store.apply(original, DetectedFormat.JPEG, null, null, exif, complete = true))
        val enriched = db.media().item(original.mediaId)!!
        assertEquals(exif, enriched.exifTakenAtMs)
        assertEquals(exif, enriched.takenAt)
        assertTrue(enriched.takenAtHasTime)
        assertEquals(MediaEnrichmentStore.VERSION, enriched.enrichmentVersion)
        val previous = enriched.copy(enrichmentVersion = MediaEnrichmentStore.PREVIEW_VERSION)
        db.media().putItems(listOf(previous))
        assertTrue(store.applyCleanerImageMetadata(previous, 123L, true, "Demo", 0.03, 9.0))
        val similarity = db.media().item(original.mediaId)!!.copy(enrichmentVersion = MediaEnrichmentStore.SIMILARITY_VERSION)
        db.media().putItems(listOf(similarity))
        assertTrue(store.applyCleanerImageMetadata(similarity, null, false, null, 0.04, 10.0))
        sync.apply("demo", listOf(camera()))
        val backfilled = db.media().item(original.mediaId)!!
        assertEquals(enriched.copy(cameraModel = "Demo", perceptualHash = 123L, hasExif = true,
            meanBrightness = 0.04, laplacianVariance = 10.0), backfilled)
        sync.apply("demo", listOf(camera(generation = 2)))
        val changed = db.media().item(original.mediaId)!!
        assertNull(changed.exifTakenAtMs)
        assertNull(changed.cameraModel)
        assertNull(changed.perceptualHash)
        assertFalse(changed.hasExif)
        assertNull(changed.meanBrightness)
        assertNull(changed.laplacianVariance)
        assertFalse(store.applyCleanerImageMetadata(previous, 123L, true, "Demo", 0.03, 9.0))
        assertEquals(0, changed.enrichmentVersion)
    }

    @Test fun suspiciousExifFallsBackToTheDateOnlyName() = runBlocking {
        sync.apply("demo", listOf(record(name = "IMG-20261003-WA0001.jpg").copy(modifiedAtMs = 0)))
        val original = db.media().storeItem("demo", 1)!!
        assertTrue(store.apply(original, DetectedFormat.JPEG, null, null, 0, complete = true))
        val enriched = db.media().item(original.mediaId)!!
        assertEquals(0L, enriched.exifTakenAtMs)
        assertEquals(enriched.fileNameTakenAtMs, enriched.takenAt)
        assertFalse(enriched.takenAtHasTime)
        assertFalse(enriched.isSuspiciousDate)
    }

    @Test fun completeReaderToRoomPathSurvivesAnUnchangedSyncAndInvalidatesChangedContent() = runBlocking {
        val source = SyntheticMediaSource.create(context)
        val asset = source.items[0]
        val row = record().copy(displayName = "photo.png", path = "Pictures/Demo/photo.png", mimeType = "image/png")
        sync.apply("demo", listOf(row))
        val original = db.media().storeItem("demo", 1)!!
        val sources = SourceAppRepository(db, { SourceAppInfo("Demo", byteArrayOf(2)) }, { it })
        val enrichment = MediaEnrichment(db, context.contentResolver, sources)
        assertTrue(enrichment.enrich(original.mediaId, source.uri(asset)))
        val enriched = db.media().item(original.mediaId)!!
        assertEquals("PNG", enriched.detectedFormat)
        assertEquals(MediaDimensions(asset.width, asset.height).pixelArea, enriched.pixelArea)
        assertNotNull(enriched.thumbHash)
        assertNotNull(enriched.perceptualHash)
        assertFalse(enriched.hasExif)
        assertNotNull(db.metadata().sourceApp("com.example.source"))
        sync.apply("demo", listOf(row))
        val unchanged = db.media().item(original.mediaId)!!
        assertEquals(enriched.width, unchanged.width)
        assertEquals(enriched.rotationDegrees, unchanged.rotationDegrees)
        assertArrayEquals(enriched.thumbHash, unchanged.thumbHash)
        assertEquals(enriched.perceptualHash, unchanged.perceptualHash)
        sync.apply("demo", listOf(row.copy(generation = 2)))
        val changed = db.media().item(original.mediaId)!!
        assertEquals(0, changed.width)
        assertNull(changed.detectedFormat)
        assertNull(changed.thumbHash)
        assertEquals(original.mediaId, changed.mediaId)
    }
}
