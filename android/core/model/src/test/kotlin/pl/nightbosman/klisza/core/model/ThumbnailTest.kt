package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class ThumbnailTest {
    private val request = ThumbnailRequest("content://media/external/file/1", "demo", 1, 2, 3)
    @Test fun densityControlsDecodeSizeAndCacheIdentity() {
        assertEquals(listOf(270, 135, 90), GridDensity.entries.map { request.copy(density = it).edgePx })
        assertEquals(3, GridDensity.entries.map { request.copy(density = it).cacheKey }.distinct().size)
    }
    @Test fun everyFileVersionFieldInvalidatesTheThumbnail() {
        val changed = listOf(request.copy(uri = "content://media/external/file/2"), request.copy(mediaId = "other"),
            request.copy(generation = 2), request.copy(modifiedAtMs = 3), request.copy(sizeBytes = 4))
        assertEquals(request.cacheKey, request.copy().cacheKey)
        assertTrue(request.cacheKey.matches(Regex("[a-f0-9]{64}")))
        changed.forEach { assertNotEquals(request.cacheKey, it.cacheKey) }
        assertNotEquals(request.copy(uri = "ab", mediaId = "c").cacheKey,
            request.copy(uri = "a", mediaId = "bc").cacheKey)
    }
    @Test fun coversLargerThanAFourColumnTileAskForTheirOwnEdge() {
        assertEquals(listOf(null, null, 360, 360, 540), listOf(198, 270, 271, 319, 480).map(::coverEdgePx))
        val cover = request.copy(coverEdgePx = coverEdgePx(319))
        assertEquals(360, cover.edgePx)
        assertNotEquals(request.cacheKey, cover.cacheKey)
    }
    @Test fun memoryBudgetScalesWithDeviceAndKeepsBounds() {
        assertEquals(32 * 1024 * 1024, ThumbnailMemory.budgetBytes(256, false))
        assertEquals(16 * 1024 * 1024, ThumbnailMemory.budgetBytes(256, true))
        assertEquals(8 * 1024 * 1024, ThumbnailMemory.budgetBytes(16, true))
        assertEquals(96 * 1024 * 1024, ThumbnailMemory.budgetBytes(2048, false))
        assertEquals(96 * 1024 * 1024, ThumbnailMemory.hardwareBudgetBytes(256, 512, false))
        assertEquals(16 * 1024 * 1024, ThumbnailMemory.hardwareBudgetBytes(64, 64, false))
        assertEquals(16 * 1024 * 1024, ThumbnailMemory.hardwareBudgetBytes(256, 512, true))
    }

    @Test fun matchesVersionIgnoresDensityButRejectsFileChanges() {
        assertTrue(request.matchesVersion(request.copy(density = GridDensity.COLS_12)))
        assertTrue(request.matchesVersion(request.copy(coverEdgePx = 360)))
        assertFalse(request.matchesVersion(request.copy(generation = 2)))
        assertFalse(request.matchesVersion(request.copy(modifiedAtMs = 99)))
        assertFalse(request.matchesVersion(request.copy(sizeBytes = 99)))
        assertFalse(request.matchesVersion(request.copy(mediaType = MediaType.VIDEO)))
    }
}
