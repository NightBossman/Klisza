package pl.nightbosman.klisza.core.media

import java.io.File
import java.nio.file.Files
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class ThumbnailDiskCacheTest {
    private val directory: File = Files.createTempDirectory("klisza-thumb-cache").toFile()

    @After
    fun clean() {
        directory.deleteRecursively()
    }

    @Test
    fun readHitsDirectlyWithoutScanningDirectoryAndWriteStillCleansAndEvictsLru() {
        val a = "a".repeat(64)
        val b = "b".repeat(64)
        val c = "c".repeat(64)
        val stray = File(directory, "stray.tmp").apply { writeText("keep-until-write") }
        File(directory, "$a.webp").apply { writeBytes(byteArrayOf(1, 2, 3, 4)); setLastModified(10_000) }
        File(directory, "$b.webp").apply { writeBytes(byteArrayOf(5, 6, 7, 8)); setLastModified(20_000) }

        val cache = ThumbnailDiskCache(directory, maxBytes = 8)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), cache.read(a))
        // Direct cold read skips scanning the directory, so stray files wait until write initializes LRU.
        assertTrue(stray.exists())

        cache.write(c, byteArrayOf(9, 10, 11, 12))
        assertFalse(stray.exists())
        assertNull(cache.read(b))
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), cache.read(a))
        assertArrayEquals(byteArrayOf(9, 10, 11, 12), cache.read(c))
    }

    @Test
    fun parallelReadsAndInvalidInputsBehaveSafely() {
        val keys = (0 until 16).map { "%064x".format(it) }
        val payload = byteArrayOf(42, 43, 44, 45)
        keys.forEach { File(directory, "$it.webp").writeBytes(payload) }
        val cache = ThumbnailDiskCache(directory, maxBytes = 1024)
        val pool = Executors.newFixedThreadPool(4)
        try {
            val results = pool.invokeAll(keys.map { key -> Callable { cache.read(key) } }).map { it.get() }
            results.forEach { assertArrayEquals(payload, it) }
        } finally {
            pool.shutdownNow()
        }
        assertThrows(IllegalArgumentException::class.java) { cache.read("not-hex") }
        assertThrows(IllegalArgumentException::class.java) { cache.read("A".repeat(64)) }
        val emptyKey = "f".repeat(64)
        File(directory, "$emptyKey.webp").writeBytes(byteArrayOf())
        assertNull(cache.read(emptyKey))
        assertFalse(File(directory, "$emptyKey.webp").exists())
    }
}
