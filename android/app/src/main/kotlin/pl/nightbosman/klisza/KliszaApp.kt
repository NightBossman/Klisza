package pl.nightbosman.klisza

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.core.model.OnboardingStep
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.albums.*
import pl.nightbosman.klisza.core.model.Onboarding
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.photos.*
import pl.nightbosman.klisza.core.media.ThumbnailLoader
import pl.nightbosman.klisza.core.files.WatermarkSource
import pl.nightbosman.klisza.core.model.MediaType
import androidx.compose.ui.platform.LocalContext
import pl.nightbosman.klisza.viewer.Viewer
import pl.nightbosman.klisza.viewer.ViewerOpening
import pl.nightbosman.klisza.viewer.markViewerFrame
import pl.nightbosman.klisza.watermark.WatermarkRequest
import pl.nightbosman.klisza.watermark.rememberWatermarkFlow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsLoading() { KliszaLoadingIndicator(Modifier.size(48.dp)) }

@Composable
fun KliszaApp(viewModel: OnboardingViewModel, onGrant: (OnboardingStep) -> Unit,
    foldersViewModel: ClaimFoldersViewModel? = null, onVisibleItems: (List<String>) -> Unit = {},
    navigation: NavigationViewModel = composeViewModel { NavigationViewModel(createSavedStateHandle()) },
    photosViewModel: PhotosViewModel? = null, thumbnails: ThumbnailLoader? = null,
    systemBars: @Composable (ViewerChrome?) -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberKliszaHaptics()
    val screens = rememberSaveableStateHolder()
    val destination by navigation.state.collectAsStateWithLifecycle()
    val photosState = photosViewModel?.state?.collectAsStateWithLifecycle()?.value ?: PhotosState(loading = false)
    val viewer = destination.viewer.takeIf { state.settings?.onboardingCompleted == true &&
        !state.reviewing && state.access.canReadMedia }
    val viewerAnchor = remember { GridViewerAnchor() }
    var viewerOpening by remember { mutableStateOf<ViewerOpening?>(null) }
    systemBars(viewer?.chrome)
    var gridPlaced by remember { mutableStateOf(false) }
    ReportDrawnWhen {
        state.settings != null && (state.settings?.onboardingCompleted != true ||
            !state.access.canReadMedia || photosState.failed || gridPlaced ||
            (!photosState.loading && photosState.items.isEmpty() && state.index is pl.nightbosman.klisza.core.model.InitialIndexState.Ready))
    }
    val selectionSummary = remember(photosState.items, destination.selected) {
        SelectionSummary.from(photosState.items, destination.selected).takeIf { it.count > 0 }
    }
    LaunchedEffect(state.access.canReadMedia) {
        if (!state.access.canReadMedia) {
            if (navigation.state.value.viewer != null) navigation.back()
            navigation.select(emptySet())
        }
    }
    LaunchedEffect(destination.viewer != null) { if (destination.viewer == null) viewerOpening = null }
    LaunchedEffect(viewer?.mediaId, photosState) {
        if (viewer != null && !photosState.loading && photosState.items.none { it.mediaId == viewer.mediaId }) navigation.back()
    }
    val foldersState = foldersViewModel?.state?.collectAsStateWithLifecycle()?.value ?: ClaimFoldersState()
    fun closeFolders() { foldersViewModel?.clearSelection(); navigation.back() }
    Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        when {
            state.settings == null -> Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.problem != null) {
                    Text(stringResource(problemText(state.problem!!)), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(24.dp))
                    OnboardingButton(viewModel::readSettings) { Text(stringResource(R.string.onboarding_retry)) }
                } else SettingsLoading()
            }
            state.visible && (state.settings?.onboardingCompleted != true || state.reviewing) -> {
                BackHandler(enabled = state.step != OnboardingStep.WELCOME || state.reviewing) {
                    if (!foldersState.saving) viewModel.back()
                }
                if (state.step == OnboardingStep.CLAIM_FOLDERS) {
                    val steps = Onboarding.steps(state.access.miui)
                    ClaimFoldersScreen(foldersState, state.index, { foldersViewModel?.toggle(it) },
                        { foldersViewModel?.claim { haptics.play(KliszaHaptic.CONFIRM); viewModel.next() } }, { foldersViewModel?.unclaim(it) },
                        { viewModel.next() }, { foldersViewModel?.clearSelection(); viewModel.next(true) },
                        viewModel::back, { foldersViewModel?.reload(); viewModel.retryIndex() }, onboarding = true,
                        steps = steps.size, onVisibleItems = onVisibleItems)
                } else OnboardingScreen(state, viewModel::next, viewModel::back, onGrant, viewModel::open,
                    viewModel::confirmMiui, viewModel::finish, viewModel::retryIndex)
            }
            destination.screen == GalleryScreen.CLAIM_FOLDERS -> {
                BackHandler { if (!foldersState.saving) closeFolders() }
                ClaimFoldersScreen(foldersState, state.index, { foldersViewModel?.toggle(it) },
                    { foldersViewModel?.claim { haptics.play(KliszaHaptic.CONFIRM); closeFolders() } }, { foldersViewModel?.unclaim(it) },
                    { closeFolders() }, { closeFolders() }, { closeFolders() },
                    { foldersViewModel?.reload(); viewModel.retryIndex() }, onVisibleItems = onVisibleItems)
            }
            destination.screen == GalleryScreen.SETTINGS -> {
                BackHandler { navigation.back() }
                SettingsScreen(state.settings!!, state.saving, state.problem == OnboardingProblem.WRITE_SETTINGS,
                    { navigation.back() }, viewModel::setThemeMode, viewModel::setDynamicColors,
                    { foldersViewModel?.clearSelection(); navigation.open(GalleryScreen.CLAIM_FOLDERS) }, viewModel::review,
                    onGridDensity = viewModel::setGridDensity, onSparseBadges = viewModel::setSparseBadges,
                    onSort = viewModel::setSort, onViewerChrome = viewModel::setViewerChrome)
            }
            destination.screen == GalleryScreen.CIEMNIA -> {
                BackHandler { navigation.back() }
                UnpairedCiemniaScreen { navigation.back() }
            }
            else -> Box(Modifier.fillMaxSize()) {
                val notice = remember { SnackbarHostState() }
                val toggleFavorites = rememberToggleFavorites(photosViewModel, notice)
                val openWatermark = rememberWatermarkFlow(notice)
                val context = LocalContext.current
                BackHandler(enabled = viewer == null && destination.handlesBack) { navigation.back() }
                Box(if (viewer == null) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }) {
                    screens.SaveableStateProvider("gallery") {
                        GalleryShell(destination.tab, navigation::selectTab,
                            { navigation.open(GalleryScreen.SETTINGS) }, { navigation.open(GalleryScreen.CIEMNIA) },
                            photos = { PhotosTab(photosState, active = viewer == null && destination.tab == GalleryTab.PHOTOS,
                                loadThumbnail = { thumbnails?.load(it) }, onVisibleItems = onVisibleItems,
                                onRetry = { photosViewModel?.retry() }, density = state.settings!!.gridDensity,
                                densityEnabled = !state.saving, onDensityChange = viewModel::setGridDensity,
                                densityWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && !state.sortWriteFailed,
                                sortWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && state.sortWriteFailed,
                                canReadMedia = state.access.canReadMedia,
                                onGrantAccess = {
                                    if (state.problem == OnboardingProblem.ACCESS_DENIED) viewModel.open(AccessTarget.APP_DETAILS)
                                    else onGrant(OnboardingStep.MEDIA)
                                }, indexing = state.index is pl.nightbosman.klisza.core.model.InitialIndexState.Scanning,
                                accessActionFailed = state.problem == OnboardingProblem.OPEN_SETTINGS,
                                sparseBadges = state.settings!!.sparseBadges, selected = destination.selected,
                                onSelection = navigation::select, onGridPlaced = { gridPlaced = true }, viewerAnchor = viewerAnchor,
                                onOpen = if (viewer != null) null else { item, preview ->
                                    if (BenchmarkMediaSetup.isolated) markViewerFrame("ViewerOpenInput")
                                    viewerOpening = ViewerOpening(item.mediaId, preview, viewerAnchor.tile(item.mediaId))
                                    navigation.openViewer(item.mediaId, state.settings!!.viewerChrome)
                                }) },
                            albums = { AlbumsTab { navigation.open(GalleryScreen.SETTINGS) } },
                            indexProgress = { if (state.access.canReadMedia) PhotosIndexProgress(state.index) },
                            selection = selectionSummary, onClearSelection = { navigation.select(emptySet()) },
                            sort = photosState.sort, onSort = if (state.saving) null else viewModel::setSort,
                            selectionActions = {
                                if (selectionSummary != null && toggleFavorites != null && state.access.canReadMedia) {
                                    key(destination.selected) {
                                        SelectionActionBar(selectionSummary, { toggleFavorites(destination.selected) }) {
                                            val selected = photosState.items.filter { it.mediaId in destination.selected }
                                            val images = selected.filter { it.mediaType == MediaType.IMAGE && it.mediaStoreId != null }
                                            openWatermark(WatermarkRequest(
                                                images.map { WatermarkSource(BenchmarkMediaSetup.thumbnailUri(context, it), it.takenAt) },
                                                selected.count { it.mediaType == MediaType.VIDEO },
                                            ))
                                        }
                                    }
                                }
                            }, notice = notice.takeIf { viewer == null })
                    }
                }
                if (viewer != null) Viewer(photosState.items, viewer, viewerOpening, viewerAnchor::tile,
                    { navigation.back() }, navigation::viewMedia, navigation::toggleViewerChrome,
                    observeMetadata = photosViewModel?.let { it::viewerMetadata },
                    observeDetails = photosViewModel?.let { it::viewerDetails },
                    videoMuted = state.settings!!.videoMuted, onVideoMuted = viewModel::setVideoMuted.takeUnless { state.saving },
                    loadVideoPosition = photosViewModel?.let { it::videoPosition },
                    saveVideoPosition = photosViewModel?.let { it::saveVideoPosition },
                    onToggleFavorite = toggleFavorites?.let { toggle -> { toggle(setOf(it)) } }, notice = notice,
                    onWatermark = { item, uri -> openWatermark(WatermarkRequest(listOf(WatermarkSource(uri, item.takenAt)))) })
            }
        }
    }
}

@Composable
internal fun rememberToggleFavorites(photos: PhotosViewModel?, notice: SnackbarHostState): ((Set<String>) -> Unit)? {
    val haptics = rememberKliszaHaptics()
    val scope = rememberCoroutineScope()
    val failure = stringResource(R.string.favorite_write_failed)
    return photos?.let {
        { mediaIds ->
            photos.toggleFavorites(mediaIds) { added ->
                haptics.play(when (added) {
                    true -> KliszaHaptic.FAVORITE_ON
                    false -> KliszaHaptic.FAVORITE_OFF
                    null -> KliszaHaptic.REJECT
                })
                if (added == null) scope.launch { notice.showSnackbar(failure) }
            }
        }
    }
}
