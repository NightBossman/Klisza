package pl.nightbosman.klisza.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.cleaner.CleanerThreshold
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.model.*

enum class OnboardingProblem { READ_SETTINGS, WRITE_SETTINGS, OPEN_SETTINGS, ACCESS_DENIED }

data class OnboardingUiState(
    val settings: AppSettings? = null,
    val access: MediaAccess = MediaAccess(),
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val visible: Boolean = true,
    val reviewing: Boolean = false,
    val saving: Boolean = false,
    val problem: OnboardingProblem? = null,
    val index: InitialIndexState = InitialIndexState.Idle,
    val visibleCount: Int = 0,
    val sortWriteFailed: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModel(
    private val repository: SettingsRepository,
    private val permissions: PermissionAccess,
    private val saved: SavedStateHandle,
    initialIndex: Flow<InitialIndexState> = flowOf(InitialIndexState.Idle),
    private val retryIndex: suspend () -> Unit = {},
    visibleCount: Flow<Int> = flowOf(0),
    initialSettings: AppSettings? = null,
) : ViewModel() {
    private class PendingWrite(val transform: (AppSettings) -> AppSettings, val sortChange: Boolean, val success: () -> Unit)

    private val mutableState = MutableStateFlow(initialUiState(initialSettings))
    val state: StateFlow<OnboardingUiState> = mutableState.asStateFlow()
    private val mutableDisplaySettings = MutableStateFlow(initialSettings)
    // Reflects user edits on frame 0 before DataStore fsync finishes; reverts if persistence fails.
    val displaySettings: StateFlow<AppSettings?> = mutableDisplaySettings.asStateFlow()
    private var persistedSettings: AppSettings? = initialSettings
    private val pendingWrites = ArrayDeque<PendingWrite>()
    private val writeQueue = Channel<PendingWrite>(Channel.UNLIMITED)
    private var settingsJob: Job? = null

    init {
        readSettings()
        viewModelScope.launch {
            for (write in writeQueue) {
                try {
                    repository.update(write.transform)
                    pendingWrites.remove(write)
                    persistedSettings = persistedSettings?.let(write.transform)
                    recomputeDisplaySettings()
                    write.success()
                } catch (_: IOException) {
                    pendingWrites.remove(write)
                    recomputeDisplaySettings()
                    mutableState.update { it.copy(problem = OnboardingProblem.WRITE_SETTINGS, sortWriteFailed = write.sortChange) }
                } finally {
                    if (pendingWrites.isEmpty()) mutableState.update { it.copy(saving = false) }
                }
            }
        }
        viewModelScope.launch { initialIndex.collect { index -> mutableState.update { it.copy(index = index) } } }
        // Counting the whole index is only shown during onboarding; skip it on normal gallery launches.
        viewModelScope.launch {
            state.map { it.visible }.distinctUntilChanged()
                .flatMapLatest { active -> if (active) visibleCount else emptyFlow() }
                .collect { count -> mutableState.update { it.copy(visibleCount = count) } }
        }
    }

    private fun recomputeDisplaySettings() {
        val base = persistedSettings
        mutableDisplaySettings.value = if (base == null) null else pendingWrites.fold(base) { acc, item -> item.transform(acc) }
    }

    private fun initialUiState(initialSettings: AppSettings?): OnboardingUiState {
        val access = permissions.snapshot()
        val reviewing = saved["reviewing"] ?: false
        val savedStep = saved.get<String>("step")?.let { name -> OnboardingStep.entries.find { it.name == name } }
            ?: OnboardingStep.WELCOME
        val base = OnboardingUiState(settings = initialSettings, access = access, step = savedStep, reviewing = reviewing)
        val step = guardedStep(base, access, initialSettings)
        return base.copy(step = step, visible = initialSettings?.onboardingCompleted != true || reviewing || !access.canReadMedia)
    }

    fun retryIndex() {
        refreshAccess()
        if (state.value.access.canReadMedia) viewModelScope.launch { retryIndex.invoke() }
    }

    fun readSettings() {
        settingsJob?.cancel()
        mutableState.update { it.copy(problem = null) }
        settingsJob = viewModelScope.launch {
            repository.settings.catch { error ->
                if (error !is IOException) throw error
                persistedSettings = null
                pendingWrites.clear()
                mutableDisplaySettings.value = null
                mutableState.update { it.copy(settings = null, problem = OnboardingProblem.READ_SETTINGS) }
            }.collect { settings ->
                persistedSettings = settings
                recomputeDisplaySettings()
                mutableState.update { current ->
                    val step = guardedStep(current, current.access, settings)
                    saved["step"] = step.name
                    current.copy(settings = settings, step = step,
                        visible = !settings.onboardingCompleted || current.reviewing || !current.access.canReadMedia)
                }
            }
        }
    }

    fun refreshAccess() {
        val access = permissions.snapshot()
        val current = state.value
        val step = guardedStep(current, access, current.settings)
        saved["step"] = step.name
        mutableState.update { it.copy(access = access, step = step,
            visible = it.settings?.onboardingCompleted != true || it.reviewing || !access.canReadMedia) }
    }

    fun runtimeResult() {
        refreshAccess()
        val current = state.value
        val granted = current.settings?.let { current.access.satisfied(current.step, it) } == true
        mutableState.update { it.copy(problem = if (granted) null else OnboardingProblem.ACCESS_DENIED) }
    }

    fun next(skip: Boolean = false) {
        refreshAccess()
        val current = state.value
        if (current.settings == null || current.saving) return
        val next = Onboarding.next(current.step, current.access, skip)
        if (next != current.step) move(next)
    }

    fun back() {
        val current = state.value
        val steps = Onboarding.steps(current.access.miui)
        val previous = steps.getOrNull(steps.indexOf(current.step) - 1)
        if (previous != null) move(previous)
        else if (current.reviewing) closeReview()
    }

    fun review() {
        saved["reviewing"] = true
        mutableState.update { it.copy(reviewing = true, visible = true) }
        move(OnboardingStep.WELCOME)
    }

    fun closeReview() {
        refreshAccess()
        if (!state.value.access.canReadMedia) return
        saved["reviewing"] = false
        mutableState.update { it.copy(reviewing = false, visible = it.settings?.onboardingCompleted != true) }
    }

    fun finish() {
        refreshAccess()
        val current = state.value
        if (current.step != OnboardingStep.READY || !current.access.canReadMedia || current.saving ||
            current.index !is InitialIndexState.Ready) return
        writeSettings({ it.copy(onboardingCompleted = true) }) {
            saved["reviewing"] = false
            mutableState.update { it.copy(reviewing = false, visible = false) }
            move(OnboardingStep.WELCOME)
        }
    }

    fun confirmMiui(target: AccessTarget, confirmed: Boolean) = writeSettings({ settings ->
        when (target) {
            AccessTarget.MIUI_AUTOSTART -> settings.copy(miuiAutostartConfirmed = confirmed)
            AccessTarget.MIUI_BATTERY -> settings.copy(miuiBatteryConfirmed = confirmed)
            AccessTarget.MIUI_POPUPS -> settings.copy(miuiPopupsConfirmed = confirmed)
            else -> settings
        }
    })

    fun setThemeMode(mode: ThemeMode) = writeSettings({ it.copy(themeMode = mode) })

    fun setDynamicColors(enabled: Boolean) = writeSettings({ it.copy(dynamicColors = enabled) })

    fun setGridDensity(density: GridDensity) = writeSettings({ it.copy(gridDensity = density) })
    fun setAddToAlbumAction(action: AddToAlbumAction) = writeSettings({ it.copy(addToAlbumAction = action) })
    fun setDeleteWarningLevel(level: DeleteWarningLevel) = writeSettings({ it.copy(deleteWarningLevel = level) })
    fun setAlbumsDisplay(columns: Int, list: Boolean, sort: AlbumSort) =
        writeSettings({ it.copy(albumColumns = columns, albumList = list, albumSort = sort) })
    fun setSparseBadges(enabled: Boolean) = writeSettings({ it.copy(sparseBadges = enabled) })
    fun setSmallImageFilter(enabled: Boolean) = writeSettings({ it.copy(smallImageFilter = enabled) })
    fun setShowHidden(enabled: Boolean) = writeSettings({ it.copy(showHidden = enabled) })
    fun setIncludeHiddenInStats(enabled: Boolean) = writeSettings({ it.copy(includeHiddenInStats = enabled) })
    internal fun setCleanerThreshold(threshold: CleanerThreshold, value: Int) =
        writeSettings({ threshold.apply(it, value) })
    fun setSmallImageThreshold(pixels: Int) = writeSettings({ it.copy(smallImageThresholdPx = pixels) })
    fun setViewerChrome(chrome: ViewerChrome) = writeSettings({ it.copy(viewerChrome = chrome) })
    fun setVideoMuted(muted: Boolean) = writeSettings({ it.copy(videoMuted = muted) })
    fun setScreenshotSources(shown: Boolean) = writeSettings({ it.copy(screenshotSources = shown) })
    fun setSort(sort: MediaSort) = writeSettings({ it.copy(sortField = sort.field, sortDirection = sort.direction) }, sortChange = true)

    fun open(target: AccessTarget) {
        val opened = permissions.open(target)
        mutableState.update { it.copy(problem = if (opened) null else OnboardingProblem.OPEN_SETTINGS) }
    }

    private fun guardedStep(current: OnboardingUiState, access: MediaAccess, settings: AppSettings?): OnboardingStep {
        val needsMedia = (current.step != OnboardingStep.WELCOME && current.step != OnboardingStep.MEDIA) ||
            (settings?.onboardingCompleted == true && !current.reviewing)
        return if (!access.canReadMedia && needsMedia) OnboardingStep.MEDIA else current.step
    }

    private fun move(step: OnboardingStep) {
        saved["step"] = step.name
        mutableState.update { it.copy(step = step, problem = null) }
    }

    private fun writeSettings(transform: (AppSettings) -> AppSettings, sortChange: Boolean = false, success: () -> Unit = {}) {
        if (state.value.settings == null) return
        val write = PendingWrite(transform, sortChange, success)
        pendingWrites.addLast(write)
        recomputeDisplaySettings()
        mutableState.update { it.copy(saving = true, problem = null, sortWriteFailed = false) }
        writeQueue.trySend(write)
    }
}
