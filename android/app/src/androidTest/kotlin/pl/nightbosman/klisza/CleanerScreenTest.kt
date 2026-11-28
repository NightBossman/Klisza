package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.cleaner.CleanerCategoryContent
import pl.nightbosman.klisza.cleaner.CleanerCategoryResult
import pl.nightbosman.klisza.cleaner.CleanerGroup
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

    private fun item(id: String) =
        GridMediaItem(id, "demo", 1, "$id.jpg", "$id.jpg", MediaType.IMAGE, 100, 1, 1, null, null)
}
