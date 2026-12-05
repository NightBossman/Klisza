package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.foundation.lazy.rememberLazyListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.cleaner.CleanerCategoryContent
import pl.nightbosman.klisza.cleaner.CleanerCategoryResult
import pl.nightbosman.klisza.cleaner.CleanerGroup
import pl.nightbosman.klisza.cleaner.CleanerOverview
import pl.nightbosman.klisza.cleaner.CleanerSnapshot
import pl.nightbosman.klisza.core.designsystem.KliszaTheme
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType

class CleanerScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun groupedTilesOpenTheirGroupAndConfirmationSendsOnlyTheSuggestion() {
        val keeper = item("keeper")
        val duplicate = item("duplicate")
        val group = CleanerGroup(listOf(keeper, duplicate), keeper)
        val result = CleanerCategoryResult(CleanerCategory.EXACT_DUPLICATES, listOf(group))
        var opened: Pair<String, List<String>>? = null
        var moved = emptySet<String>()
        compose.runOnUiThread { compose.activity.setContent {
            var selected by remember { mutableStateOf(emptySet<String>()) }
            KliszaTheme { Surface {
                CleanerCategoryContent(result, selected, { null }, { selected = it },
                    open = { media, from -> opened = media.mediaId to from.items.map { it.mediaId } },
                    ignore = {}, reveal = {}, move = { moved = it }, allFiles = true, onGrantFiles = {},
                    settings = AppSettings(), onDensity = {}, active = true)
            } }
        } }
        compose.onNodeWithTag("cleaner_open_keeper").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("keeper" to listOf("keeper", "duplicate"), opened) }
        compose.onNodeWithTag("cleaner_select_suggested").performClick()
        compose.onNodeWithTag("cleaner_select_keeper").assertIsOff()
        compose.onNodeWithTag("cleaner_select_duplicate").assertIsOn()
        compose.onNodeWithTag("cleaner_move").performClick()
        compose.runOnIdle { assertEquals(emptySet<String>(), moved) }
        compose.onNodeWithTag("cleaner_confirm_move").performClick()
        compose.runOnIdle { assertEquals(setOf("duplicate"), moved) }
    }

    @Test fun unopenedCategoryWorksWhileCollectingAndTheTotalIsCentredInItsOwnContainer() {
        val since = java.time.LocalDate.of(2026, 12, 4).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val unopened = CleanerCategoryResult(CleanerCategory.UNOPENED_LARGE, listOf(CleanerGroup(listOf(item("film")))),
            daysRemaining = 59, countedSinceMs = since)
        val empty = CleanerCategoryResult(CleanerCategory.DARK, emptyList())
        var opened: CleanerCategory? = null
        compose.runOnUiThread { compose.activity.setContent {
            KliszaTheme { Surface {
                CleanerOverview(CleanerSnapshot(listOf(empty, unopened)), rememberLazyListState(), { null }) { opened = it }
            } }
        } }
        val card = compose.onNodeWithTag("cleaner_category_UNOPENED_LARGE")
        compose.onNodeWithTag("cleaner_counted_since", useUnmergedTree = true).assertTextEquals("Otwarcia liczone od 4 grudnia")
        val cards = listOf("cleaner_category_UNOPENED_LARGE", "cleaner_category_DARK")
            .map { compose.onNodeWithTag(it).getBoundsInRoot().top.value }
        assertEquals(cards.sorted(), cards)
        val summary = compose.onNodeWithTag("cleaner_summary").assertIsDisplayed().getBoundsInRoot()
        val total = compose.onNodeWithText(compose.activity.getString(R.string.cleaner_recover)).getBoundsInRoot()
        assertEquals(((summary.left + summary.right) / 2).value, ((total.left + total.right) / 2).value, 1f)
        assertTrue(cards.first() - summary.bottom.value >= 24f)
        card.performClick()
        compose.runOnIdle { assertEquals(CleanerCategory.UNOPENED_LARGE, opened) }
    }

    private fun item(id: String) =
        GridMediaItem(id, "demo", 1, "$id.jpg", "$id.jpg", MediaType.IMAGE, 100, 1, 1, null, null)
}
