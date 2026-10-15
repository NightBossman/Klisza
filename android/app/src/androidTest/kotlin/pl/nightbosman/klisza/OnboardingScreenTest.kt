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
        val repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file })
        val permissions = object : PermissionAccess {
            override fun snapshot() = MediaAccess(true, true)
            override fun open(target: AccessTarget) = false
        }
        lateinit var model: OnboardingViewModel
        try {
            compose.runOnUiThread { model = OnboardingViewModel(repository, permissions, SavedStateHandle(),
                kotlinx.coroutines.flow.flowOf(InitialIndexState.Ready(0))); models.put("test", model) }
            render { KliszaApp(model, {}) }
            compose.waitUntil(10_000) { model.state.value.settings != null }
            repeat(2) { compose.onNodeWithText(text(R.string.onboarding_next)).performClick() }
            repeat(3) { compose.onNodeWithText(text(R.string.onboarding_skip)).performClick() }
            compose.onNodeWithText(text(R.string.onboarding_photos)).performClick()
            compose.waitUntil(10_000) { !model.state.value.visible }
            compose.onNodeWithText(text(R.string.photos_title)).assertExists()
            compose.onNodeWithText(text(R.string.settings_title)).performClick()
            compose.onNodeWithText(text(R.string.settings_system)).assertExists()
            compose.onNodeWithText(text(R.string.settings_check_access)).performClick()
            compose.onNodeWithText(text(R.string.onboarding_welcome)).assertExists()
            compose.onNodeWithText(text(R.string.onboarding_next)).performClick()
            compose.onNodeWithText(text(R.string.onboarding_satisfied)).assertExists()
        } finally {
            compose.runOnUiThread { models.clear() }
            runBlocking { job.cancelAndJoin() }
            check(!file.exists() || file.delete())
        }
    }
}
