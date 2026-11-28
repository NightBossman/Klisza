package pl.nightbosman.klisza

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import pl.nightbosman.klisza.cleaner.DuplicateAnalysis
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.files.MediaContentHashReader
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*

class MediaStoreSyncTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
    private val folder = "Movies/KliszaTest-${UUID.randomUUID()}/"
    private val owned = mutableListOf<Uri>()
    private val real = AndroidMediaStoreSource(context)
    private var fullReads = 0
    private val bounds = mutableListOf<Long?>()
    private val source = object : MediaStoreSource {
        override suspend fun volumes() = setOf(volume)
        override suspend fun version(volume: String) = real.version(volume)
        override suspend fun presentIds(volume: String) = real.presentIds(volume).intersect(owned.map { ContentUris.parseId(it) }.toSet())
        override suspend fun readChanges(volume: String, after: Long?, through: Long,
            consume: suspend (List<MediaStoreRecord>) -> Unit) {
            if (after == null) fullReads++
            bounds += after
            real.readChanges(volume, after, through) { page ->
                val records = page.filter { it.path.startsWith(folder) }
                if (records.isNotEmpty()) consume(records)
            }
        }
    }
    private val sync = IndexSync(db, source)

    @Before fun grantMediaAccess() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.READ_MEDIA_IMAGES)
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.READ_MEDIA_VIDEO)
    }

    @After fun close() {
        try { owned.toList().forEach(::removeFixture) } finally { db.close() }
    }

    private fun removeFixture(uri: Uri) {
        check(uri in owned)
        assertEquals(1, resolver.delete(uri, null, null))
        owned.remove(uri)
    }

    private fun insert(pending: Boolean = false, bytes: ByteArray? = null): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "demo-${owned.size}.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.getContentUri(volume), values))
        owned += uri
        resolver.openOutputStream(uri)!!.use { output ->
            if (bytes == null) context.assets.open("demo-media/landscape.mp4").use { it.copyTo(output) }
            else output.write(bytes)
        }
        if (!pending) update(uri, MediaStore.MediaColumns.IS_PENDING, 0)
        return uri
    }

    private fun update(uri: Uri, key: String, value: Int) {
        assertEquals(1, resolver.update(uri, ContentValues().apply { put(key, value) }, null, null))
    }

    @Test fun realOwnerAndFolderCoverUseOnlyTheDemoFixture() = runBlocking {
        insert()
        sync.synchronize()
        val item = db.media().observeVisibleItems().first().single()
        assertEquals(context.packageName, item.ownerPackageName)
        assertEquals(FolderClass.UNKNOWN, db.media().album(item.albumId!!)!!.folderClass)
        val cover = pl.nightbosman.klisza.albums.loadFolderCover(context, item)
        assertNotNull(cover)
        assertTrue(cover!!.width > 0 && cover.height > 0)
    }

    @Test fun exactDuplicatesReadOnlyRepeatedSizesAndMatchOriginalBytes() = runBlocking {
        val original = context.assets.open("demo-media/landscape.mp4").use { it.readBytes() }
        val first = ContentUris.parseId(insert())
        val second = ContentUris.parseId(insert())
        val different = ContentUris.parseId(insert(bytes = original.copyOf().apply {
            this[lastIndex] = (last().toInt() xor 1).toByte()
        }))
        val unique = ContentUris.parseId(insert(bytes = original + 0.toByte()))
        sync.synchronize()
        val dao = db.media()
        val reads = mutableListOf<Long>()
        val reader = MediaContentHashReader(context, EnrichmentDispatcher.io)
        val analysis = DuplicateAnalysis(db, { item ->
            reads += requireNotNull(item.mediaStoreId)
            reader.read(item)
        }, {})

        assertTrue(analysis.drain())
        assertEquals(setOf(first, second, different), reads.toSet())
        val group = analysis.observeGroups().first().single()
        assertEquals(setOf(first, second), (listOf(group.keeper) + group.duplicates).map { it.mediaStoreId }.toSet())
        val expected = java.security.MessageDigest.getInstance("SHA-256").digest(original).toHexString()
        val copy = requireNotNull(dao.storeItem(volume, second))
        assertEquals(expected, copy.contentHash)
        assertNotEquals(expected, dao.storeItem(volume, different)?.contentHash)
        assertNull(dao.storeItem(volume, unique)?.contentHash)
        assertTrue(analysis.drain())
        assertEquals(3, reads.size)

        db.metadata().putIgnore(CleanerIgnoreEntity(copy.mediaId, CleanerCategory.EXACT_DUPLICATES, 1))
        assertTrue(analysis.observeGroups().first().isEmpty())
    }

    @Test fun observerAddsMovesAndRemovesRealMediaWithoutAnotherFullRead() = runBlocking {
        val first = insert()
        val monitor = launch { sync.observe(mediaStoreChanges(resolver)) }
        try {
            withTimeout(15_000) { sync.state.first { it is InitialIndexState.Ready } }
            assertEquals(1, fullReads)
            val before = db.media().storeItem(volume, ContentUris.parseId(first))!!
            assertEquals(MediaType.VIDEO, before.mediaType)
            assertEquals(320, before.width)
            assertEquals(180, before.height)
            assertEquals(2000L, before.durationMs)
            db.metadata().putFavorite(FavoriteEntity(before.mediaId, 1))
            val second = insert()
            withTimeout(15_000) { db.media().observeVisibleCount().first { it == 2 } }
            assertEquals(1, resolver.update(first, ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${folder}Moved/")
            }, null, null))
            val moved = withTimeout(15_000) { db.media().observeVisibleItems().first { items ->
                items.any { it.mediaId == before.mediaId && it.path.startsWith("${folder}Moved/") }
            } }.single { it.mediaId == before.mediaId }
            assertNotEquals(before.albumId, moved.albumId)
            assertNotNull(db.metadata().favorite(before.mediaId))
            removeFixture(second)
            withTimeout(15_000) { db.media().observeVisibleCount().first { it == 1 } }
            assertTrue(db.media().storeItem(volume, ContentUris.parseId(second))!!.isMissing)
            assertEquals(1, fullReads)
            assertTrue(bounds.drop(1).all { it != null })
        } finally { monitor.cancelAndJoin() }
    }

    @Test fun offlineDeletionPendingAndTrashAreReconciledAfterRestart() = runBlocking {
        val first = insert()
        val pending = insert(pending = true)
        sync.synchronize()
        assertEquals(InitialIndexState.Ready(1), sync.state.value)
        update(pending, MediaStore.MediaColumns.IS_PENDING, 0)
        sync.synchronize()
        assertEquals(InitialIndexState.Ready(2), sync.state.value)
        update(first, MediaStore.MediaColumns.IS_TRASHED, 1)
        sync.synchronize()
        assertEquals(InitialIndexState.Ready(1), sync.state.value)
        update(first, MediaStore.MediaColumns.IS_TRASHED, 0)
        sync.synchronize()
        assertEquals(InitialIndexState.Ready(2), sync.state.value)
        removeFixture(first)
        val restarted = IndexSync(db, source)
        restarted.synchronize()
        assertEquals(InitialIndexState.Ready(1), restarted.state.value)
        assertEquals(1, fullReads)
    }
}
