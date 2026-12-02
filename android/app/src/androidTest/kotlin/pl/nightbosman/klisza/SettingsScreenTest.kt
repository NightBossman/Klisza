package pl.nightbosman.klisza

import android.content.res.Configuration
import androidx.activity.compose.setContent
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.onboarding.*

class SettingsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val job = SupervisorJob()
    private val models = ViewModelStore()
    private lateinit var file: File
    private lateinit var repository: SettingsRepository
    private lateinit var model: OnboardingViewModel
    private var systemDark by mutableStateOf(false)
    private var rendered: ColorScheme? = null
    private fun text(id: Int) = PolishFormats.text(compose.activity.getString(id))

    @After fun close() = runBlocking {
        compose.runOnUiThread { models.clear() }
        job.cancelAndJoin()
        if (::file.isInitialized) check(!file.exists() || file.delete())
    }

    private fun setup() {
        file = File(compose.activity.cacheDir, "theme-${UUID.randomUUID()}.preferences_pb")
        repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file })
        compose.runOnUiThread {
            model = OnboardingViewModel(repository, object : PermissionAccess {
                override fun snapshot() = MediaAccess(true, true)
                override fun open(target: AccessTarget) = false
            }, SavedStateHandle())
            models.put("settings", model)
        }
        compose.waitUntil(10_000) { model.state.value.settings != null }
    }

    private fun render(scale: Float = 1f, dynamicAvailable: Boolean = true, failed: Boolean = false,
        onTrashRetention: (suspend (Int?, Int) -> Int)? = null) {
        compose.runOnUiThread {
            compose.activity.setContent {
                val state by model.state.collectAsStateWithLifecycle()
                val settings = state.settings!!
                val config = Configuration(LocalConfiguration.current).apply {
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                        if (systemDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                }
                val density = LocalDensity.current
                CompositionLocalProvider(LocalConfiguration provides config, LocalDensity provides Density(density.density, scale)) {
                    KliszaTheme(settings.themeMode, settings.dynamicColors) {
                        val scheme = MaterialTheme.colorScheme
                        SideEffect { rendered = scheme; compose.activity.applySystemBars(settings.themeMode.isDark(systemDark)) }
                        Surface {
                            SettingsScreen(settings, state.saving, failed, {}, model::setThemeMode, model::setDynamicColors,
                                {}, {}, dynamicColorsAvailable = dynamicAvailable, onGridDensity = model::setGridDensity,
                                onSort = model::setSort, onViewerChrome = model::setViewerChrome,
                                onAddToAlbumAction = model::setAddToAlbumAction, onTrashRetention = onTrashRetention,
                                onDeleteWarningLevel = model::setDeleteWarningLevel)
                        }
                    }
                }
            }
        }
    }

    @Test fun viewerStartChoicePersistsAtDoubleTextSize() {
        setup(); render(scale = 2f)
        compose.onNodeWithText(text(R.string.settings_viewer_chrome)).performScrollTo().performClick()
        val hidden = compose.onNode(hasText(text(R.string.settings_viewer_chrome_hidden)) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
        hidden.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(5000) { model.state.value.settings?.viewerChrome == ViewerChrome.HIDDEN && !model.state.value.saving }
        assertEquals(ViewerChrome.HIDDEN, runBlocking { repository.settings.first().viewerChrome })
        compose.onNodeWithText(text(R.string.settings_viewer_chrome)).performScrollTo().performClick()
        hidden.assertIsSelected()
    }

    @Test fun shorteningRetentionRequiresConfirmationAtDoubleTextSize() {
        setup()
        render(scale = 2f, onTrashRetention = { days, acceptedCount ->
            if (days == 1 && acceptedCount < 2) 2 else {
                repository.update { it.copy(trashRetention = days) }
                0
            }
        })
        val setting = compose.onNodeWithTag("settings_trash_retention")
        val oneDay = compose.onNodeWithText(text(R.string.trash_retention_one_day))
        val confirm = compose.onNodeWithText(text(R.string.trash_retention_confirm))
        setting.performScrollTo().performClick()
        oneDay.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        confirm.assertIsDisplayed()
        assertEquals(30, runBlocking { repository.settings.first().trashRetention })
        compose.onNodeWithText(text(R.string.claim_folders_cancel)).performClick()
        setting.performScrollTo().performClick()
        oneDay.performScrollTo().performClick()
        confirm.performClick()
        compose.waitUntil(5_000) { model.state.value.settings?.trashRetention == 1 }
        setting.assert(hasText(text(R.string.trash_retention_one_day)))
    }

    @Test fun albumActionPersistsAtDoubleTextSize() {
        setup(); render(scale = 2f)
        val setting = compose.onNodeWithTag("settings_add_album_action")
        setting.performScrollTo().performClick()
        fun action(resource: Int) = compose.onNode(hasText(text(resource)) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
        action(R.string.settings_add_album_ask).assertIsSelected()
        action(R.string.settings_add_album_copy).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(5_000) { model.state.value.settings?.addToAlbumAction == AddToAlbumAction.COPY && !model.state.value.saving }
        assertEquals(AddToAlbumAction.COPY, runBlocking { repository.settings.first().addToAlbumAction })
        setting.performScrollTo().performClick()
        action(R.string.settings_add_album_copy).assertIsSelected()
    }

    @Test fun deleteWarningLevelPersistsAtDoubleTextSize() {
        setup()
        render(scale = 2f)
        val setting = compose.onNodeWithTag("settings_delete_warning")
        fun option(resource: Int) = compose.onNode(hasText(text(resource)) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
        setting.performScrollTo().performClick()
        option(R.string.settings_delete_warning_archived).assertIsSelected()
        option(R.string.settings_delete_warning_all).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(5_000) { model.state.value.settings?.deleteWarningLevel == DeleteWarningLevel.ALL }
        assertEquals(DeleteWarningLevel.ALL, runBlocking { repository.settings.first().deleteWarningLevel })
        setting.performScrollTo().performClick()
        option(R.string.settings_delete_warning_all).assertIsSelected()
    }

    private fun choose(id: Int) {
        compose.onNodeWithText(text(R.string.settings_theme)).performScrollTo().performClick()
        compose.onNode(hasText(text(id)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        compose.waitUntil(10_000) { !model.state.value.saving }
    }

    @Test fun defaultSortWritesBothFieldsAndDialogReopensWithTheSavedChoice() {
        setup(); render(scale = 2f)
        compose.onNodeWithText(text(R.string.settings_default_sort)).performScrollTo().performClick()
        compose.onNodeWithTag("sort_DURATION").performScrollTo().performClick()
        compose.onNodeWithTag("sort_ASCENDING").performScrollTo().performClick()
        compose.onNodeWithTag("sort_apply").performClick()
        compose.waitUntil(5000) { model.state.value.settings?.sortField == SortField.DURATION && !model.state.value.saving }
        val saved = runBlocking { repository.settings.first() }
        assertEquals(SortDirection.ASCENDING, saved.sortDirection)
        assertEquals(ThemeMode.LIGHT, saved.themeMode)
        compose.onNodeWithText(text(R.string.settings_default_sort)).performScrollTo().performClick()
        compose.onNodeWithTag("sort_DURATION").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("sort_ASCENDING").performScrollTo().assertIsSelected()
    }

    @Test fun densityPickerWritesAllLevelsAndKeepsLargeTextChoicesReachable() {
        setup(); render(scale = 2f)
        for ((density, label) in listOf(GridDensity.COLS_12 to R.string.grid_density_12,
            GridDensity.COLS_8 to R.string.grid_density_8, GridDensity.COLS_4 to R.string.grid_density_4)) {
            compose.onNodeWithText(text(R.string.settings_grid_density)).performScrollTo().performClick()
            val choice = compose.onNode(hasText(text(label)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            choice.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
            compose.waitUntil(10_000) { !model.state.value.saving && model.state.value.settings!!.gridDensity == density }
            runBlocking { assertEquals(density, repository.settings.first().gridDensity) }
        }
    }

    @Test fun themeChangesImmediatelyAndWritesTheSameSettingsUsedAfterReopening() {
        setup(); render()
        compose.runOnIdle { assertEquals(kliszaColorScheme(false).surface, rendered!!.surface) }
        savePreview("settings-c1-light.png")
        choose(R.string.settings_theme_dark)
        compose.waitUntil(10_000) { model.state.value.settings!!.themeMode == ThemeMode.DARK }
        compose.runOnIdle {
            assertEquals(kliszaColorScheme(true).surface, rendered!!.surface)
            assertFalse(WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars)
        }
        runBlocking { assertEquals(ThemeMode.DARK, repository.settings.first().themeMode) }
        savePreview("settings-c1-dark.png")
        render()
        compose.onNodeWithText(text(R.string.settings_theme_dark)).assertExists()
        choose(R.string.settings_theme_light)
        compose.waitUntil(10_000) { model.state.value.settings!!.themeMode == ThemeMode.LIGHT }
        compose.runOnIdle {
            assertEquals(kliszaColorScheme(false).surface, rendered!!.surface)
            assertTrue(WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars)
        }
    }

    @Test fun systemThemeFollowsConfigurationAndManualThemeOverridesIt() {
        setup(); render()
        choose(R.string.settings_theme_system)
        compose.runOnIdle { systemDark = true }
        compose.runOnIdle { assertEquals(kliszaColorScheme(true).surface, rendered!!.surface) }
        compose.runOnIdle { systemDark = false }
        compose.runOnIdle { assertEquals(kliszaColorScheme(false).surface, rendered!!.surface) }
        choose(R.string.settings_theme_dark)
        compose.runOnIdle { assertEquals(kliszaColorScheme(true).surface, rendered!!.surface) }
    }

    @Test fun wallpaperUpdatesAccentsAndKeepsTheNeutralBackground() {
        setup(); render()
        choose(R.string.settings_theme_dark)
        compose.onNodeWithText(text(R.string.settings_dynamic_colors)).assertIsOff().performScrollTo().performClick()
        compose.waitUntil(10_000) { model.state.value.settings!!.dynamicColors }
        compose.runOnIdle {
            assertEquals(dynamicDarkColorScheme(compose.activity).primary, rendered!!.primary)
            assertEquals(kliszaColorScheme(true).surface, rendered!!.surface)
            assertEquals(kliszaColorScheme(true).error, rendered!!.error)
        }
        compose.onNodeWithText(text(R.string.settings_dynamic_colors)).assertIsOn().performClick()
        compose.waitUntil(10_000) { !model.state.value.settings!!.dynamicColors }
        compose.runOnIdle { assertEquals(kliszaColorScheme(true).primary, rendered!!.primary) }
    }

    @Test fun missingWallpaperSupportHidesTheOptionAndWriteFailureRemainsVisible() {
        setup(); render(dynamicAvailable = false, failed = true)
        compose.onNodeWithText(text(R.string.settings_dynamic_colors)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.onboarding_write_failed)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.settings_theme)).assertHasClickAction()
    }

    @Test fun twoHundredPercentTextKeepsAllChoicesAndTouchTargetsReachable() {
        setup(); render(scale = 2f)
        val theme = compose.onNodeWithText(text(R.string.settings_theme)).performScrollTo()
        val bounds = theme.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom.value - bounds.top.value >= 48f)
        savePreview("settings-c1-large.png")
        choose(R.string.settings_theme_system)
        compose.onNodeWithText(text(R.string.settings_dynamic_colors)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.settings_check_access)).performScrollTo().assertIsDisplayed()
    }

    @Test fun reducedMotionUsesAnIndeterminateStaticBar() {
        compose.runOnUiThread {
            compose.activity.setContent {
                KliszaTheme {
                    CompositionLocalProvider(LocalKliszaAnimationsEnabled provides false) { KliszaLoadingIndicator() }
                }
            }
        }
        val bounds = compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).getUnclippedBoundsInRoot()
        assertEquals(4f, bounds.bottom.value - bounds.top.value, .1f)
    }

    @Test fun packagedInstrumentSansRendersPolishAndTabularDigits() {
        var widths = emptyList<Int>()
        var polishWidth = 0
        compose.runOnUiThread {
            compose.activity.setContent {
                KliszaTheme {
                    val measure = rememberTextMeasurer()
                    val digits = ('0'..'9').map { measure.measure(AnnotatedString(it.toString()),
                        style = MaterialTheme.typography.bodyLarge).size.width }
                    val polish = measure.measure(AnnotatedString("ĄĆĘŁŃÓŚŹŻ ąćęłńóśźż"), style = MaterialTheme.typography.bodyLarge)
                    SideEffect { widths = digits; polishWidth = polish.size.width }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(10, widths.size)
            assertTrue(widths.all { it > 0 })
            assertEquals(1, widths.distinct().size)
            assertTrue(polishWidth > 0)
        }
    }

    private fun savePreview(name: String) {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir(null), name).outputStream().use {
            check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
