package pl.nightbosman.klisza.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.nightbosman.klisza.core.media.SyntheticMediaCatalog

class SyntheticMediaCatalogTest {
    @Test
    fun tenThousandRecordsHaveStableDistinctIdentityAndRelativePaths() {
        val catalog = SyntheticMediaCatalog()
        assertEquals(10_000, catalog.size)
        assertEquals(10_000, catalog.map { it.id }.toSet().size)
        assertEquals(10_000, catalog.map { it.relativePath }.toSet().size)
        assertEquals(catalog.toList(), SyntheticMediaCatalog().toList())
        assertEquals(10_000L, catalog.last().id)
        assertTrue(catalog.zipWithNext().all { (first, second) -> first.takenAt > second.takenAt })
        assertTrue(catalog.all { !it.relativePath.startsWith('/') && !it.relativePath.contains("..") })
    }

    @Test
    fun mixedMediaHaveSeparateFilesAndCorrectDimensionsAndDurations() {
        val catalog = SyntheticMediaCatalog()
        assertEquals(1_000, catalog.count { it.durationMs != null })
        assertEquals(10_000, catalog.map { it.assetName }.toSet().size)
        assertEquals(66, catalog.map { it.templateName }.toSet().size)
        assertTrue(catalog.all { it.width > 0 && it.height > 0 })
        assertEquals(setOf(1_000L, 2_000L), catalog.mapNotNull { it.durationMs }.toSet())
        assertEquals(setOf("png", "mp4", "webm"), catalog.map { it.detectedFormat }.toSet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidDatasetSizeIsRejected() { SyntheticMediaCatalog(0) }

    @Test(expected = IndexOutOfBoundsException::class)
    fun indexBeyondTheDatasetIsRejected() { SyntheticMediaCatalog()[10_000] }
}
