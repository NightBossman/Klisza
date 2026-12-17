package pl.nightbosman.klisza

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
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
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.GridDensity
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.OnboardingStep
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.albums.*
import pl.nightbosman.klisza.ciemnia.*
import pl.nightbosman.klisza.core.model.Onboarding
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.Image
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Lock
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.photos.*
import pl.nightbosman.klisza.stats.StatsRepository
import pl.nightbosman.klisza.stats.StatsRoute
import pl.nightbosman.klisza.cleaner.Cleaner
import pl.nightbosman.klisza.cleaner.CleanerRoute
import pl.nightbosman.klisza.core.media.ThumbnailLoader
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.files.WatermarkSource
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.MediaSort
import pl.nightbosman.klisza.core.model.SortField
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import androidx.compose.ui.platform.LocalContext
import pl.nightbosman.klisza.viewer.Viewer
import pl.nightbosman.klisza.viewer.ViewerOpening
import pl.nightbosman.klisza.viewer.launchMultiShareAsync
import pl.nightbosman.klisza.viewer.markViewerFrame
import pl.nightbosman.klisza.watermark.WatermarkRequest
import pl.nightbosman.klisza.watermark.rememberWatermarkFlow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsLoading() { KliszaLoadingIndicator(Modifier.size(48.dp)) }

internal class LazyAppDependencies(
    val folders: Lazy<ClaimFoldersViewModel>,
    val albums: Lazy<AlbumsViewModel>,
    val albumTransfers: Lazy<AlbumTransfers>,
    val cacheSuggestions: Lazy<CacheFolderSuggestions>,
    val trashMaintenance: Lazy<TrashMaintenance>,
    val stats: Lazy<StatsRepository>,
    val cleaner: Lazy<Cleaner>,
    val ciemnia: Lazy<CiemniaViewModel>?,
    val settled: Boolean,
    val onFirstGridPlaced: () -> Unit,
)

private fun <T> Lazy<T>.resolveWhen(needed: Boolean): T? = if (needed || isInitialized()) value else null

private sealed interface AppOverlay {
    val isPrivate: Boolean get() = false
    data object Ciemnia : AppOverlay
    data object ClaimFolders : AppOverlay
    data object Settings : AppOverlay
    data object HiddenFolders : AppOverlay
    data object Stats : AppOverlay
    data object Cleaner : AppOverlay
    data class Archive(val albumId: String) : AppOverlay
    data class Trash(val privateTrash: Boolean) : AppOverlay {
        override val isPrivate: Boolean get() = privateTrash
    }
    data class Album(val albumId: String?, val collection: Collection?) : AppOverlay {
        override val isPrivate: Boolean get() = collection == Collection.PRIVATE
    }
}

@Composable
internal fun KliszaApp(viewModel: OnboardingViewModel, onGrant: (OnboardingStep) -> Unit,
    foldersViewModel: ClaimFoldersViewModel? = null, onVisibleItems: (List<String>) -> Unit = {},
    navigation: NavigationViewModel = composeViewModel { NavigationViewModel(createSavedStateHandle()) },
    photosViewModel: PhotosViewModel? = null, thumbnails: ThumbnailLoader? = null, albumsViewModel: AlbumsViewModel? = null,
    albumTransfers: AlbumTransfers? = null,
    cacheSuggestions: CacheFolderSuggestions? = null,
    privateAccess: PrivateAlbumAccess? = null,
    trashMaintenance: TrashMaintenance? = null,
    stats: StatsRepository? = null,
    cleaner: Cleaner? = null,
    ciemnia: CiemniaViewModel? = null,
    restoreTrashRequested: Boolean = false, consumeTrashRestore: () -> Unit = {},
    followSystemBars: Boolean = false,
    lazyDeps: LazyAppDependencies? = null,
    systemBars: @Composable (ViewerChrome?) -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val displaySettings by viewModel.displaySettings.collectAsStateWithLifecycle()
    val activeSettings = displaySettings ?: state.settings
    val haptics = rememberKliszaHaptics()
    val screens = rememberSaveableStateHolder()
    val destination by navigation.state.collectAsStateWithLifecycle()
    val settled = lazyDeps?.settled == true
    val inPrivate = destination.collection == Collection.PRIVATE
    val openCiemnia = {
        if (inPrivate) privateAccess?.lock()
        navigation.open(GalleryScreen.CIEMNIA)
    }
    val privateThumbnails = if (inPrivate) privateAccess?.session?.collectAsState()?.value else null
    val privateLocked = inPrivate && privateThumbnails == null
    val viewer = destination.viewer.takeIf { !privateLocked && activeSettings?.onboardingCompleted == true &&
        !state.reviewing && state.access.canReadMedia }
    val resolvedCiemnia = ciemnia ?: lazyDeps?.ciemnia?.resolveWhen(settled ||
        destination.screen == GalleryScreen.CIEMNIA || destination.screen == GalleryScreen.SETTINGS ||
        destination.screen == GalleryScreen.ARCHIVE || viewer != null || destination.selected.isNotEmpty())
    val ciemniaFallback = remember(lazyDeps) { CiemniaIndicator(showNew = lazyDeps?.ciemnia == null) }
    val requestTransferNotifications = if (resolvedCiemnia?.canSendInBackground == true) rememberTransferNotificationPermission() else null
    val resolvedAlbums = albumsViewModel ?: lazyDeps?.albums?.resolveWhen(settled ||
        destination.tab == GalleryTab.ALBUMS || destination.inAlbum ||
        destination.screen == GalleryScreen.HIDDEN_FOLDERS || destination.screen == GalleryScreen.ARCHIVE ||
        viewer != null || destination.selected.isNotEmpty())
    val resolvedAlbumTransfers = albumTransfers ?: lazyDeps?.albumTransfers?.resolveWhen(settled ||
        destination.collection == Collection.TRASH || destination.screen == GalleryScreen.CLEANER ||
        destination.screen == GalleryScreen.ARCHIVE || destination.inAlbum ||
        viewer != null || destination.selected.isNotEmpty())
    val resolvedCacheSuggestions = cacheSuggestions ?: lazyDeps?.cacheSuggestions?.resolveWhen(settled)
    val resolvedStats = stats ?: lazyDeps?.stats?.resolveWhen(destination.screen == GalleryScreen.STATS)
    val resolvedCleaner = cleaner ?: lazyDeps?.cleaner?.resolveWhen(destination.screen == GalleryScreen.CLEANER)
    val hasStats = stats != null || lazyDeps != null
    val hasCleaner = cleaner != null || lazyDeps != null
    val hasAlbums = resolvedAlbums != null || lazyDeps != null
    if (inPrivate) {
        DisposableEffect(privateAccess) {
            onDispose {
                privateAccess?.lock()
                navigation.clearPrivateSelection()
            }
        }
        LaunchedEffect(privateLocked, state.access.canReadMedia, state.reviewing) {
            if (!state.access.canReadMedia || state.reviewing) privateAccess?.lock()
            if (privateLocked) navigation.clearPrivateSelection()
        }
    }
    val photosState = photosViewModel?.state?.collectAsStateWithLifecycle()?.value ?: PhotosState(loading = false)
    val albumContent = key(destination.albumId, destination.collection, destination.screenshotSource, destination.includeHiddenAlbum) {
        val canLoad = activeSettings?.onboardingCompleted == true && state.access.canReadMedia
        val flow = remember(resolvedAlbums, canLoad, privateLocked, state.access.allFiles) {
            when {
                !canLoad || resolvedAlbums == null -> null
                destination.albumId != null && destination.includeHiddenAlbum ->
                    resolvedAlbums.albumIncludingHidden(requireNotNull(destination.albumId), state.access.allFiles)
                destination.albumId != null -> resolvedAlbums.album(requireNotNull(destination.albumId))
                inPrivate && !privateLocked -> resolvedAlbums.privateAlbum()
                destination.collection in listOf(Collection.FAVORITES, Collection.VIDEOS, Collection.SCREENSHOTS) ->
                    resolvedAlbums.collection(requireNotNull(destination.collection), destination.screenshotSource)
                else -> null
            }
        }
        val initial = (flow as? SharedFlow<AlbumContent>)?.replayCache?.lastOrNull() ?: AlbumContent()
        flow?.collectAsStateWithLifecycle(initialValue = initial)?.value ?: AlbumContent(PhotosState(loading = false))
    }
    val photosGrid = if (destination.statsTimeline && photosState.sort.field != SortField.DATE &&
        !photosState.loading && !photosState.failed) {
        val density = activeSettings?.gridDensity ?: GridDensity.COLS_4
        val chronological by produceState(PhotosState(), photosState, density) {
            value = withContext(Dispatchers.Default) {
                val sort = MediaSort()
                val ordered = sort.sorted(photosState.items)
                PhotosState(ordered, loading = false, sort = sort,
                    layout = buildGridLayout(ordered, sort, density, ZoneId.systemDefault()))
            }
        }
        chronological
    } else photosState
    val currentGrid = if (destination.inAlbum) albumContent.grid else photosGrid
    val screenshotSources = if (destination.collection == Collection.SCREENSHOTS)
        resolvedAlbums?.screenshotSources?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    else emptyList()
    val viewerAnchor = remember(privateThumbnails) { GridViewerAnchor() }
    var viewerOpening by remember(privateThumbnails) { mutableStateOf<ViewerOpening?>(null) }
    systemBars(viewer?.chrome)
    var gridPlaced by remember { mutableStateOf(false) }
    ReportDrawnWhen {
        activeSettings != null && (!activeSettings.onboardingCompleted ||
            !state.access.canReadMedia || currentGrid.failed || gridPlaced ||
            (!currentGrid.loading && currentGrid.items.isEmpty() && state.index is pl.nightbosman.klisza.core.model.InitialIndexState.Ready))
    }
    val gridReady = gridPlaced || (activeSettings?.onboardingCompleted == true && state.access.canReadMedia &&
        (currentGrid.failed || (!currentGrid.loading && currentGrid.items.isEmpty())))
    LaunchedEffect(gridReady, lazyDeps != null) {
        if (gridReady && lazyDeps != null) {
            // Release deferred startup work after the initial gallery frames commit.
            withFrameNanos { }
            withFrameNanos { }
            lazyDeps.onFirstGridPlaced()
        }
    }
    val selectionSummary = remember(currentGrid.items, currentGrid.layout, destination.selected) {
        SelectionSummary.from(currentGrid.items, destination.selected, currentGrid.layout?.positions)
            .takeIf { it.count > 0 }
    }
    LaunchedEffect(state.access.canReadMedia) {
        if (!state.access.canReadMedia) {
            if (navigation.state.value.viewer != null) navigation.back()
            navigation.select(emptySet())
        }
    }
    LaunchedEffect(destination.viewer != null) { if (destination.viewer == null) viewerOpening = null }
    var viewerSeen by remember(destination.viewer != null, destination.albumId, destination.collection, destination.screenshotSource) {
        mutableStateOf(false)
    }
    var lastViewerIndex by remember(destination.viewer != null, destination.albumId, destination.collection, destination.screenshotSource) {
        mutableIntStateOf(-1)
    }
    LaunchedEffect(viewer?.mediaId, currentGrid, destination.screen) {
        if (viewer != null && destination.screen == GalleryScreen.GALLERY && !currentGrid.loading) {
            val index = currentGrid.layout?.positions?.get(viewer.mediaId)
                ?: currentGrid.items.indexOfFirst { it.mediaId == viewer.mediaId }
            if (index >= 0) {
                viewerSeen = true
                lastViewerIndex = index
            } else if (!currentGrid.partial) {
                val nextIndex = nextViewerIndexAfterRemoval(viewerSeen, lastViewerIndex, currentGrid.items.size)
                if (nextIndex >= 0) {
                    lastViewerIndex = nextIndex
                    navigation.viewMedia(currentGrid.items[nextIndex].mediaId)
                } else navigation.back()
            }
        }
    }
    LaunchedEffect(destination.inAlbum, currentGrid, selectionSummary == null) {
        if (destination.screen == GalleryScreen.GALLERY && destination.inAlbum && !privateLocked &&
            !currentGrid.loading && !currentGrid.failed && selectionSummary == null &&
            navigation.state.value.selected.isNotEmpty()) navigation.select(emptySet())
    }
    val foldersNeeded = destination.screen == GalleryScreen.CLAIM_FOLDERS ||
        (state.visible && (activeSettings?.onboardingCompleted != true || state.reviewing) &&
            state.step == OnboardingStep.CLAIM_FOLDERS)
    val resolvedFolders = foldersViewModel ?: lazyDeps?.folders?.resolveWhen(foldersNeeded)
    val foldersState = if (foldersNeeded) resolvedFolders?.state?.collectAsStateWithLifecycle()?.value ?: ClaimFoldersState()
        else ClaimFoldersState()
    fun closeFolders() { resolvedFolders?.clearSelection(); navigation.back() }
    val appPeekThumbnail = remember(thumbnails, privateThumbnails) {
        { request: ThumbnailRequest ->
            val loader = if (request.uri.startsWith("file:") && android.net.Uri.parse(request.uri).path.orEmpty()
                    .contains("/$PRIVATE_ALBUM_PATH")) privateThumbnails
            else thumbnails
            loader?.peekBest(request)
        }
    }
    val photosCalendar = rememberPhotosCalendar(true)
    CompositionLocalProvider(LocalThumbnailPeek provides appPeekThumbnail, LocalPhotosCalendar provides photosCalendar) {
    Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        when {
            activeSettings == null -> Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.problem != null) {
                    Text(stringResource(problemText(state.problem!!)), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(24.dp))
                    OnboardingButton(viewModel::readSettings) { Text(stringResource(R.string.onboarding_retry)) }
                } else SettingsLoading()
            }
            state.visible && (!activeSettings.onboardingCompleted || state.reviewing) -> {
                if (destination.screen == GalleryScreen.CIEMNIA) {
                    CiemniaRoute(resolvedCiemnia, { navigation.back() },
                        loadThumbnail = { thumbnails?.load(it) }, onReveal = navigation::revealInGrid)
                } else {
                    BackHandler(enabled = state.step != OnboardingStep.WELCOME || state.reviewing) {
                        if (!foldersState.saving) viewModel.back()
                    }
                    KliszaSectionTransition(state.step, Modifier.fillMaxSize()) { step ->
                        if (step == OnboardingStep.CLAIM_FOLDERS) {
                            val steps = Onboarding.steps(state.access.miui)
                            ClaimFoldersScreen(foldersState, state.index, { resolvedFolders?.toggle(it) },
                                { resolvedFolders?.claim { haptics.play(KliszaHaptic.CONFIRM); viewModel.next() } },
                                { resolvedFolders?.unclaim(it) },
                                { viewModel.next() }, { resolvedFolders?.clearSelection(); viewModel.next(true) },
                                viewModel::back, { resolvedFolders?.reload(); viewModel.retryIndex() }, onboarding = true,
                                steps = steps.size, onVisibleItems = onVisibleItems)
                        } else OnboardingScreen(state, viewModel::next, viewModel::back, onGrant, viewModel::open,
                            viewModel::confirmMiui, viewModel::finish, viewModel::retryIndex)
                    }
                }
            }
            else -> Box(Modifier.fillMaxSize()) {
                val notice = remember(inPrivate, privateThumbnails) { SnackbarHostState() }
                val readOnlyAlbum = destination.includeHiddenAlbum
                val toggleFavorites = rememberToggleFavorites(photosViewModel.takeUnless { readOnlyAlbum }, notice)
                val openWatermark = rememberWatermarkFlow(notice)
                val context = LocalContext.current
                val settings = activeSettings!!
                val scope = rememberCoroutineScope()
                val sortFailed = stringResource(R.string.sort_write_failed)
                val monthUnavailable = stringResource(R.string.stats_month_unavailable)
                val claimFailed = stringResource(R.string.claim_folders_failed)
                val hideFailed = stringResource(R.string.album_hide_failed)
                val cacheFailure = stringResource(R.string.cache_suggestion_write_failed)
                val candidates = resolvedCacheSuggestions?.suggestions?.collectAsStateWithLifecycle(emptyList())?.value.orEmpty()
                val suggestions = if (candidates.isEmpty() || resolvedAlbums == null) emptyList() else {
                    val cards = resolvedAlbums.state.collectAsStateWithLifecycle().value.cards
                    remember(candidates, cards) {
                        val visible = cards.filter { it.hiddenScope == null }.mapTo(mutableSetOf()) { it.albumId }
                        candidates.filter { it.albumId in visible }
                    }
                }
                val setCover = rememberSetAlbumCover(resolvedAlbums.takeUnless { readOnlyAlbum }, notice)
                val rename = rememberAlbumRename(resolvedAlbumTransfers?.names.takeUnless { readOnlyAlbum }, notice, resolvedCiemnia)
                val settingsFailed = stringResource(R.string.onboarding_write_failed)
                val thumbnailLoaderFor: (ThumbnailRequest) -> ThumbnailLoader? = remember(thumbnails, privateThumbnails) {
                    { request ->
                        if (request.uri.startsWith("file:") && android.net.Uri.parse(request.uri).path.orEmpty()
                                .contains("/$PRIVATE_ALBUM_PATH")) privateThumbnails
                        else thumbnails
                    }
                }
                val peekThumbnail: (ThumbnailRequest) -> Bitmap? = remember(thumbnailLoaderFor) {
                    { request -> thumbnailLoaderFor(request)?.peek(request) }
                }
                val peekBestThumbnail: (ThumbnailRequest) -> Bitmap? = remember(thumbnailLoaderFor) {
                    { request -> thumbnailLoaderFor(request)?.peekBest(request) }
                }
                val loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = remember(thumbnailLoaderFor) {
                    { request -> thumbnailLoaderFor(request)?.load(request) }
                }
                val send = rememberCiemniaSend(resolvedCiemnia.takeUnless { privateLocked || readOnlyAlbum }, notice,
                    openCiemnia, loadThumbnail) { inPrivate && privateAccess?.unlocked == true }
                val sendMissingArchive = rememberSendMissingArchive(resolvedCiemnia, notice, openCiemnia, requestTransferNotifications)
                val addToAlbum = rememberAddToAlbum(photosViewModel.takeIf { state.access.canReadMedia && !privateLocked && !readOnlyAlbum },
                    resolvedAlbums, resolvedAlbumTransfers, notice, settings, navigation::openAlbum, loadThumbnail,
                    fromPrivate = inPrivate, privateAccess = privateAccess, allFiles = state.access.allFiles,
                    onPrivateMove = {
                        val current = navigation.state.value
                        if (destination.collection == current.collection && destination.albumId == current.albumId &&
                            destination.tab == current.tab) {
                            if (current.viewer != null) navigation.back()
                            else if (current.selected.isNotEmpty()) navigation.select(emptySet())
                        }
                    })
                val openAddToAlbum = addToAlbum?.open
                val moveToTrash = rememberMoveToTrash(resolvedAlbumTransfers?.deleteCoordinator
                    .takeIf { !BenchmarkMediaSetup.isolated && state.access.canReadMedia && !privateLocked && !readOnlyAlbum },
                    notice, settings.trashRetention, settings.deleteWarningLevel, state.access.allFiles,
                    privateUnlocked = { inPrivate && privateAccess?.unlocked == true }, loadThumbnail = loadThumbnail,
                    onTransferQueued = requestTransferNotifications) { ids ->
                    val selected = navigation.state.value.selected
                    if (selected.any { it in ids }) navigation.select(selected - ids)
                }
                var lastSelectionSummary by remember { mutableStateOf(selectionSummary) }
                if (selectionSummary != null) lastSelectionSummary = selectionSummary
                val shareFailed = stringResource(R.string.viewer_share_unavailable)
                val shareManyFailed = stringResource(R.string.viewer_share_many_unavailable)
                val selectionActions: @Composable () -> Unit = {
                    val activeSummary = selectionSummary ?: lastSelectionSummary
                    if (activeSummary != null && toggleFavorites != null && state.access.canReadMedia) {
                        SelectionActionBar(activeSummary, { toggleFavorites(navigation.state.value.selected) },
                            openAddToAlbum?.let { open ->
                                {
                                    open(selectedGridItems(currentGrid, navigation.state.value.selected), navigation.state.value.albumId)
                                }
                            }, fromPrivate = inPrivate, onTrash = moveToTrash?.let { move -> { move(navigation.state.value.selected) } },
                            onSend = send?.let { add ->
                                {
                                    add(selectedGridItems(currentGrid, navigation.state.value.selected))
                                }
                            },
                            onShare = if (inPrivate) null else ({
                                val chosen = selectedGridItems(currentGrid, navigation.state.value.selected)
                                val local = if (destination.inAlbum) albumContent.localUris else emptyMap()
                                scope.launch {
                                    val shared = launchMultiShareAsync(context, chosen) { local[it.mediaId] ?: it.galleryUri(context) }
                                    if (!shared) {
                                        notice.currentSnackbarData?.dismiss()
                                        notice.showSnackbar(if (chosen.size > 1) shareManyFailed else shareFailed)
                                    }
                                }
                            }),
                            onWatermark = if (inPrivate) null else ({
                                val selected = selectedGridItems(currentGrid, navigation.state.value.selected)
                                val images = selected.filter { it.mediaType == MediaType.IMAGE && it.mediaStoreId != null }
                                openWatermark(WatermarkRequest(
                                    images.map { WatermarkSource(BenchmarkMediaSetup.thumbnailUri(context, it), it.takenAt) },
                                    selected.count { it.mediaType == MediaType.VIDEO },
                                ))
                            }), selectionKey = destination.selected)
                    }
                }
                val currentViewerChrome by rememberUpdatedState(settings.viewerChrome)
                // Stable callback avoids recomposing all visible grid tiles when Viewer opens or closes.
                val openGridItem: (GridMediaItem, Bitmap?) -> Unit = remember(navigation, viewerAnchor) {
                    { item, preview ->
                        if (navigation.state.value.viewer == null) {
                            if (BenchmarkMediaSetup.isolated) markViewerFrame("ViewerOpenInput")
                            viewerOpening = ViewerOpening(item.mediaId, preview, viewerAnchor.tile(item.mediaId))
                            navigation.openViewer(item.mediaId, currentViewerChrome)
                        }
                    }
                }
                val showGrid: @Composable (PhotosState, Boolean, Boolean) -> Unit = { gridState, active, albumGrid ->
                    PhotosTab(gridState, active = active, loadThumbnail = loadThumbnail,
                        onVisibleItems = if (albumGrid && inPrivate) ({}) else onVisibleItems, onRetry = {
                            if (albumGrid) resolvedAlbums?.retry() else photosViewModel?.retry()
                        }, density = settings.gridDensity, densityEnabled = true, onDensityChange = viewModel::setGridDensity,
                        densityWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && !state.sortWriteFailed && !albumGrid,
                        sortWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && state.sortWriteFailed && !albumGrid,
                        canReadMedia = state.access.canReadMedia, onGrantAccess = {
                            if (state.problem == OnboardingProblem.ACCESS_DENIED) viewModel.open(AccessTarget.APP_DETAILS)
                            else onGrant(OnboardingStep.MEDIA)
                        }, indexing = state.index is pl.nightbosman.klisza.core.model.InitialIndexState.Scanning,
                        accessActionFailed = state.problem == OnboardingProblem.OPEN_SETTINGS,
                        sparseBadges = settings.sparseBadges,
                        selected = if (albumGrid == destination.inAlbum) destination.selected else emptySet(),
                        onSelection = navigation::select.takeUnless { albumGrid && readOnlyAlbum },
                        onGridPlaced = { gridPlaced = true },
                        viewerAnchor = viewerAnchor.takeIf { albumGrid == destination.inAlbum },
                        gridTarget = destination.gridTarget.takeIf { albumGrid == destination.inAlbum },
                        onGridTargetReached = navigation::consumeGridTarget,
                        monthTarget = destination.monthTarget.takeIf { !albumGrid }, onMonthReached = { month, exact ->
                            navigation.consumeMonthTarget(month)
                            if (!exact) scope.launch { notice.showSnackbar(monthUnavailable) }
                        },
                        localUris = if (albumGrid) albumContent.localUris else emptyMap(),
                        emptyMessage = if (albumGrid) R.string.album_empty else R.string.photos_empty,
                        onOpen = openGridItem, peekThumbnail = peekThumbnail, peekBestThumbnail = peekBestThumbnail)
                }
                val overlay: AppOverlay? = when {
                    destination.screen == GalleryScreen.CIEMNIA -> AppOverlay.Ciemnia
                    destination.screen == GalleryScreen.CLAIM_FOLDERS -> AppOverlay.ClaimFolders
                    destination.screen == GalleryScreen.SETTINGS -> AppOverlay.Settings
                    destination.screen == GalleryScreen.HIDDEN_FOLDERS && resolvedAlbums != null -> AppOverlay.HiddenFolders
                    destination.screen == GalleryScreen.STATS && resolvedStats != null -> AppOverlay.Stats
                    destination.screen == GalleryScreen.CLEANER && resolvedCleaner != null -> AppOverlay.Cleaner
                    destination.screen == GalleryScreen.ARCHIVE && destination.albumId != null &&
                        resolvedAlbums != null && resolvedCiemnia != null -> AppOverlay.Archive(destination.albumId!!)
                    destination.collection == Collection.TRASH -> AppOverlay.Trash(destination.screen == GalleryScreen.PRIVATE_TRASH)
                    destination.inAlbum -> AppOverlay.Album(destination.albumId, destination.collection)
                    else -> null
                }
                var lastAlbumContent by remember { mutableStateOf(AlbumContent(PhotosState(loading = false))) }
                if (destination.inAlbum && !inPrivate && destination.collection != Collection.TRASH) {
                    lastAlbumContent = albumContent
                }
                val galleryViewer = viewer.takeIf { destination.screen == GalleryScreen.GALLERY }
                val viewerOpenState = rememberUpdatedState(galleryViewer != null)
                var readViewerCover by remember { mutableStateOf<() -> Float>({ 0f }) }
                BackHandler(enabled = galleryViewer == null && destination.screen == GalleryScreen.GALLERY && destination.handlesBack) {
                    navigation.back()
                }
                Box(Modifier
                    .drawWithContent {
                        // Skip drawing gallery and album layers underneath once the Viewer is fully opaque.
                        if (!viewerOpenState.value || readViewerCover() < 0.995f) drawContent()
                    }
                    .then(if (galleryViewer == null) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() })) {
                    // Keep GalleryShell warm underneath all secondary screens so closing any screen avoids cold recomposition.
                    val galleryCovered = overlay != null
                    var readOverlayCover by remember { mutableStateOf<() -> Float>({ if (galleryCovered) 1f else 0f }) }
                    val galleryNoticeVisibleState = rememberUpdatedState(galleryViewer == null && !galleryCovered)
                    val showGalleryNotice = remember { { galleryNoticeVisibleState.value } }
                    Box(Modifier.fillMaxSize()
                        .drawWithContent {
                            val cover = readOverlayCover()
                            if (cover < 0.995f) {
                                drawContent()
                                if (cover > 0.002f) drawRect(Color.Black, alpha = 0.08f * cover)
                            }
                        }
                        .then(if (galleryCovered) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)) {
                        screens.SaveableStateProvider("gallery") {
                            var displayPicker by rememberSaveable { mutableStateOf(false) }
                            var reviewCache by rememberSaveable { mutableStateOf(false) }
                            fun reviewSuggestions() {
                                reviewCache = true
                                navigation.selectTab(GalleryTab.ALBUMS)
                            }
                            val displayWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && !state.sortWriteFailed &&
                                destination.tab == GalleryTab.ALBUMS && !galleryCovered
                            LaunchedEffect(displayWriteFailed) {
                                if (displayWriteFailed) notice.showSnackbar(settingsFailed)
                            }
                            KliszaModalSlot(displayPicker && !galleryCovered) { visible, onExited ->
                                AlbumsDisplayDialog(settings, { displayPicker = false }, visible, onExited) { columns, list, sort ->
                                    displayPicker = false
                                    viewModel.setAlbumsDisplay(columns, list, sort)
                                }
                            }
                            GalleryShell(destination.tab, navigation::selectTab,
                                { navigation.open(GalleryScreen.SETTINGS) }, openCiemnia,
                                photos = { showGrid(photosGrid, !galleryCovered && galleryViewer == null && destination.tab == GalleryTab.PHOTOS, false) },
                                albums = {
                                    val tabAlbums = resolvedAlbums ?: lazyDeps?.albums?.value
                                    val catalog = tabAlbums?.state?.collectAsStateWithLifecycle()?.value ?: AlbumsState(loading = false)
                                    val suggestedIds = remember(suggestions) { suggestions.mapTo(mutableSetOf()) { it.albumId } }
                                    val suggestedCards = remember(catalog.cards, suggestedIds) {
                                        catalog.cards.filter { it.hiddenScope == null && it.albumId in suggestedIds }
                                    }
                                    var writingSuggestions by remember { mutableStateOf(false) }
                                    AlbumsTab(catalog, settings.albumColumns, settings.albumList, loadThumbnail,
                                        { tabAlbums?.retry() }, navigation::openAlbum, { collection ->
                                            navigation.openCollection(collection)
                                            if (collection == Collection.PRIVATE) privateAccess?.unlock()
                                        },
                                        suggestion = if (resolvedCacheSuggestions != null && suggestedCards.isNotEmpty()) ({
                                            CacheSuggestionCard(suggestedCards, loadThumbnail, writingSuggestions, ::reviewSuggestions,
                                                onHide = {
                                                    writingSuggestions = true
                                                    scope.launch {
                                                        if (!resolvedCacheSuggestions.hide(suggestions)) notice.showSnackbar(cacheFailure)
                                                        writingSuggestions = false
                                                    }
                                                }, onDismiss = {
                                                    writingSuggestions = true
                                                    scope.launch {
                                                        if (!resolvedCacheSuggestions.dismiss(suggestions)) notice.showSnackbar(cacheFailure)
                                                        writingSuggestions = false
                                                    }
                                                })
                                        }) else null, onNewAlbum = addToAlbum?.newAlbum)
                                    KliszaModalSlot(reviewCache && !galleryCovered && destination.tab == GalleryTab.ALBUMS && suggestedCards.isNotEmpty()) { visible, onExited ->
                                        CacheSuggestionReview(suggestedCards, loadThumbnail, { reviewCache = false }, visible, onExited) {
                                            reviewCache = false
                                            navigation.openAlbum(it)
                                        }
                                    }
                                },
                                indexProgress = {
                                    if (state.access.canReadMedia) PhotosIndexProgress(state.index)
                                    if (state.access.canReadMedia && suggestions.isNotEmpty() && destination.tab == GalleryTab.PHOTOS &&
                                        !galleryCovered && selectionSummary == null && viewer == null) CacheSuggestionBanner(::reviewSuggestions)
                                },
                                selection = selectionSummary.takeUnless { galleryCovered },
                                onClearSelection = { navigation.select(emptySet()) },
                                sort = photosGrid.sort, onSort = { sort ->
                                    navigation.clearStatsTimeline()
                                    viewModel.setSort(sort)
                                },
                                selectionActions = selectionActions, notice = notice,
                                onAlbumsDisplay = { displayPicker = true },
                                onStats = if (hasStats) ({ navigation.open(GalleryScreen.STATS) }) else null,
                                onCleaner = if (hasCleaner) ({ navigation.open(GalleryScreen.CLEANER) }) else null,
                                ciemnia = ciemniaFallback,
                                keepPagesWarm = lazyDeps == null || settled,
                                showNotice = showGalleryNotice,
                                ciemniaFlow = resolvedCiemnia?.indicator)
                        }
                    }
                    KliszaScreenOverlay(
                        target = overlay,
                        routeKey = { it },
                        privateShield = { it.isPrivate },
                        onCoverProgress = { readOverlayCover = it },
                        onExited = { lastAlbumContent = AlbumContent(PhotosState(loading = false)) },
                    ) { activeOverlay ->
                        val routeActive = LocalOverlayActive.current
                        when (activeOverlay) {
                            AppOverlay.Ciemnia -> CiemniaRoute(resolvedCiemnia, { navigation.back() },
                                loadThumbnail = { thumbnails?.load(it) }, onReveal = navigation::revealInGrid)
                            AppOverlay.ClaimFolders -> {
                                BackHandler(enabled = routeActive) { if (!foldersState.saving) closeFolders() }
                                ClaimFoldersScreen(foldersState, state.index, { resolvedFolders?.toggle(it) },
                                    { resolvedFolders?.claim { haptics.play(KliszaHaptic.CONFIRM); closeFolders() } },
                                    { resolvedFolders?.unclaim(it) },
                                    { closeFolders() }, { closeFolders() }, { closeFolders() },
                                    { resolvedFolders?.reload(); viewModel.retryIndex() }, onVisibleItems = onVisibleItems)
                            }
                            AppOverlay.Settings -> {
                                BackHandler(enabled = routeActive) { navigation.back() }
                                SettingsScreen(settings, false, state.problem == OnboardingProblem.WRITE_SETTINGS,
                                    { navigation.back() }, viewModel::setThemeMode, viewModel::setDynamicColors,
                                    {
                                        (foldersViewModel ?: lazyDeps?.folders?.takeIf { it.isInitialized() }?.value)?.clearSelection()
                                        navigation.open(GalleryScreen.CLAIM_FOLDERS)
                                    }, viewModel::review,
                                    onGridDensity = viewModel::setGridDensity, onSparseBadges = viewModel::setSparseBadges,
                                    onSort = viewModel::setSort, onViewerChrome = viewModel::setViewerChrome,
                                    onAlbumsDisplay = viewModel::setAlbumsDisplay, onAddToAlbumAction = viewModel::setAddToAlbumAction,
                                    onSmallImageFilter = viewModel::setSmallImageFilter,
                                    onSmallImageThreshold = viewModel::setSmallImageThreshold,
                                    onShowHidden = viewModel::setShowHidden, onHiddenFolders = if (hasAlbums) {
                                        { navigation.open(GalleryScreen.HIDDEN_FOLDERS) }
                                    } else null, onTrashRetention = trashMaintenance?.let { it::changeRetention }
                                        ?: lazyDeps?.let { deps -> { days, accepted -> deps.trashMaintenance.value.changeRetention(days, accepted) } },
                                    onDeleteWarningLevel = viewModel::setDeleteWarningLevel,
                                    onIncludeHiddenInStats = viewModel::setIncludeHiddenInStats,
                                    onCleanerThreshold = if (hasCleaner) viewModel::setCleanerThreshold else null,
                                    onClearCleanerIgnores = cleaner?.let { it::clearIgnores }
                                        ?: lazyDeps?.let { deps -> { deps.cleaner.value.clearIgnores() } }, ciemniaSettings = {
                                        if (resolvedCiemnia != null) {
                                            val settingsCiemnia by resolvedCiemnia.settingsState.collectAsStateWithLifecycle()
                                            CiemniaSettings(settingsCiemnia, resolvedCiemnia)
                                        }
                                    })
                            }
                            AppOverlay.HiddenFolders -> if (resolvedAlbums != null) {
                                BackHandler(enabled = routeActive) { navigation.back() }
                                HiddenFoldersScreen(resolvedAlbums, { navigation.back() }, { thumbnails?.load(it) })
                            }
                            AppOverlay.Stats -> if (resolvedStats != null) screens.SaveableStateProvider("stats") {
                                StatsRoute(resolvedStats, settings, state.access.allFiles, state.access.canReadMedia,
                                    onGrantMedia = { onGrant(OnboardingStep.MEDIA) }, saving = false,
                                    writeFailed = state.problem == OnboardingProblem.WRITE_SETTINGS,
                                    setIncludeHidden = viewModel::setIncludeHiddenInStats, navigation = navigation,
                                    viewer = viewer.takeIf { destination.screen == GalleryScreen.STATS },
                                    photos = photosViewModel, loadThumbnail = { thumbnails?.load(it) },
                                    setVideoMuted = viewModel::setVideoMuted,
                                    followSystemBars = followSystemBars)
                            }
                            AppOverlay.Cleaner -> if (resolvedCleaner != null) {
                                CleanerRoute(resolvedCleaner, settings, albumContent.album?.let { albumTitle(it) },
                                    state.access.canReadMedia,
                                    onGrantMedia = { onGrant(OnboardingStep.MEDIA) },
                                    coordinator = resolvedAlbumTransfers?.deleteCoordinator.takeUnless { BenchmarkMediaSetup.isolated },
                                    allFiles = state.access.allFiles,
                                    onGrantFiles = { onGrant(OnboardingStep.ALL_FILES) }, navigation = navigation,
                                    destination = destination,
                                    viewer = viewer.takeIf { destination.screen == GalleryScreen.CLEANER },
                                    photos = photosViewModel, loadThumbnail = { thumbnails?.load(it) },
                                    setVideoMuted = viewModel::setVideoMuted,
                                    onDensity = viewModel::setGridDensity,
                                    onTransferQueued = requestTransferNotifications,
                                    followSystemBars = followSystemBars)
                            }
                            is AppOverlay.Archive -> if (resolvedAlbums != null && resolvedCiemnia != null) key(activeOverlay.albumId) {
                                val archiveNotice = remember { SnackbarHostState() }
                                val archiveItems = currentGrid.items
                                val move = rememberMoveToTrash(resolvedAlbumTransfers?.deleteCoordinator
                                    .takeUnless { BenchmarkMediaSetup.isolated || !state.access.canReadMedia },
                                    archiveNotice, settings.trashRetention, settings.deleteWarningLevel, state.access.allFiles,
                                    privateUnlocked = { false }, loadThumbnail = { thumbnails?.load(it) },
                                    expectedItems = { archiveItems.associateBy { it.mediaId } },
                                    onTransferQueued = requestTransferNotifications, confirmedAfterReceipt = true, onMoved = {})
                                ArchiveFlow(activeOverlay.albumId, albumContent.album, currentGrid.loading, resolvedAlbums,
                                    resolvedCiemnia, archiveNotice, move != null && archiveItems.isNotEmpty(),
                                    onFreeSpace = { move?.invoke(archiveItems.mapTo(linkedSetOf()) { it.mediaId }) },
                                    onTransferQueued = requestTransferNotifications,
                                    onCleaner = if (hasCleaner) navigation::openArchiveCleaner else null,
                                    onBack = { navigation.back() })
                            }
                            is AppOverlay.Trash -> key(activeOverlay.privateTrash) {
                                TrashRoute(resolvedAlbumTransfers?.deleteCoordinator, privateAccess, activeOverlay.privateTrash,
                                    state.access.allFiles, { navigation.back() }, { navigation.open(GalleryScreen.PRIVATE_TRASH) },
                                    { onGrant(OnboardingStep.ALL_FILES) }, settings.trashRetention,
                                    restoreTrashRequested, consumeTrashRestore)
                            }
                            is AppOverlay.Album -> key(activeOverlay.albumId, activeOverlay.collection) {
                                val albumId = activeOverlay.albumId
                                val collection = activeOverlay.collection
                                val isLiveAlbum = destination.albumId == albumId && destination.collection == collection
                                val shownContent = if (isLiveAlbum) albumContent else lastAlbumContent
                                val shownGrid = shownContent.grid
                                val unavailable = albumId != null && !shownGrid.loading && !shownGrid.failed && shownContent.album == null
                                var pickingCover by rememberSaveable { mutableStateOf(false) }
                                var hiding by rememberSaveable { mutableStateOf(false) }
                                var archiveSettings by rememberSaveable { mutableStateOf(false) }
                                val deleteAlbum = rememberDeleteAlbum(resolvedAlbumTransfers?.deleteCoordinator
                                    .takeUnless { BenchmarkMediaSetup.isolated || !state.access.canReadMedia || readOnlyAlbum },
                                    albumId, settings.showHidden, settings.trashRetention, settings.deleteWarningLevel,
                                    state.access.allFiles, scope, notice, loadThumbnail,
                                    onTransferQueued = requestTransferNotifications,
                                    onHide = { hiding = true }, onCompleted = {
                                        if (navigation.state.value.albumId == albumId) navigation.back()
                                    })
                                KliszaModalSlot(hiding && albumId != null && shownContent.album != null && resolvedAlbums != null) { visible, onExited ->
                                    if (albumId != null && resolvedAlbums != null) {
                                        HideAlbumSheet(albumId, resolvedAlbums, { hiding = false }, visible, onExited) { success ->
                                            hiding = false
                                            if (success) {
                                                haptics.play(KliszaHaptic.CONFIRM)
                                                if (navigation.state.value.albumId == albumId) navigation.back()
                                            } else scope.launch { notice.showSnackbar(hideFailed) }
                                        }
                                    }
                                }
                                KliszaModalSlot(pickingCover && shownContent.album != null && setCover != null) { visible, onExited ->
                                    if (setCover != null) {
                                        AlbumCoverPicker(shownGrid, settings, loadThumbnail, { pickingCover = false }, visible, onExited) {
                                            pickingCover = false
                                            setCover(it, albumId)
                                        }
                                    }
                                }
                                KliszaModalSlot(archiveSettings && shownContent.album != null && resolvedAlbums != null) { visible, onExited ->
                                    shownContent.album?.let { alb ->
                                        if (resolvedAlbums != null) {
                                            ArchiveSettingsSheet(alb, resolvedAlbums, visible, onExited) { archiveSettings = false }
                                        }
                                    }
                                }
                                AlbumScreen(shownContent.album, collection, selectionSummary.takeIf { isLiveAlbum },
                                    { navigation.back() }, { navigation.select(emptySet()) },
                                    shownGrid.sort, { sort ->
                                        val written: (Boolean) -> Unit = { if (!it) scope.launch { notice.showSnackbar(sortFailed) } }
                                        if (albumId != null) resolvedAlbums?.setSort(albumId, sort, written)
                                        else if (collection != null) resolvedAlbums?.setCollectionSort(collection, sort, written)
                                    }, { claimed ->
                                        if (albumId != null) resolvedAlbums?.setClaimed(albumId, claimed) { written ->
                                            if (written) haptics.play(KliszaHaptic.CONFIRM)
                                            else scope.launch { notice.showSnackbar(claimFailed) }
                                        }
                                    }, screenshotSources, destination.screenshotSource, navigation::filterScreenshots,
                                    notice.takeIf { galleryViewer == null && isLiveAlbum },
                                    onPickCover = setCover?.takeIf { shownGrid.items.isNotEmpty() }?.let { { pickingCover = true } },
                                    onRename = rename?.folder?.let { open -> albumId?.let { id -> { open(id) } } },
                                    selectionActions, onHide = if (resolvedAlbums != null) ({ hiding = true }) else null,
                                    onDeleteAlbum = deleteAlbum, showAlbumMenu = !readOnlyAlbum,
                                    onCleaner = if (hasCleaner) ({ navigation.open(GalleryScreen.CLEANER) }) else null,
                                    onArchiveSettings = if (resolvedAlbums != null) ({ archiveSettings = true }) else null,
                                    onSendMissing = if (albumId != null && sendMissingArchive != null) ({
                                        sendMissingArchive(albumId)
                                    }) else null,
                                    onArchive = if (albumId != null && sendMissingArchive != null) ({
                                        navigation.open(GalleryScreen.ARCHIVE)
                                    }) else null,
                                    ciemniaAction = if (resolvedCiemnia != null || lazyDeps?.ciemnia != null) {
                                        { CiemniaStatusIcon(resolvedCiemnia?.indicator, ciemniaFallback, openCiemnia) }
                                    } else null,
                                    fallbackTitle = albumId?.let { id ->
                                        resolvedAlbums?.peekAlbumCard(id)?.let { card ->
                                            if (card.isCamera()) stringResource(R.string.albums_camera) else card.albumName
                                        }
                                    }, sourcesShown = settings.screenshotSources,
                                    onSourcesShown = viewModel::setScreenshotSources) {
                                    if (privateLocked && isLiveAlbum) {
                                        val error = privateAccess?.error?.collectAsState()?.value
                                        PhotosEmptyState(KliszaIcons.Lock, stringResource(error ?: R.string.private_locked),
                                            stringResource(R.string.private_unlock).takeIf { privateAccess != null },
                                            onAction = { privateAccess?.unlock() })
                                    } else if (unavailable) PhotosEmptyState(KliszaIcons.Image, stringResource(R.string.album_unavailable))
                                    else key(destination.screenshotSource, privateThumbnails) { showGrid(shownGrid, isLiveAlbum && galleryViewer == null, true) }
                                }
                            }
                        }
                    }
                }
                if (galleryViewer != null) {
                    val privateUnlocked = inPrivate && !privateLocked
                    val observeMetadata = remember(photosViewModel, privateUnlocked) {
                        photosViewModel?.let { model -> { id: String -> model.viewerMetadata(id, privateUnlocked) } }
                    }
                    val observeDetails = remember(photosViewModel, privateUnlocked) {
                        photosViewModel?.let { model -> { id: String -> model.viewerDetails(id, privateUnlocked) } }
                    }
                    val viewerIndex = currentGrid.layout?.positions?.get(galleryViewer.mediaId)
                        ?: currentGrid.items.indexOfFirst { it.mediaId == galleryViewer.mediaId }
                    // Wait for the full list before mounting the pager when restoring an item past the initial page.
                    val viewerItems = if (currentGrid.partial && viewerIndex < 0) emptyList() else currentGrid.items
                    Viewer(viewerItems, galleryViewer, viewerOpening, viewerAnchor::tile,
                        { navigation.back() }, navigation::viewMedia, navigation::toggleViewerChrome,
                        observeMetadata = observeMetadata,
                        observeDetails = observeDetails,
                        videoMuted = settings.videoMuted, onVideoMuted = viewModel::setVideoMuted,
                        loadVideoPosition = photosViewModel?.let { it::videoPosition },
                        saveVideoPosition = photosViewModel?.let { it::saveVideoPosition },
                        onOpen = photosViewModel?.let { it::recordOpen },
                        onToggleFavorite = toggleFavorites?.let { toggle -> { toggle(setOf(it)) } }, notice = notice,
                        onAddToAlbum = openAddToAlbum?.let { open -> { open(listOf(it), destination.albumId) } },
                        onSetCover = setCover?.let { save -> { save(it, null) } },
                        onRename = rename?.file,
                        onTrash = moveToTrash?.let { move -> { move(setOf(it)) } },
                        onSend = send?.let { add -> { add(listOf(it)) } },
                        localUris = albumContent.localUris,
                        onWatermark = if (inPrivate || readOnlyAlbum) null else { item, uri ->
                            openWatermark(WatermarkRequest(listOf(WatermarkSource(uri, item.takenAt))))
                        }, followSystemBars = followSystemBars,
                        initialIndex = viewerIndex,
                        onCoverProgress = { readViewerCover = it })
                }
                }
            }
        }
    }
}

internal fun nextViewerIndexAfterRemoval(seenInGrid: Boolean, lastIndex: Int, remainingCount: Int): Int =
    if (seenInGrid && remainingCount > 0) lastIndex.coerceIn(0, remainingCount - 1) else -1

private fun selectedGridItems(grid: PhotosState, chosen: Set<String>): List<GridMediaItem> {
    if (chosen.isEmpty()) return emptyList()
    val positions = grid.layout?.positions
    if (positions != null && chosen.size * 4 < grid.items.size) {
        val indices = IntArray(chosen.size)
        var count = 0
        for (id in chosen) {
            val index = positions[id] ?: continue
            if (index in grid.items.indices) indices[count++] = index
        }
        if (count == 0) return emptyList()
        java.util.Arrays.sort(indices, 0, count)
        return List(count) { grid.items[indices[it]] }
    }
    return grid.items.filter { it.mediaId in chosen }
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
