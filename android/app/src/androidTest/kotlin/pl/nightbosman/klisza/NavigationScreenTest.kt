package pl.nightbosman.klisza

import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.photos.PhotosTab
import pl.nightbosman.klisza.onboarding.*

class NavigationScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val job = SupervisorJob()
    private val models = ViewModelStore()
    private var file: File? = null
    private val navigation = NavigationViewModel(SavedStateHandle())
    private fun text(id: Int) = PolishFormats.text(compose.activity.getString(id))
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @After fun close() = runBlocking {
        compose.runOnUiThread { models.clear() }
        job.cancelAndJoin()
        file?.let { check(!it.exists() || it.delete()) }
        Unit
    }

    private fun renderApp(onSystemBack: () -> Unit = {}) {
        val preferences = File(compose.activity.cacheDir, "navigation-${UUID.randomUUID()}.preferences_pb")
        file = preferences
        val repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { preferences })
        runBlocking { repository.update { it.copy(onboardingCompleted = true) } }
        lateinit var onboarding: OnboardingViewModel
        compose.runOnUiThread {
            onboarding = OnboardingViewModel(repository, object : PermissionAccess {
                override fun snapshot() = MediaAccess(true, true)
                override fun open(target: AccessTarget) = false
            }, SavedStateHandle(), flowOf(InitialIndexState.Ready(0)))
            models.put("onboarding", onboarding)
            compose.activity.onBackPressedDispatcher.addCallback(compose.activity, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = onSystemBack()
            })
            compose.activity.setContent { KliszaTheme { KliszaApp(onboarding, {}, navigation = navigation) } }
        }
        compose.waitUntil(10_000) { !onboarding.state.value.visible }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
    }

    private fun renderShell(scale: Float = 1f, theme: ThemeMode = ThemeMode.LIGHT, animations: Boolean = true,
        longContent: Boolean = false) {
        compose.runOnUiThread {
            compose.activity.setContent {
                val state by navigation.state.collectAsState()
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    KliszaTheme(theme) {
                        CompositionLocalProvider(LocalKliszaAnimationsEnabled provides animations) {
                            Surface { GalleryShell(state.tab, navigation::selectTab, {}, {}, photos = {
                                if (longContent) LazyColumn(Modifier.fillMaxSize().testTag("scroll_photos")) {
                                    items(100) { Text(compose.activity.getString(R.string.onboarding_index_ready, "$it"),
                                        Modifier.fillMaxWidth().padding(KliszaSpacing.section)) }
                                } else PhotosTab()
                            }, albums = { AlbumsTab {} }) }
                        }
                    }
                }
            }
        }
    }

    @Test fun tapsSwipesAndBackShareOneTabAndPhotosDelegateBackToTheSystem() {
        var systemBack = 0
        renderApp { systemBack++ }
        compose.onNodeWithTag("tab_ALBUMS").performClick().assertIsSelected()
        compose.onNodeWithTag("gallery_pages").performTouchInput { swipeRight() }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
        compose.onNodeWithTag("gallery_pages").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
        back()
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
        compose.runOnIdle { assertEquals(0, systemBack) }
        back()
        compose.runOnIdle { assertEquals(1, systemBack) }
    }

    @Test fun menuAndSettingsKeepAlbumsAndDoNotExposeUnimplementedActions() {
        renderApp()
        compose.onNodeWithTag("tab_ALBUMS").performClick()
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNode(isPopup()).assertExists()
        compose.onAllNodesWithText(text(R.string.settings_title)).onLast().performClick()
        compose.onNodeWithText(text(R.string.settings_appearance)).assertExists()
        back()
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNode(isPopup()).assertExists()
        back()
        compose.waitUntil(5_000) { compose.onAllNodes(isPopup()).fetchSemanticsNodes().isEmpty() }
        compose.onNode(isPopup()).assertDoesNotExist()
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
    }

    @Test fun unpairedCiemniaHasAnAccessibleStateAndReturnsToTheOriginatingTab() {
        renderApp()
        compose.onNodeWithTag("tab_ALBUMS").performClick()
        compose.onNodeWithContentDescription(text(R.string.ciemnia_unpaired_status)).performClick()
        compose.onNodeWithText(text(R.string.ciemnia_unpaired_description)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_back)).performClick()
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
    }

    @Test fun verticalScrollMovesTheBarDirectlyAndTheOppositeDirectionRevealsIt() {
        renderShell(longContent = true)
        val initial = compose.onNodeWithTag("gallery_bar").fetchSemanticsNode().boundsInRoot.height
        val density = compose.activity.resources.displayMetrics.density
        assertEquals(64f * density, initial, 2f)
        compose.onNodeWithTag("scroll_photos").performTouchInput { swipeUp() }
        val hidden = compose.onNodeWithTag("gallery_bar").fetchSemanticsNode().boundsInRoot.height
        assertEquals(0f, hidden, 1f)
        compose.onNodeWithTag("scroll_photos").performTouchInput { swipeDown() }
        assertTrue(compose.onNodeWithTag("gallery_bar").fetchSemanticsNode().boundsInRoot.height > 0f)
    }

    @Test fun tabsRemainUsableWithoutAnimations() {
        renderShell(animations = false)
        compose.onNodeWithTag("tab_ALBUMS").performClick().assertIsSelected()
        compose.onNodeWithTag("gallery_pages").performTouchInput { swipeRight() }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
    }

    @Test fun bothThemesAndDoubleTextKeepLabelsAndTargetsVisible() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            for (scale in listOf(1f, 2f)) {
                renderShell(scale, theme)
                compose.onNodeWithText(text(R.string.photos_title)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.albums_title)).assertIsDisplayed()
                for (node in listOf(compose.onNodeWithTag("tab_PHOTOS"), compose.onNodeWithTag("tab_ALBUMS"),
                    compose.onNodeWithContentDescription(text(R.string.ciemnia_unpaired_status)),
                    compose.onNodeWithContentDescription(text(R.string.gallery_menu)))) {
                    val bounds = node.getUnclippedBoundsInRoot()
                    assertTrue((bounds.right - bounds.left).value >= 48f)
                    assertTrue((bounds.bottom - bounds.top).value >= 48f)
                }
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                File(compose.activity.getExternalFilesDir(null), "navigation-c2-${theme.name}-$scale.png").outputStream().use {
                    check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        }
    }
}
