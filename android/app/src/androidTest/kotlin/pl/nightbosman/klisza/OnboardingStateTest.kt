package pl.nightbosman.klisza

import android.Manifest
import android.content.ActivityNotFoundException
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.onboarding.*

class OnboardingStateTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val file = File(context.cacheDir, "onboarding-${UUID.randomUUID()}.preferences_pb")
    private val job = SupervisorJob()
    private val repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file })
    private val models = ViewModelStore()
    private val access = object : PermissionAccess {
        var value = MediaAccess()
        override fun snapshot() = value
        override fun open(target: AccessTarget) = false
    }
    private fun ui(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun model(saved: SavedStateHandle = SavedStateHandle()): OnboardingViewModel {
        lateinit var result: OnboardingViewModel
        ui { result = OnboardingViewModel(repository, access, saved,
            kotlinx.coroutines.flow.flowOf(InitialIndexState.Ready(0))); models.put(UUID.randomUUID().toString(), result) }
        return result
    }
    private suspend fun OnboardingViewModel.await(predicate: (OnboardingUiState) -> Boolean) =
        withTimeout(10_000) { state.first(predicate) }

    @After fun close() = runBlocking {
        ui { models.clear() }
        job.cancelAndJoin()
        check(!file.exists() || file.delete())
    }

    @Test fun firstRunDenialPartialGrantAndCompletionSurviveRestoration() = runBlocking {
        val saved = SavedStateHandle()
        val model = model(saved)
        model.await { it.settings != null }
        ui { model.next(); model.next() }
        assertEquals(OnboardingStep.MEDIA, model.state.value.step)
        access.value = MediaAccess(images = true)
        ui { model.runtimeResult(); model.next() }
        assertEquals(OnboardingStep.MEDIA, model.state.value.step)
        assertEquals(OnboardingProblem.ACCESS_DENIED, model.state.value.problem)
        val restored = model(SavedStateHandle(mapOf("step" to saved.get<String>("step"))))
        restored.await { it.settings != null }
        assertEquals(OnboardingStep.MEDIA, restored.state.value.step)
        access.value = MediaAccess(true, true)
        ui { restored.refreshAccess(); restored.next(); restored.next(true); restored.next(true); restored.next(true) }
        assertEquals(OnboardingStep.CLAIM_FOLDERS, restored.state.value.step)
        ui { restored.next(true) }
        assertEquals(OnboardingStep.READY, restored.state.value.step)
        ui { restored.finish() }
        restored.await { !it.visible && !it.saving }
        assertTrue(repository.settings.first().onboardingCompleted)
        val restarted = model()
        restarted.await { it.settings?.onboardingCompleted == true }
        assertFalse(restarted.state.value.visible)
        ui { restarted.review() }
        assertTrue(restarted.state.value.visible)
        ui { restarted.next() }
        assertTrue(restarted.state.value.access.satisfied(OnboardingStep.MEDIA, restarted.state.value.settings!!))
        access.value = access.value.copy(videos = false)
        ui { restarted.closeReview(); restarted.refreshAccess() }
        assertTrue(restarted.state.value.visible)
        val revoked = model()
        revoked.await { it.settings != null }
        assertEquals(OnboardingStep.MEDIA, revoked.state.value.step)
    }

    @Test fun missingSettingsRouteIsVisibleAndDoesNotMarkStepSatisfied() = runBlocking {
        val model = model()
        model.await { it.settings != null }
        ui { model.open(AccessTarget.MIUI_AUTOSTART) }
        assertEquals(OnboardingProblem.OPEN_SETTINGS, model.state.value.problem)
        assertFalse(model.state.value.settings!!.miuiAutostartConfirmed)
    }

    @Test fun settingsIntentsAlwaysFallBackOnMissingOrForbiddenOemScreen() {
        val permissions = AndroidPermissionAccess(context)
        AccessTarget.entries.filter { it != AccessTarget.APP_DETAILS }.forEach { target ->
            val intents = permissions.intents(target)
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intents.last().action)
            assertEquals("package:${context.packageName}", intents.last().data.toString())
            listOf(false, true).forEach { forbidden ->
                var attempts = 0
                assertTrue(openWithFallback(intents) {
                    if (++attempts == 1) {
                        if (forbidden) throw SecurityException() else throw ActivityNotFoundException()
                    }
                })
                assertEquals(2, attempts)
            }
        }
        assertFalse(openWithFallback(permissions.intents(AccessTarget.APP_DETAILS)) { throw ActivityNotFoundException() })
        val requests = OnboardingStep.entries.flatMap { permissions.runtimeRequest(it).toList() }.toSet()
        assertFalse(requests.contains(Manifest.permission.POST_NOTIFICATIONS))
        assertFalse(requests.contains(Manifest.permission.CAMERA))
        assertTrue(requests.all { it in setOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.ACCESS_MEDIA_LOCATION, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) })
        assertEquals(listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO),
            runtimePermissionsFor(OnboardingStep.MEDIA, 33))
        assertEquals(listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED), runtimePermissionsFor(OnboardingStep.MEDIA, 34))
        listOf(33, 34, 37).forEach { sdk ->
            val all = OnboardingStep.entries.flatMap { runtimePermissionsFor(it, sdk) }
            assertFalse(all.contains(Manifest.permission.POST_NOTIFICATIONS))
            assertFalse(all.contains(Manifest.permission.CAMERA))
        }
    }
}
