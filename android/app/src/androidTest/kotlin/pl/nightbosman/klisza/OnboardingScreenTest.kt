package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.designsystem.KliszaTheme
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.albums.*
import pl.nightbosman.klisza.core.data.*

class OnboardingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun text(id: Int) = compose.activity.getString(id)
    private fun render(content: @Composable () -> Unit) {
        compose.runOnUiThread { compose.activity.setContent { KliszaTheme { Surface { content() } } } }
    }

    @Test fun mediaStepHasNoSkipAndRequestsOnlyMedia() {
        var requested: OnboardingStep? = null
        var advanced = false
        render {
            OnboardingScreen(OnboardingUiState(settings = AppSettings(), step = OnboardingStep.MEDIA,
                access = MediaAccess(images = true), problem = OnboardingProblem.ACCESS_DENIED),
                { advanced = true }, {}, { requested = it }, {}, { _, _ -> }, {})
        }
        compose.onNodeWithText(text(R.string.onboarding_skip)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.onboarding_access_denied)).assertExists()
        compose.onNodeWithText(text(R.string.onboarding_grant)).performClick()
        compose.runOnIdle { assertEquals(OnboardingStep.MEDIA, requested); assertFalse(advanced) }
    }

    @Test fun readyReflectsRealProgressAndBlocksNavigationWhileScanning() {
        var state by mutableStateOf(OnboardingUiState(settings = AppSettings(), step = OnboardingStep.READY,
            access = MediaAccess(true, true), index = InitialIndexState.Scanning(100, 200)))
        var finished = false
        render { OnboardingScreen(state, {}, {}, {}, {}, { _, _ -> }, { finished = true }) }
        compose.onNodeWithText(text(R.string.onboarding_photos)).assertIsNotEnabled()
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(.5f, 0f..1f))).assertExists()
        compose.runOnIdle { state = state.copy(index = InitialIndexState.Ready(10_000)) }
        compose.onNodeWithText(compose.activity.getString(R.string.onboarding_index_ready, PolishFormats.number().format(10_000)))
            .assertExists()
        compose.onNodeWithText(text(R.string.onboarding_photos)).assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(finished) }
    }

    @Test fun readyWaitsForIndexAndOffersRetryAfterFailure() {
        var state by mutableStateOf(OnboardingUiState(settings = AppSettings(), step = OnboardingStep.READY,
            access = MediaAccess(true, true)))
        var retries = 0
        render { OnboardingScreen(state, {}, {}, {}, {}, { _, _ -> }, {}, { retries++ }) }
        compose.onNodeWithText(text(R.string.onboarding_photos)).assertIsNotEnabled()
        compose.runOnIdle { state = state.copy(index = InitialIndexState.Failed) }
        compose.onNodeWithText(text(R.string.onboarding_photos)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.onboarding_retry)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test fun miuiOpeningDoesNotConfirmAndEachConfirmationCanBeRevoked() {
        var state by mutableStateOf(OnboardingUiState(settings = AppSettings(), step = OnboardingStep.MIUI,
            access = MediaAccess(true, true, miui = true)))
        var opened: AccessTarget? = null
        render {
            OnboardingScreen(state, {}, {}, {}, { opened = it }, { target, value ->
                val settings = state.settings!!
                state = state.copy(settings = when (target) {
                    AccessTarget.MIUI_AUTOSTART -> settings.copy(miuiAutostartConfirmed = value)
                    AccessTarget.MIUI_BATTERY -> settings.copy(miuiBatteryConfirmed = value)
                    else -> settings.copy(miuiPopupsConfirmed = value)
                })
            }, {})
        }
        compose.onNodeWithText(text(R.string.onboarding_autostart)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(AccessTarget.MIUI_AUTOSTART, opened); assertFalse(state.settings!!.miuiAutostartConfirmed) }
        compose.onNodeWithText(text(R.string.onboarding_next)).assertIsNotEnabled()
        val labels = listOf(R.string.onboarding_autostart, R.string.onboarding_battery, R.string.onboarding_popups)
        labels.forEach { label ->
            compose.onNodeWithContentDescription(compose.activity.getString(R.string.onboarding_confirm_setting, text(label)))
                .assertIsOff().performScrollTo().performClick().assertIsOn()
        }
        compose.onNodeWithText(text(R.string.onboarding_next)).assertIsEnabled()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.onboarding_confirm_setting, text(labels.first())))
            .performClick().assertIsOff()
        compose.onNodeWithText(text(R.string.onboarding_next)).assertIsNotEnabled()
    }

    @Test fun largeTextKeepsOptionalActionsAndExplanationsReachable() {
        render {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                OnboardingScreen(OnboardingUiState(settings = AppSettings(), step = OnboardingStep.ALL_FILES),
                    {}, {}, {}, {}, { _, _ -> }, {})
            }
        }
        compose.onNodeWithText(text(R.string.onboarding_grant)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_skip)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_all_files_description)).performScrollTo().assertIsDisplayed()
        val button = compose.onNodeWithText(text(R.string.onboarding_grant)).getUnclippedBoundsInRoot()
        assertTrue((button.bottom - button.top).value >= 48f)
    }

    @Test fun completedFlowOpensPhotosAndSettingsReopensTheSameSteps() {
        val file = File(compose.activity.cacheDir, "onboarding-ui-${UUID.randomUUID()}.preferences_pb")
        val job = SupervisorJob()
        val models = ViewModelStore()
        val database = androidx.room.Room.inMemoryDatabaseBuilder(compose.activity, MediaIndex::class.java).build()
        val repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file })
        val permissions = object : PermissionAccess {
            override fun snapshot() = MediaAccess(true, true)
            override fun open(target: AccessTarget) = false
        }
        lateinit var model: OnboardingViewModel
        lateinit var foldersModel: ClaimFoldersViewModel
        try {
            runBlocking {
                database.media().putAlbum(AlbumEntity("demo", "demo", "Pictures/Demo/", "Demo"))
                database.media().putItems(listOf(MediaItemEntity("cover", "demo", null, "Pictures/Demo/demo.png",
                    "demo.png", MediaType.IMAGE, "image/png", "demo", 123, modifiedAtMs = 1)))
            }
            compose.runOnUiThread { model = OnboardingViewModel(repository, permissions, SavedStateHandle(),
                kotlinx.coroutines.flow.flowOf(InitialIndexState.Ready(1))); models.put("test", model)
                foldersModel = ClaimFoldersViewModel(AlbumRepository(database), SavedStateHandle())
                models.put("folders", foldersModel)
            }
            render { KliszaApp(model, {}, foldersModel) }
            compose.waitUntil(10_000) { model.state.value.settings != null }
            repeat(2) { compose.onNodeWithText(text(R.string.onboarding_next)).performClick() }
            repeat(4) { compose.onNodeWithText(text(R.string.onboarding_skip)).performClick() }
            compose.onNodeWithText(text(R.string.onboarding_photos)).performClick()
            compose.waitUntil(10_000) { !model.state.value.visible }
            compose.onNodeWithText(text(R.string.photos_title)).assertExists()
            compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
            compose.onNodeWithText(text(R.string.settings_title)).performClick()
            compose.onNodeWithText(text(R.string.settings_system)).assertExists()
            compose.onNodeWithText(text(R.string.claim_folders_title)).performScrollTo().performClick()
            compose.onNodeWithText("Demo").performScrollTo().performClick()
            compose.onNodeWithText(compose.activity.getString(R.string.claim_folders_apply, "1")).performClick()
            compose.onNodeWithText(text(R.string.claim_folders_confirm)).performClick()
            compose.waitUntil(5000) { foldersModel.state.value.folders.single().album.folderClass == FolderClass.OWN }
            compose.onNode(hasText(text(R.string.claim_folders_title)) and hasClickAction()).performScrollTo().performClick()
            val menu = hasContentDescription(compose.activity.getString(R.string.claim_folder_menu, "Demo"))
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(menu)
            compose.onNode(menu).performClick()
            compose.onNodeWithText(text(R.string.claim_folder_undo)).performClick()
            compose.waitUntil(5000) { foldersModel.state.value.folders.single().album.folderClass == FolderClass.UNKNOWN }
            compose.onNodeWithText(text(R.string.claim_folders_done)).performClick()
            compose.onNodeWithText(text(R.string.settings_check_access)).performScrollTo().performClick()
            compose.onNodeWithText(text(R.string.onboarding_welcome)).assertExists()
            compose.onNodeWithText(text(R.string.onboarding_next)).performClick()
            compose.onNodeWithText(text(R.string.onboarding_satisfied)).assertExists()
        } finally {
            compose.runOnUiThread { models.clear() }
            database.close()
            runBlocking { job.cancelAndJoin() }
            check(!file.exists() || file.delete())
        }
    }

    private fun claimFolder(id: String, name: String = id, folderClass: FolderClass = FolderClass.UNKNOWN) =
        ClaimFolder(AlbumEntity(id, "demo", "Pictures/$id/", name, folderClass), 1234, null)

    @Test fun enrichmentTracksOnlyLaidOutCoversAndClearsThemOnExit() {
        val visible = java.util.concurrent.atomic.AtomicReference<List<String>>(emptyList())
        val folders = (1..40).map { claimFolder("Demo$it").copy(visibleCoverId = "cover-$it") }
        render {
            ClaimFoldersScreen(ClaimFoldersState(folders = folders, loading = false), InitialIndexState.Ready(40),
                {}, {}, {}, {}, {}, {}, {}, onVisibleItems = { visible.set(it) })
        }
        compose.waitUntil(5000) { visible.get().contains("cover-1") }
        assertFalse(visible.get().contains("cover-40"))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Demo40"))
        compose.waitUntil(5000) { visible.get().contains("cover-40") }
        assertFalse(visible.get().contains("cover-1"))
        render { }
        compose.waitUntil(5000) { visible.get().isEmpty() }
    }


    @Test fun folderSelectionRequiresWarningAndCanBeSkippedWithoutSaving() {
        var state by mutableStateOf(ClaimFoldersState(folders = listOf(claimFolder("Demo")), loading = false))
        var claimed = false
        var skipped = false
        render {
            ClaimFoldersScreen(state, InitialIndexState.Ready(1234),
                { state = state.copy(selected = if (it in state.selected) emptySet() else setOf(it)) },
                { claimed = true }, {}, {}, { skipped = true }, {}, {}, onboarding = true)
        }
        compose.onNodeWithText("Demo").performScrollTo().performClick()
        saveFolderPreview("b5-folders.png")
        val action = compose.activity.getString(R.string.claim_folders_apply, "1")
        compose.onNodeWithText(action).performClick()
        compose.onNodeWithText(text(R.string.claim_folders_warning)).assertExists()
        compose.onNodeWithText(text(R.string.claim_folders_cancel)).performClick()
        compose.runOnIdle { assertFalse(claimed) }
        compose.onNodeWithText(text(R.string.onboarding_skip)).performClick()
        compose.runOnIdle { assertTrue(skipped); assertFalse(claimed) }
        compose.onNodeWithText(action).performClick()
        compose.onNodeWithText(text(R.string.claim_folders_confirm)).performClick()
        compose.runOnIdle { assertTrue(claimed) }
    }

    @Test fun folderGridLargeTextAndOwnMenuRemainReachable() {
        var unclaimed: String? = null
        val folders = listOf(claimFolder("Demo", "Długi album demonstracyjny z wakacji"),
            claimFolder("Own", folderClass = FolderClass.OWN),
            claimFolder("Protected", folderClass = FolderClass.APP))
        render {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ClaimFoldersScreen(ClaimFoldersState(folders = folders, loading = false), InitialIndexState.Ready(2468),
                    {}, {}, { unclaimed = it }, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText(text(R.string.claim_folders_done)).assertIsDisplayed()
        compose.onNodeWithText("Protected").assertDoesNotExist()
        compose.onNodeWithText("Długi album demonstracyjny z wakacji").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.claim_folder_menu, "Own"))
            .performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.claim_folder_undo)).performClick()
        compose.runOnIdle { assertEquals("Own", unclaimed) }
        val bounds = compose.onNodeWithText(text(R.string.claim_folders_done)).getUnclippedBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top).value >= 48f)
        saveFolderPreview("b5-folders-200.png")
    }

    @Test fun folderIndexFailureHasRetryAndSkipAndNoPrematureEmptyState() {
        var retried = false
        var state by mutableStateOf(ClaimFoldersState())
        var index by mutableStateOf<InitialIndexState>(InitialIndexState.Failed)
        render {
            ClaimFoldersScreen(state, index, {}, {}, {}, {}, {}, {},
                { retried = true }, onboarding = true)
        }
        compose.onNodeWithText(text(R.string.claim_folders_empty)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.onboarding_next)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.onboarding_skip)).assertIsEnabled()
        compose.onNodeWithText(text(R.string.onboarding_retry)).performScrollTo().performClick()
        compose.runOnIdle { assertTrue(retried) }
        compose.runOnIdle { state = ClaimFoldersState(loading = false, failed = true); index = InitialIndexState.Ready(0) }
        compose.onNodeWithText(text(R.string.claim_folders_empty)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.onboarding_next)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.onboarding_skip)).assertIsEnabled()
    }

    private fun saveFolderPreview(name: String) {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir(null), name).outputStream().use {
            check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
