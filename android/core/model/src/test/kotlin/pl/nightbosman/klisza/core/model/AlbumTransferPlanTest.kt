package pl.nightbosman.klisza.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumTransferPlanTest {
    @Test fun skipsIdenticalBytesUnderAnotherNameAndNumbersConflicts() {
        val target = listOf(file("target", "IMG.jpg", 4), file("existing", "img (2).JPG", 8))
        val sources = listOf(file("duplicate", "another.jpg", 4), file("different", "img.jpg", 4),
            file("second", "img.jpg", 6, sameVolume = false))
        val hashes = mapOf("target" to "same", "duplicate" to "same", "different" to "other")
        val plan = planAlbumTransfer(sources, target) { hashes[it.key] }

        assertEquals(1, plan.duplicates)
        assertEquals(1, plan.alreadyInAlbum)
        assertEquals(listOf("img (3).jpg", "img (4).jpg"), plan.entries.map { it.name })
        assertEquals(10L, plan.copyBytes)
        assertEquals(6L, plan.moveBytes)
    }

    @Test fun skipsItemsInTargetAndIdenticalSelectedItems() {
        val alreadyThere = file("present", "a.jpg", 4)
        val sources = listOf(alreadyThere, file("first", "b.jpg", 5), file("second", "c.jpg", 5))
        val read = mutableListOf<String>()
        val plan = planAlbumTransfer(sources, listOf(alreadyThere)) {
            read += it.key
            "same"
        }

        assertEquals(2, plan.duplicates)
        assertEquals(1, plan.alreadyInAlbum)
        assertEquals(1, plan.repeatedInSelection)
        assertEquals(listOf("b.jpg"), plan.entries.map { it.name })
        assertEquals(listOf("second", "first"), read)
        assertEquals(0L, plan.moveBytes)
    }

    @Test fun unknownHashesDoNotMatchAndSpaceCannotOverflow() {
        val plan = planAlbumTransfer(listOf(file("a", "photo", Long.MAX_VALUE, false),
            file("b", "PHOTO", Long.MAX_VALUE, false)), emptyList()) { null }

        assertEquals(0, plan.duplicates)
        assertEquals(listOf("photo", "PHOTO (2)"), plan.entries.map { it.name })
        assertEquals(Long.MAX_VALUE, plan.copyBytes)
        assertEquals(Long.MAX_VALUE, plan.moveBytes)
    }

    private fun file(key: String, name: String, size: Long, sameVolume: Boolean = true) =
        AlbumTransferFile(key, name, size, sameVolume)
}
