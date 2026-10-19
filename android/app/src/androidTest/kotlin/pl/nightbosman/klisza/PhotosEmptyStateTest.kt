package pl.nightbosman.klisza

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.photos.*

class PhotosEmptyStateTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val job = SupervisorJob()
    private val models = ViewModelStore()
    private val name = "empty-photos-${UUID.randomUUID()}.db"
    private var database: MediaIndex? = null
    private var preferences: File? = null
    private var allowed by mutableStateOf(true)
    private var photos by mutableStateOf(PhotosState(loading = false))
    private var index by mutableStateOf<InitialIndexState>(InitialIndexState.Ready(0))
    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var grant = 0
    private var retry = 0
    private fun text(id: Int) = PolishFormats.text(compose.activity.getString(id))
    private fun row() = MediaItemEntity("demo", "demo", 1, "Pictures/Demo/demo.png", "demo.png", MediaType.IMAGE,
        "image/png", null, 10, modifiedAtMs = 20, takenAt = 1_792_281_600_000L)

    @After fun close() = runBlocking {
        compose.runOnUiThread { models.clear() }
        job.cancelAndJoin()
        database?.close()
        compose.activity.deleteDatabase(name)
        preferences?.let { check(!it.exists() || it.delete()) }
        Unit
    }
    private fun render(scale: Float = 1f) {
        compose.runOnUiThread { compose.activity.setContent {
            val device = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(device.density, scale), LocalKliszaAnimationsEnabled provides false) {
                KliszaTheme(mode) { Surface { GalleryShell(GalleryTab.PHOTOS, {}, {}, {},
                    photos = { PhotosTab(photos, canReadMedia = allowed, onGrantAccess = { grant++ }, onRetry = { retry++ },
                        indexing = index is InitialIndexState.Scanning) }, albums = {}, indexProgress = { PhotosIndexProgress(index) }) } }
            }
        } }
        compose.waitForIdle()
    }

    @Test fun emptyAndFailedIndexUseIconsWithAnActionOnlyForRetry() {
        render()
        compose.onNodeWithText(text(R.string.photos_empty)).assertIsDisplayed()
        val icon = compose.onNodeWithTag("photos_empty_icon").getUnclippedBoundsInRoot()
        assertEquals(96f, (icon.right - icon.left).value, .1f)
        compose.onNodeWithText(text(R.string.onboarding_grant)).assertDoesNotExist()
        compose.runOnIdle { photos = PhotosState(loading = false, failed = true) }
        compose.onNodeWithText(text(R.string.photos_read_failed)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_retry)).performClick()
        assertEquals(1, retry)
        compose.runOnIdle { photos = PhotosState(loading = false) }
        compose.onNodeWithText(text(R.string.photos_empty)).assertIsDisplayed()
    }
    @Test fun permissionStateTakesPriorityOverLoadingFailureAndStoredPhotos() {
        allowed = false
        render(scale = 2f)
        for (value in listOf(PhotosState(), PhotosState(loading = false, failed = true),
            PhotosState(listOf(GridMediaItem("demo", "demo", 1, "demo.png", "demo.png", MediaType.IMAGE, 10, 1, 20, null, null)), false))) {
            compose.runOnIdle { photos = value }
            compose.onNodeWithText(text(R.string.onboarding_media_description)).assertIsDisplayed()
            compose.onNodeWithTag("tile_demo").assertDoesNotExist()
            compose.onNodeWithText(text(R.string.onboarding_grant)).performClick()
        }
        assertEquals(3, grant)
    }
    @Test fun indexProgressSitsUnderTheBarAndHasKnownOrUnknownAccessibleProgress() {
        index = InitialIndexState.Scanning(50, 100)
        render(scale = 2f)
        val bar = compose.onNodeWithTag("gallery_bar").getUnclippedBoundsInRoot()
        val progress = compose.onNodeWithTag("photos_index_progress").getUnclippedBoundsInRoot()
        assertEquals(bar.bottom, progress.top)
        compose.onNodeWithTag("photos_index_progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(.5f, 0f..1f)))
        compose.onNodeWithText(text(R.string.photos_empty)).assertDoesNotExist()
        compose.runOnIdle { index = InitialIndexState.Scanning(75) }
        compose.onNodeWithTag("photos_index_progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate))
        compose.runOnIdle { index = InitialIndexState.Ready(0) }
        compose.onNodeWithTag("photos_index_progress").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.photos_empty)).assertIsDisplayed()
    }

    private fun renderApp(completed: Boolean = true): Pair<OnboardingViewModel, MutableStateFlow<InitialIndexState>> {
        val file = File(compose.activity.cacheDir, "photos-access-${UUID.randomUUID()}.preferences_pb")
        preferences = file
        val repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file })
        runBlocking { repository.update { it.copy(onboardingCompleted = completed) } }
        val changes = MutableStateFlow<InitialIndexState>(InitialIndexState.Scanning(0))
        val db = MediaIndex.open(compose.activity, name)
        database = db
        lateinit var onboarding: OnboardingViewModel
        compose.runOnUiThread {
            onboarding = OnboardingViewModel(repository, object : PermissionAccess {
                override fun snapshot() = MediaAccess(allowed, allowed)
                override fun open(target: AccessTarget) = false
            }, SavedStateHandle(), changes)
            val model = PhotosViewModel(db.media())
            val navigation = NavigationViewModel(SavedStateHandle())
            models.put("onboarding", onboarding); models.put("photos", model)
            models.put("navigation", navigation)
            compose.activity.setContent { KliszaTheme { KliszaApp(onboarding, { assertEquals(OnboardingStep.MEDIA, it); grant++ },
                navigation = navigation, photosViewModel = model) } }
        }
        compose.waitUntil(5000) { onboarding.state.value.settings != null }
        return onboarding to changes
    }

    @Test fun realRoomFlowFillsPhotosDuringScanningAndPermissionReturnRestoresTheGrid() {
        val (onboarding, changes) = renderApp()
        compose.onNodeWithTag("photos_index_progress").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.photos_empty)).assertDoesNotExist()
        runBlocking { database!!.media().putItems(listOf(row())) }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("tile_demo").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("photos_index_progress").assertIsDisplayed()
        compose.runOnIdle { changes.value = InitialIndexState.Ready(1); allowed = false; onboarding.refreshAccess() }
        compose.onNodeWithTag("tile_demo").assertDoesNotExist()
        compose.onNodeWithTag("photos_index_progress").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.onboarding_grant)).performClick()
        assertEquals(1, grant)
        compose.runOnIdle { allowed = true; onboarding.refreshAccess() }
        compose.onNodeWithTag("tile_demo").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_welcome)).assertDoesNotExist()
    }
    @Test fun firstStartStillUsesTheOnboardingSteps() {
        allowed = false
        renderApp(completed = false)
        compose.onNodeWithText(text(R.string.onboarding_welcome)).assertIsDisplayed()
        compose.onNodeWithTag("tab_PHOTOS").assertDoesNotExist()
    }
    @Test fun repeatedDenialOffersSettingsAndReportsAnUnavailableRoute() {
        allowed = false
        val (onboarding, _) = renderApp()
        compose.onNodeWithText(text(R.string.onboarding_grant)).performClick()
        assertEquals(1, grant)
        compose.runOnIdle { onboarding.runtimeResult() }
        compose.onNodeWithText(text(R.string.onboarding_grant)).performClick()
        assertEquals(1, grant)
        compose.onNodeWithText(text(R.string.photos_access_failed)).assertIsDisplayed()
        compose.runOnIdle { allowed = true; onboarding.refreshAccess() }
        compose.onNodeWithText(text(R.string.photos_access_failed)).assertDoesNotExist()
    }
    @Test fun bothThemesAtDoubleTextShowEmptyPermissionAndFailureWithoutClipping() {
        render(scale = 2f)
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (state in 0..2) {
            compose.runOnIdle { mode = theme; allowed = state != 1; photos = PhotosState(loading = false, failed = state == 2) }
            val label = text(when (state) { 0 -> R.string.photos_empty; 1 -> R.string.onboarding_media_description; else -> R.string.photos_read_failed })
            compose.onNodeWithText(label).assertIsDisplayed()
            if (state != 0) compose.onNodeWithText(text(if (state == 1) R.string.onboarding_grant else R.string.onboarding_retry)).assertIsDisplayed()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(compose.activity.getExternalFilesDir(null), "empty-c4-${theme.name}-$state.png").outputStream().use {
                check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        }
    }
}
