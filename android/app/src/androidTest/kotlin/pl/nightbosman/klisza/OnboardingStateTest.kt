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

    @Test fun appearanceWritesPreserveOtherPreferencesAndReopenInTheSameMode() = runBlocking {
        repository.update { it.copy(showHidden = true, miuiBatteryConfirmed = true) }
        val model = model()
        model.await { it.settings != null }
        ui { model.setThemeMode(ThemeMode.DARK) }
        model.await { !it.saving && it.settings?.themeMode == ThemeMode.DARK }
        ui { model.setDynamicColors(true) }
        model.await { !it.saving && it.settings?.dynamicColors == true }
        ui { model.setGridDensity(GridDensity.COLS_12) }
        model.await { !it.saving && it.settings?.gridDensity == GridDensity.COLS_12 }
        val reopened = model()
        val result = reopened.await { it.settings?.dynamicColors == true }.settings!!
        assertEquals(ThemeMode.DARK, result.themeMode)
        assertEquals(GridDensity.COLS_12, result.gridDensity)
        assertTrue(result.showHidden)
        assertTrue(result.miuiBatteryConfirmed)
    }

    @Test fun appearanceWriteFailureKeepsThePreviousThemeAndCanBeRetried() = runBlocking {
        var fail = true
        val values = kotlinx.coroutines.flow.MutableStateFlow(androidx.datastore.preferences.core.emptyPreferences())
        val store = object : androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
            override val data = values
            override suspend fun updateData(transform: suspend (androidx.datastore.preferences.core.Preferences) ->
                androidx.datastore.preferences.core.Preferences): androidx.datastore.preferences.core.Preferences {
                if (fail) throw java.io.IOException("Synthetic settings failure")
                return transform(values.value).also { values.value = it }
            }
        }
        lateinit var model: OnboardingViewModel
        ui { model = OnboardingViewModel(SettingsRepository(store), access, SavedStateHandle()); models.put("write-failure", model) }
        model.await { it.settings != null }
        ui { model.setThemeMode(ThemeMode.DARK) }
        model.await { !it.saving && it.problem == OnboardingProblem.WRITE_SETTINGS }
        assertEquals(ThemeMode.LIGHT, model.state.value.settings!!.themeMode)
        ui { model.setGridDensity(GridDensity.COLS_8) }
        model.await { !it.saving && it.problem == OnboardingProblem.WRITE_SETTINGS }
        assertEquals(GridDensity.COLS_4, model.state.value.settings!!.gridDensity)
        ui { model.setSort(MediaSort(SortField.NAME, SortDirection.ASCENDING)) }
        model.await { !it.saving && it.problem == OnboardingProblem.WRITE_SETTINGS }
        assertEquals(SortField.DATE, model.state.value.settings!!.sortField)
        assertEquals(SortDirection.DESCENDING, model.state.value.settings!!.sortDirection)
        assertTrue(model.state.value.sortWriteFailed)
        fail = false
        ui { model.setSort(MediaSort(SortField.NAME, SortDirection.ASCENDING)) }
        model.await { !it.saving && it.settings?.sortField == SortField.NAME }
        assertEquals(SortDirection.ASCENDING, model.state.value.settings!!.sortDirection)
        assertFalse(model.state.value.sortWriteFailed)
        ui { model.setThemeMode(ThemeMode.DARK) }
        model.await { !it.saving && it.settings?.themeMode == ThemeMode.DARK }
        assertNull(model.state.value.problem)
        ui { model.setGridDensity(GridDensity.COLS_8) }
        model.await { !it.saving && it.settings?.gridDensity == GridDensity.COLS_8 }
        assertNull(model.state.value.problem)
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
