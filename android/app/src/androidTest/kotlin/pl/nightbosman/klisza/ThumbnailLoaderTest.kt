package pl.nightbosman.klisza

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*

class ThumbnailLoaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.cacheDir, "thumbnails-test-${UUID.randomUUID()}").apply { mkdirs() }
    private val inserted = mutableListOf<Uri>()
    private val request = ThumbnailRequest("content://demo/1", "demo", 1, 2, 3)
    private fun disk(limit: Long = 512_000_000) = ThumbnailDiskCache(directory, limit)
    private fun image(edge: Int = 270) = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888).apply { eraseColor(0xff306090.toInt()) }
    @After fun clean() {
        inserted.forEach { context.contentResolver.delete(it, null, null) }
        directory.listFiles()?.forEach { check(it.delete()) }
        check(directory.delete())
    }

    @Test fun diskEvictsLeastRecentlyUsedAndRestoresAccessOrderAfterRestart() {
        val a = request.cacheKey
        val b = request.copy(mediaId = "b").cacheKey
        val c = request.copy(mediaId = "c").cacheKey
        val cache = disk(8)
        cache.write(a, byteArrayOf(1, 2, 3, 4))
        cache.write(b, byteArrayOf(5, 6, 7, 8))
        File(directory, "$a.webp").setLastModified(10_000)
        File(directory, "$b.webp").setLastModified(20_000)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), cache.read(a))
        val reopened = disk(8)
        reopened.write(c, byteArrayOf(9, 10, 11, 12))
        assertNull(reopened.read(b))
        assertNotNull(reopened.read(a))
        assertNotNull(reopened.read(c))
        assertEquals(8L, directory.listFiles()!!.sumOf { it.length() })
        reopened.write(a, ByteArray(9))
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), reopened.read(a))
    }

    @Test fun memoryThenDiskAvoidSourceAndChangedVersionRefetches() = runBlocking {
        val calls = AtomicInteger()
        val loader = ThumbnailLoader(context, disk = disk(), fetch = { r, _ -> calls.incrementAndGet(); image(r.edgePx) })
        val first = requireNotNull(loader.load(request))
        assertEquals(Bitmap.Config.HARDWARE, first.config)
        assertFalse(first.isMutable)
        assertSame(first, loader.load(request))
        assertEquals(1, calls.get())
        loader.clearMemory()
        assertNull(loader.peek(request))
        assertNotSame(first, loader.load(request))
        assertEquals(1, calls.get())
        requireNotNull(loader.load(request.copy(generation = 2)))
        assertEquals(2, calls.get())
        val reopened = ThumbnailLoader(context, disk = disk(), fetch = { _, _ -> throw AssertionError("Source must not be opened") })
        assertNotNull(reopened.load(request))
    }

    @Test fun smallMemoryEvictsOldBitmapsWithoutRecyclingThoseStillDisplayed() = runBlocking {
        val loader = ThumbnailLoader(context, memoryBytes = 300_000, disk = disk(), fetch = { r, _ -> image(r.edgePx) })
        val first = requireNotNull(loader.load(request))
        loader.load(request.copy(mediaId = "second"))
        assertNull(loader.peek(request))
        assertFalse(first.isRecycled)
    }

    @Test fun corruptedDiskFallsBackAndUnavailableCacheDoesNotHideThumbnail() = runBlocking {
        disk().write(request.cacheKey, byteArrayOf(1, 2, 3))
        val calls = AtomicInteger()
        val loader = ThumbnailLoader(context, disk = disk(), fetch = { r, _ -> calls.incrementAndGet(); image(r.edgePx) })
        assertNotNull(loader.load(request))
        assertEquals(1, calls.get())
        val unavailable = File(directory, "blocked").apply { writeText("demo") }
        assertNotNull(ThumbnailLoader(context, disk = ThumbnailDiskCache(unavailable), fetch = { r, _ -> image(r.edgePx) }).load(request))
    }

    @Test fun cancellationReachesBlockingProviderAndDoesNotPublishOrCacheResult() = runBlocking {
        val entered = CountDownLatch(1)
        val cancelled = CountDownLatch(1)
        val loader = ThumbnailLoader(context, disk = disk(), fetch = { _, signal ->
            signal.setOnCancelListener { cancelled.countDown() }
            entered.countDown()
            check(cancelled.await(5, TimeUnit.SECONDS))
            signal.throwIfCanceled()
            image()
        })
        val loading = launch(Dispatchers.Default) { loader.load(request); fail("Cancelled result was published") }
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        loading.cancelAndJoin()
        assertEquals(0, cancelled.count)
        assertNull(loader.peek(request))
        assertNull(disk().read(request.cacheKey))
    }

    @Test fun sourceFailuresRemainRetryableAndConcurrencyIsBounded() = runBlocking {
        val active = AtomicInteger()
        val maximum = AtomicInteger()
        val loader = ThumbnailLoader(context, disk = disk(), fetch = { r, _ ->
            val count = active.incrementAndGet()
            maximum.updateAndGet { maxOf(it, count) }
            try { Thread.sleep(40); if (r.mediaId == "missing") throw IOException("Unavailable"); image(r.edgePx) }
            finally { active.decrementAndGet() }
        })
        (1..12).map { async { loader.load(request.copy(mediaId = "$it")) } }.awaitAll().forEach { assertNotNull(it) }
        assertTrue(maximum.get() in 2..4)
        assertNull(loader.load(request.copy(mediaId = "missing")))
        assertNull(loader.peek(request.copy(mediaId = "missing")))
    }

    @Test fun realImageAndVideoDecodeToHardwareAtEveryDensityThroughFileAndMediaStore() = runBlocking {
        val source = SyntheticMediaSource.create(context)
        val loader = ThumbnailLoader(context, disk = disk())
        for (record in listOf(source.items.first(), source.items.first { it.durationMs != null })) {
            val type = if (record.durationMs == null) MediaType.IMAGE else MediaType.VIDEO
            val file = File(source.root, record.assetName)
            val collection = if (type == MediaType.VIDEO) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "klisza-thumbnail-${UUID.randomUUID()}.${file.extension}")
                put(MediaStore.MediaColumns.MIME_TYPE, if (type == MediaType.VIDEO) "video/mp4" else "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/KliszaThumbnailTests")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = requireNotNull(context.contentResolver.insert(collection, values)).also { inserted += it }
            context.contentResolver.openOutputStream(uri)!!.use { output -> file.inputStream().use { it.copyTo(output) } }
            context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            for (input in listOf(Uri.fromFile(file), uri)) for (density in GridDensity.entries) {
                val r = request.copy(uri = input.toString(), mediaId = input.toString(), density = density, mediaType = type)
                val bitmap = requireNotNull(loader.load(r)) { "Decode failed: ${type} / $density" }
                assertEquals(r.edgePx, bitmap.width)
                assertEquals(r.edgePx, bitmap.height)
                assertEquals(Bitmap.Config.HARDWARE, bitmap.config)
            }
        }
    }

    @Test fun peekBestReusesOtherInRamDensitiesForSameVersionAndTrimMemoryKeepsMildCache() = runBlocking {
        val loader = ThumbnailLoader(context, memoryBytes = 4 * 1024 * 1024, disk = disk(),
            fetch = { r, _ -> image(r.edgePx) })
        val c4 = request.copy(density = GridDensity.COLS_4)
        val c8 = request.copy(density = GridDensity.COLS_8)
        val c12 = request.copy(density = GridDensity.COLS_12)
        val b4 = requireNotNull(loader.load(c4))
        assertSame(b4, loader.peekBest(c8))
        assertSame(b4, loader.peekBest(c12))
        assertNull(loader.peekBest(c12.copy(generation = 2)))
        val b8 = requireNotNull(loader.load(c8))
        assertSame(b8, loader.peekBest(c12))
        loader.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE)
        assertSame(b4, loader.peek(c4))
        loader.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        assertNull(loader.peek(c4))
        assertNull(loader.peekBest(c12))
    }
}
