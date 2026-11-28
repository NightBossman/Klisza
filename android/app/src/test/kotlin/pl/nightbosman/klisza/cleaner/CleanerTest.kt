package pl.nightbosman.klisza.cleaner

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType

class CleanerTest {
    @Test fun collectionWaitsForFullDaysSinceInstallation() {
        val installed = 100L
        val sixtyDays = Duration.ofDays(60).toMillis()
        assertEquals(60, cleanerDaysRemaining(installed, installed - 1, 60))
        assertEquals(60, cleanerDaysRemaining(installed, installed, 60))
        assertEquals(1, cleanerDaysRemaining(installed, installed + sixtyDays - 1, 60))
        assertEquals(0, cleanerDaysRemaining(installed, installed + sixtyDays, 60))
    }

    @Test fun recoveryExcludesKeepersAndCountsOverlappingSuggestionsOnce() {
        val keeper = item("keeper", 120)
        val duplicate = item("duplicate", 120)
        val other = item("other", 100)
        val exact = CleanerCategoryResult(CleanerCategory.EXACT_DUPLICATES,
            listOf(CleanerGroup(listOf(keeper, duplicate), keeper)))
        val dark = CleanerCategoryResult(CleanerCategory.DARK,
            listOf(CleanerGroup(listOf(duplicate)), CleanerGroup(listOf(other))))
        assertEquals(1, exact.count)
        assertEquals(120L, exact.bytes)
        assertEquals(listOf(keeper, duplicate), exact.previews)
        assertEquals(220L, CleanerSnapshot(listOf(exact, dark)).bytes)
    }

    private fun item(id: String, size: Long) =
        GridMediaItem(id, "demo", 1, "$id.jpg", "$id.jpg", MediaType.IMAGE, size, 1, 1, null, null)
}
