package pl.nightbosman.klisza

import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.viewer.ExternalMediaKey
import pl.nightbosman.klisza.viewer.externalViewerPages

class ExternalViewerPagesTest {
    private val focus = item("image-2", 2, MediaType.IMAGE)
    private val video = item("video-1", 1, MediaType.VIDEO)
    private val anotherVolume = item("image-3", 2, MediaType.IMAGE).copy(volumeName = "demo-other")
    private val fallback = item("external", null, MediaType.IMAGE).copy(volumeName = "")
    private val source = ExternalMediaKey(focus.volumeName, 2)
    private val sort = MediaSort(SortField.NAME, SortDirection.ASCENDING)

    @Test fun findsTheRequestedPageByVolumeAndIdWithoutLosingSortOrder() {
        val pages = externalViewerPages(source, fallback, listOf(anotherVolume, video, focus),
            MediaAccess(images = true, videos = true), sort)
        assertTrue(pages.indexed)
        assertEquals(focus.mediaId, pages.startId)
        assertEquals(listOf(focus, anotherVolume, video), pages.items)
    }

    @Test fun aGrantForTheRequestedUriDoesNotExposeTheOtherPages() {
        val album = listOf(video, focus, anotherVolume)
        val alone = externalViewerPages(source, fallback, album, MediaAccess(), sort)
        assertEquals(listOf(focus), alone.items)
        val withVideoAccess = externalViewerPages(source, fallback, album, MediaAccess(videos = true), sort)
        assertEquals(listOf(focus, video), withVideoAccess.items)
    }

    @Test fun absentOrWrongTypeIndexMatchUsesTheStandaloneItem() {
        val access = MediaAccess(images = true, videos = true)
        val wrongType = focus.copy(mediaType = MediaType.VIDEO)
        for (index in listOf(source, null)) {
            val pages = externalViewerPages(index, fallback, listOf(wrongType, anotherVolume, video), access, sort)
            assertFalse(pages.indexed)
            assertEquals(fallback.mediaId, pages.startId)
            assertEquals(listOf(fallback), pages.items)
        }
    }

    private fun item(name: String, id: Long?, type: MediaType) = GridMediaItem(
        mediaId = name, volumeName = "demo-primary", mediaStoreId = id, path = "", displayName = name,
        mediaType = type, sizeBytes = 100, generationModified = 0, modifiedAtMs = 0, takenAt = null, durationMs = null)
}
