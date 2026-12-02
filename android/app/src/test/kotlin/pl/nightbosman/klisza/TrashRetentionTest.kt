package pl.nightbosman.klisza

import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.TrashExpiryItem

class TrashRetentionTest {
    private val day = 240_000L
    private val directory = ".Klisza/Kosz-debug/"
    private val retention = TrashRetention(directory, day)
    private val trashedAt = 30 * day
    private val item = TrashExpiryItem("public", "${directory}public.jpg", trashedAt,
        isExpiryHeld = false, isPrivate = false, sizeBytes = 15)

    @Test fun shorteningReturnsOnlyNewlyDueItems() {
        val held = item.copy(mediaId = "held", isExpiryHeld = true)
        val legacy = item.copy(mediaId = "legacy", trashedPath = ".Klisza/Kosz/legacy.jpg")
        val older = item.copy(mediaId = "old", trashedAtMs = trashedAt - 30 * day)
        val entries = listOf(item, held, legacy, older)
        assertEquals(1, retention.newlyDue(entries, 30, 1, trashedAt + day))
        assertEquals(2, retention.newlyDue(entries, null, 1, trashedAt + day))
        assertEquals(0, retention.newlyDue(entries, 30, null, trashedAt + day))
    }

    @Test fun oneDayWarnsAtHalfDayAndCombinesPrivateAndPublicCounts() {
        val private = item.copy(mediaId = "private", isPrivate = true, sizeBytes = 17)
        val held = item.copy(mediaId = "held", isExpiryHeld = true)
        val entries = listOf(item, private, held)
        val warning = trashedAt + day / 2
        val before = retention.window(entries, 1, warning - 1)
        assertTrue(before.upcoming.isEmpty())
        assertEquals(warning, before.nextAt)
        val during = retention.window(entries, 1, warning)
        assertEquals(listOf(item, private), during.upcoming)
        assertEquals(1, during.held)
        assertEquals(32L, during.sizeBytes)
        assertEquals(trashedAt + day, during.nextAt)
        assertTrue(retention.window(entries, 1, trashedAt + day).upcoming.isEmpty())
        assertNull(retention.window(entries, null, warning).nextAt)
    }

    @Test fun longerRetentionWarnsOneDayBeforeExpiry() {
        val warning = trashedAt + 6 * day
        assertEquals(warning, retention.window(listOf(item), 7, warning - 1).nextAt)
        assertEquals(listOf(item), retention.window(listOf(item), 7, warning).upcoming)
        assertEquals(trashedAt + Int.MAX_VALUE * day,
            retention.deadline(item.trashedPath, trashedAt, Int.MAX_VALUE))
    }

    @Test fun receiptStartsANewRetentionPeriod() {
        val receiptAt = trashedAt + 5 * day
        val released = item.copy(retentionStartedAtMs = receiptAt)
        assertEquals(receiptAt + day / 2, retention.window(listOf(released), 1, receiptAt).nextAt)
        assertEquals(0, retention.newlyDue(listOf(released), null, 1, receiptAt))
        assertEquals(1, retention.newlyDue(listOf(released), null, 1, receiptAt + day))
    }
}
