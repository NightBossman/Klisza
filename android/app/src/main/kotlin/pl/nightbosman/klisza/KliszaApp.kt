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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import pl.nightbosman.klisza.viewer.markViewerFrame
import pl.nightbosman.klisza.watermark.WatermarkRequest
import pl.nightbosman.klisza.watermark.rememberWatermarkFlow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsLoading() { KliszaLoadingIndicator(Modifier.size(48.dp)) }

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
    followSystemBars: Boolean = false, systemBars: @Composable (ViewerChrome?) -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberKliszaHaptics()
    val screens = rememberSaveableStateHolder()
    val destination by navigation.state.collectAsStateWithLifecycle()
    val ciemniaState = ciemnia?.state?.collectAsStateWithLifecycle()?.value ?: CiemniaState()
    val requestTransferNotifications = if (ciemnia?.canSendInBackground == true) rememberTransferNotificationPermission() else null
    val inPrivate = destination.collection == Collection.PRIVATE
    val openCiemnia = {
        if (inPrivate) privateAccess?.lock()
        navigation.open(GalleryScreen.CIEMNIA)
    }
    val privateThumbnails = if (inPrivate) privateAccess?.session?.collectAsState()?.value else null
    val privateLocked = inPrivate && privateThumbnails == null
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
    val photosState = if (destination.inAlbum) PhotosState() else
        photosViewModel?.state?.collectAsStateWithLifecycle()?.value ?: PhotosState(loading = false)
    val albumContent = key(destination.albumId, destination.collection, destination.screenshotSource, destination.includeHiddenAlbum) {
        val canLoad = state.settings?.onboardingCompleted == true && state.access.canReadMedia
        val flow = remember(albumsViewModel, canLoad, privateLocked, state.access.allFiles) {
            when {
                !canLoad || albumsViewModel == null -> null
                destination.albumId != null && destination.includeHiddenAlbum ->
                    albumsViewModel.albumIncludingHidden(requireNotNull(destination.albumId), state.access.allFiles)
                destination.albumId != null -> albumsViewModel.album(requireNotNull(destination.albumId))
                inPrivate && !privateLocked -> albumsViewModel.privateAlbum()
                destination.collection in listOf(Collection.FAVORITES, Collection.VIDEOS, Collection.SCREENSHOTS) ->
                    albumsViewModel.collection(requireNotNull(destination.collection), destination.screenshotSource)
                else -> null
            }
        }
        flow?.collectAsStateWithLifecycle(initialValue = AlbumContent())?.value ?: AlbumContent(PhotosState(loading = false))
    }
    val currentGrid = when {
        destination.inAlbum -> albumContent.grid
        destination.statsTimeline && photosState.sort.field != SortField.DATE && !photosState.loading && !photosState.failed -> {
            val chronological by produceState(PhotosState(), photosState) {
                value = withContext(Dispatchers.Default) {
                    val sort = MediaSort()
                    PhotosState(sort.sorted(photosState.items), loading = false, sort = sort)
                }
            }
            chronological
        }
        else -> photosState
    }
    val screenshotSources = if (destination.collection == Collection.SCREENSHOTS)
        albumsViewModel?.screenshotSources?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    else emptyList()
    val viewer = destination.viewer.takeIf { !privateLocked && state.settings?.onboardingCompleted == true &&
        !state.reviewing && state.access.canReadMedia }
    val viewerAnchor = remember(privateThumbnails) { GridViewerAnchor() }
    var viewerOpening by remember(privateThumbnails) { mutableStateOf<ViewerOpening?>(null) }
    systemBars(viewer?.chrome)
    var gridPlaced by remember { mutableStateOf(false) }
    ReportDrawnWhen {
        state.settings != null && (state.settings?.onboardingCompleted != true ||
            !state.access.canReadMedia || currentGrid.failed || gridPlaced ||
            (!currentGrid.loading && currentGrid.items.isEmpty() && state.index is pl.nightbosman.klisza.core.model.InitialIndexState.Ready))
    }
    val selectionSummary = remember(currentGrid.items, destination.selected) {
        SelectionSummary.from(currentGrid.items, destination.selected).takeIf { it.count > 0 }
    }
    LaunchedEffect(state.access.canReadMedia) {
        if (!state.access.canReadMedia) {
            if (navigation.state.value.viewer != null) navigation.back()
            navigation.select(emptySet())
        }
    }
    LaunchedEffect(destination.viewer != null) { if (destination.viewer == null) viewerOpening = null }
    LaunchedEffect(viewer?.mediaId, currentGrid, destination.screen) {
        if (viewer != null && destination.screen == GalleryScreen.GALLERY && !currentGrid.loading &&
            currentGrid.items.none { it.mediaId == viewer.mediaId }) navigation.back()
    }
    LaunchedEffect(destination.inAlbum, currentGrid, selectionSummary == null) {
        if (destination.screen == GalleryScreen.GALLERY && destination.inAlbum && !privateLocked &&
            !currentGrid.loading && !currentGrid.failed && selectionSummary == null &&
            navigation.state.value.selected.isNotEmpty()) navigation.select(emptySet())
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
            destination.screen == GalleryScreen.CIEMNIA -> CiemniaRoute(ciemnia, { navigation.back() },
                loadThumbnail = { thumbnails?.load(it) }, onReveal = navigation::revealInGrid)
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
                    onSort = viewModel::setSort, onViewerChrome = viewModel::setViewerChrome,
                    onAlbumsDisplay = viewModel::setAlbumsDisplay, onAddToAlbumAction = viewModel::setAddToAlbumAction,
                    onSmallImageFilter = viewModel::setSmallImageFilter, onSmallImageThreshold = viewModel::setSmallImageThreshold,
                    onShowHidden = viewModel::setShowHidden, onHiddenFolders = albumsViewModel?.let {
                        { navigation.open(GalleryScreen.HIDDEN_FOLDERS) }
                    }, onTrashRetention = trashMaintenance?.let { it::changeRetention },
                    onDeleteWarningLevel = viewModel::setDeleteWarningLevel,
                    onIncludeHiddenInStats = viewModel::setIncludeHiddenInStats,
                    onCleanerThreshold = cleaner?.let { viewModel::setCleanerThreshold },
                    onClearCleanerIgnores = cleaner?.let { it::clearIgnores }, ciemniaSettings = {
                        if (ciemnia != null) CiemniaSettings(ciemniaState, ciemnia)
                    })
            }
            destination.screen == GalleryScreen.HIDDEN_FOLDERS && albumsViewModel != null -> {
                BackHandler { navigation.back() }
                HiddenFoldersScreen(albumsViewModel, { navigation.back() }, { thumbnails?.load(it) })
            }
            destination.screen == GalleryScreen.STATS && stats != null -> screens.SaveableStateProvider("stats") {
                StatsRoute(stats, state.settings!!, state.access.allFiles, state.access.canReadMedia,
                    onGrantMedia = { onGrant(OnboardingStep.MEDIA) }, saving = state.saving,
                    writeFailed = state.problem == OnboardingProblem.WRITE_SETTINGS,
                    setIncludeHidden = viewModel::setIncludeHiddenInStats, navigation = navigation,
                    viewer = viewer, photos = photosViewModel, loadThumbnail = { thumbnails?.load(it) },
                    setVideoMuted = viewModel::setVideoMuted.takeUnless { state.saving })
            }
            destination.screen == GalleryScreen.CLEANER && cleaner != null -> {
                CleanerRoute(cleaner, state.settings!!, albumContent.album?.let { albumTitle(it) }, state.access.canReadMedia,
                    onGrantMedia = { onGrant(OnboardingStep.MEDIA) }, coordinator = albumTransfers?.deleteCoordinator
                        .takeUnless { BenchmarkMediaSetup.isolated }, allFiles = state.access.allFiles,
                    onGrantFiles = { onGrant(OnboardingStep.ALL_FILES) }, navigation = navigation,
                    destination = destination, viewer = viewer, photos = photosViewModel, loadThumbnail = { thumbnails?.load(it) },
                    setVideoMuted = viewModel::setVideoMuted.takeUnless { state.saving }, onDensity = viewModel::setGridDensity,
                    onTransferQueued = requestTransferNotifications)
            }
            destination.screen == GalleryScreen.ARCHIVE && destination.albumId != null &&
                albumsViewModel != null && ciemnia != null -> key(destination.albumId) {
                val archiveNotice = remember { SnackbarHostState() }
                val archiveItems = currentGrid.items
                val move = rememberMoveToTrash(albumTransfers?.deleteCoordinator
                    .takeUnless { BenchmarkMediaSetup.isolated || !state.access.canReadMedia },
                    archiveNotice, state.settings!!.trashRetention, state.settings!!.deleteWarningLevel, state.access.allFiles,
                    privateUnlocked = { false }, loadThumbnail = { thumbnails?.load(it) },
                    expectedItems = { archiveItems.associateBy { it.mediaId } },
                    onTransferQueued = requestTransferNotifications, confirmedAfterReceipt = true, onMoved = {})
                ArchiveFlow(destination.albumId!!, albumContent.album, currentGrid.loading, albumsViewModel, ciemnia,
                    archiveNotice, move != null && archiveItems.isNotEmpty(),
                    onFreeSpace = { move?.invoke(archiveItems.mapTo(linkedSetOf()) { it.mediaId }) },
                    onTransferQueued = requestTransferNotifications,
                    onCleaner = cleaner?.let { navigation::openArchiveCleaner }, onBack = { navigation.back() })
            }
            destination.collection == Collection.TRASH -> key(destination.screen) {
                TrashRoute(albumTransfers?.deleteCoordinator, privateAccess, destination.screen == GalleryScreen.PRIVATE_TRASH,
                    state.access.allFiles, { navigation.back() }, { navigation.open(GalleryScreen.PRIVATE_TRASH) },
                    { onGrant(OnboardingStep.ALL_FILES) }, state.settings!!.trashRetention,
                    restoreTrashRequested, consumeTrashRestore)
            }
            else -> Box(Modifier.fillMaxSize()) {
                val notice = remember(inPrivate, privateThumbnails) { SnackbarHostState() }
                val readOnlyAlbum = destination.includeHiddenAlbum
                val toggleFavorites = rememberToggleFavorites(photosViewModel.takeUnless { readOnlyAlbum }, notice)
                val openWatermark = rememberWatermarkFlow(notice)
                val context = LocalContext.current
                val settings = state.settings!!
                val scope = rememberCoroutineScope()
                val sortFailed = stringResource(R.string.sort_write_failed)
                val monthUnavailable = stringResource(R.string.stats_month_unavailable)
                val claimFailed = stringResource(R.string.claim_folders_failed)
                val hideFailed = stringResource(R.string.album_hide_failed)
                val cacheFailure = stringResource(R.string.cache_suggestion_write_failed)
                val candidates = cacheSuggestions?.suggestions?.collectAsStateWithLifecycle(emptyList())?.value.orEmpty()
                val suggestions = if (candidates.isEmpty() || albumsViewModel == null) emptyList() else {
                    val cards = albumsViewModel.state.collectAsStateWithLifecycle().value.cards
                    remember(candidates, cards) {
                        val visible = cards.filter { it.hiddenScope == null }.mapTo(mutableSetOf()) { it.albumId }
                        candidates.filter { it.albumId in visible }
                    }
                }
                val setCover = rememberSetAlbumCover(albumsViewModel.takeUnless { readOnlyAlbum }, notice)
                val rename = rememberAlbumRename(albumTransfers?.names.takeUnless { readOnlyAlbum }, notice, ciemnia)
                val settingsFailed = stringResource(R.string.onboarding_write_failed)
                val loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = { request ->
                    (if (request.uri.startsWith("file:") && android.net.Uri.parse(request.uri).path.orEmpty()
                            .contains("/$PRIVATE_ALBUM_PATH")) privateThumbnails
                        else thumbnails)?.load(request)
                }
                val send = rememberCiemniaSend(ciemnia.takeUnless { privateLocked || readOnlyAlbum }, notice,
                    openCiemnia, loadThumbnail) { inPrivate && privateAccess?.unlocked == true }
                val sendMissingArchive = rememberSendMissingArchive(ciemnia, notice, openCiemnia, requestTransferNotifications)
                val addToAlbum = rememberAddToAlbum(photosViewModel.takeIf { state.access.canReadMedia && !privateLocked && !readOnlyAlbum },
                    albumsViewModel, albumTransfers, notice, settings, navigation::openAlbum, loadThumbnail,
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
                val moveToTrash = rememberMoveToTrash(albumTransfers?.deleteCoordinator
                    .takeIf { !BenchmarkMediaSetup.isolated && state.access.canReadMedia && !privateLocked && !readOnlyAlbum },
                    notice, settings.trashRetention, settings.deleteWarningLevel, state.access.allFiles,
                    privateUnlocked = { inPrivate && privateAccess?.unlocked == true }, loadThumbnail = loadThumbnail,
                    onTransferQueued = requestTransferNotifications) { ids ->
                    val selected = navigation.state.value.selected
                    if (selected.any { it in ids }) navigation.select(selected - ids)
                }
                val selectionActions: @Composable () -> Unit = {
                    if (selectionSummary != null && toggleFavorites != null && state.access.canReadMedia) {
                        key(destination.selected) {
                            SelectionActionBar(selectionSummary, { toggleFavorites(destination.selected) },
                                openAddToAlbum?.let { open ->
                                    { open(currentGrid.items.filter { it.mediaId in destination.selected }, destination.albumId) }
                                }, fromPrivate = inPrivate, onTrash = moveToTrash?.let { move -> { move(destination.selected) } },
                                onSend = send?.let { add -> { add(currentGrid.items.filter { it.mediaId in destination.selected }) } },
                                onWatermark = if (inPrivate) null else ({
                                val selected = currentGrid.items.filter { it.mediaId in destination.selected }
                                val images = selected.filter { it.mediaType == MediaType.IMAGE && it.mediaStoreId != null }
                                openWatermark(WatermarkRequest(
                                    images.map { WatermarkSource(BenchmarkMediaSetup.thumbnailUri(context, it), it.takenAt) },
                                    selected.count { it.mediaType == MediaType.VIDEO },
                                ))
                            }))
                        }
                    }
                }
                val showGrid: @Composable (Boolean) -> Unit = { active ->
                    PhotosTab(currentGrid, active = active && viewer == null, loadThumbnail = loadThumbnail,
                        onVisibleItems = if (inPrivate) ({}) else onVisibleItems, onRetry = {
                            if (destination.inAlbum) albumsViewModel?.retry() else photosViewModel?.retry()
                        }, density = settings.gridDensity, densityEnabled = !state.saving, onDensityChange = viewModel::setGridDensity,
                        densityWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && !state.sortWriteFailed && !destination.inAlbum,
                        sortWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && state.sortWriteFailed && !destination.inAlbum,
                        canReadMedia = state.access.canReadMedia, onGrantAccess = {
                            if (state.problem == OnboardingProblem.ACCESS_DENIED) viewModel.open(AccessTarget.APP_DETAILS)
                            else onGrant(OnboardingStep.MEDIA)
                        }, indexing = state.index is pl.nightbosman.klisza.core.model.InitialIndexState.Scanning,
                        accessActionFailed = state.problem == OnboardingProblem.OPEN_SETTINGS,
                        sparseBadges = settings.sparseBadges, selected = destination.selected,
                        onSelection = navigation::select.takeUnless { readOnlyAlbum },
                        onGridPlaced = { gridPlaced = true }, viewerAnchor = viewerAnchor,
                        gridTarget = destination.gridTarget, onGridTargetReached = navigation::consumeGridTarget,
                        monthTarget = destination.monthTarget, onMonthReached = { month, exact ->
                            navigation.consumeMonthTarget(month)
                            if (!exact) scope.launch { notice.showSnackbar(monthUnavailable) }
                        },
                        localUris = albumContent.localUris,
                        emptyMessage = if (destination.inAlbum) R.string.album_empty else R.string.photos_empty,
                        onOpen = if (viewer != null) null else { item, preview ->
                            if (BenchmarkMediaSetup.isolated) markViewerFrame("ViewerOpenInput")
                            viewerOpening = ViewerOpening(item.mediaId, preview, viewerAnchor.tile(item.mediaId))
                            navigation.openViewer(item.mediaId, settings.viewerChrome)
                        })
                }
                BackHandler(enabled = viewer == null && destination.handlesBack) { navigation.back() }
                Box(if (viewer == null) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }) {
                    if (destination.inAlbum) key(destination.albumId, destination.collection) {
                        val albumId = destination.albumId
                        val collection = destination.collection
                        val unavailable = albumId != null && !currentGrid.loading && !currentGrid.failed && albumContent.album == null
                        var pickingCover by rememberSaveable { mutableStateOf(false) }
                        var hiding by rememberSaveable { mutableStateOf(false) }
                        var archiveSettings by rememberSaveable { mutableStateOf(false) }
                        val deleteAlbum = rememberDeleteAlbum(albumTransfers?.deleteCoordinator
                            .takeUnless { BenchmarkMediaSetup.isolated || !state.access.canReadMedia || readOnlyAlbum },
                            albumId, settings.showHidden, settings.trashRetention, settings.deleteWarningLevel,
                            state.access.allFiles, scope, notice, loadThumbnail, onTransferQueued = requestTransferNotifications,
                            onHide = { hiding = true }, onCompleted = {
                                if (navigation.state.value.albumId == albumId) navigation.back()
                            })
                        if (hiding && albumId != null && albumContent.album != null && albumsViewModel != null) {
                            HideAlbumSheet(albumId, albumsViewModel, { hiding = false }) { success ->
                                hiding = false
                                if (success) {
                                    haptics.play(KliszaHaptic.CONFIRM)
                                    if (navigation.state.value.albumId == albumId) navigation.back()
                                } else scope.launch { notice.showSnackbar(hideFailed) }
                            }
                        }
                        if (pickingCover && albumContent.album != null && setCover != null) {
                            AlbumCoverPicker(currentGrid, settings, loadThumbnail, { pickingCover = false }) {
                                pickingCover = false
                                setCover(it, albumId)
                            }
                        }
                        if (archiveSettings && albumContent.album != null && albumsViewModel != null) {
                            ArchiveSettingsSheet(albumContent.album, albumsViewModel) { archiveSettings = false }
                        }
                        AlbumScreen(albumContent.album, collection, selectionSummary,
                            { navigation.back() }, { navigation.select(emptySet()) },
                            currentGrid.sort, { sort ->
                                val written: (Boolean) -> Unit = { if (!it) scope.launch { notice.showSnackbar(sortFailed) } }
                                if (albumId != null) albumsViewModel?.setSort(albumId, sort, written)
                                else if (collection != null) albumsViewModel?.setCollectionSort(collection, sort, written)
                            }, { claimed ->
                                if (albumId != null) albumsViewModel?.setClaimed(albumId, claimed) { written ->
                                    if (written) haptics.play(KliszaHaptic.CONFIRM)
                                    else scope.launch { notice.showSnackbar(claimFailed) }
                                }
                            }, screenshotSources, destination.screenshotSource, navigation::filterScreenshots,
                            notice.takeIf { viewer == null },
                            onPickCover = setCover?.takeIf { currentGrid.items.isNotEmpty() }?.let { { pickingCover = true } },
                            onRename = rename?.folder?.let { open -> albumId?.let { id -> { open(id) } } },
                            selectionActions, onHide = if (albumsViewModel != null) ({ hiding = true }) else null,
                            onDeleteAlbum = deleteAlbum, showAlbumMenu = !readOnlyAlbum,
                            onCleaner = cleaner?.let { { navigation.open(GalleryScreen.CLEANER) } },
                            onArchiveSettings = if (albumsViewModel != null) ({ archiveSettings = true }) else null,
                            onSendMissing = if (albumId != null && sendMissingArchive != null) ({
                                sendMissingArchive(albumId)
                            }) else null,
                            onArchive = if (albumId != null && sendMissingArchive != null) ({
                                navigation.open(GalleryScreen.ARCHIVE)
                            }) else null,
                            ciemniaAction = ciemnia?.let { { CiemniaStatusIcon(ciemniaState.indicator, openCiemnia) } }) {
                            if (privateLocked) {
                                val error = privateAccess?.error?.collectAsState()?.value
                                PhotosEmptyState(KliszaIcons.Lock, stringResource(error ?: R.string.private_locked),
                                    stringResource(R.string.private_unlock).takeIf { privateAccess != null },
                                    onAction = { privateAccess?.unlock() })
                            } else if (unavailable) PhotosEmptyState(KliszaIcons.Image, stringResource(R.string.album_unavailable))
                            else key(destination.screenshotSource, privateThumbnails) { showGrid(true) }
                        }
                    } else screens.SaveableStateProvider("gallery") {
                        var displayPicker by rememberSaveable { mutableStateOf(false) }
                        var reviewCache by rememberSaveable { mutableStateOf(false) }
                        fun reviewSuggestions() {
                            reviewCache = true
                            navigation.selectTab(GalleryTab.ALBUMS)
                        }
                        val displayWriteFailed = state.problem == OnboardingProblem.WRITE_SETTINGS && !state.sortWriteFailed &&
                            destination.tab == GalleryTab.ALBUMS
                        LaunchedEffect(displayWriteFailed) {
                            if (displayWriteFailed) notice.showSnackbar(settingsFailed)
                        }
                        if (displayPicker) AlbumsDisplayDialog(settings, { displayPicker = false }) { columns, list, sort ->
                            displayPicker = false
                            viewModel.setAlbumsDisplay(columns, list, sort)
                        }
                        GalleryShell(destination.tab, navigation::selectTab,
                            { navigation.open(GalleryScreen.SETTINGS) }, openCiemnia,
                            photos = { showGrid(destination.tab == GalleryTab.PHOTOS) },
                            albums = {
                                val catalog = albumsViewModel?.state?.collectAsStateWithLifecycle()?.value ?: AlbumsState(loading = false)
                                val suggestedIds = remember(suggestions) { suggestions.mapTo(mutableSetOf()) { it.albumId } }
                                val suggestedCards = remember(catalog.cards, suggestedIds) {
                                    catalog.cards.filter { it.hiddenScope == null && it.albumId in suggestedIds }
                                }
                                var writingSuggestions by remember { mutableStateOf(false) }
                                AlbumsTab(catalog, settings.albumColumns, settings.albumList, loadThumbnail,
                                    { albumsViewModel?.retry() }, navigation::openAlbum, { collection ->
                                        navigation.openCollection(collection)
                                        if (collection == Collection.PRIVATE) privateAccess?.unlock()
                                    },
                                    suggestion = if (cacheSuggestions != null && suggestedCards.isNotEmpty()) ({
                                        CacheSuggestionCard(suggestedCards, loadThumbnail, writingSuggestions, ::reviewSuggestions,
                                            onHide = {
                                                writingSuggestions = true
                                                scope.launch {
                                                    if (!cacheSuggestions.hide(suggestions)) notice.showSnackbar(cacheFailure)
                                                    writingSuggestions = false
                                                }
                                            }, onDismiss = {
                                                writingSuggestions = true
                                                scope.launch {
                                                    if (!cacheSuggestions.dismiss(suggestions)) notice.showSnackbar(cacheFailure)
                                                    writingSuggestions = false
                                                }
                                            })
                                    }) else null, onNewAlbum = addToAlbum?.newAlbum)
                                if (reviewCache && destination.tab == GalleryTab.ALBUMS && suggestedCards.isNotEmpty()) {
                                    CacheSuggestionReview(suggestedCards, loadThumbnail, { reviewCache = false }) {
                                        reviewCache = false
                                        navigation.openAlbum(it)
                                    }
                                }
                            },
                            indexProgress = {
                                if (state.access.canReadMedia) PhotosIndexProgress(state.index)
                                if (state.access.canReadMedia && suggestions.isNotEmpty() && destination.tab == GalleryTab.PHOTOS &&
                                    selectionSummary == null && viewer == null) CacheSuggestionBanner(::reviewSuggestions)
                            },
                            selection = selectionSummary, onClearSelection = { navigation.select(emptySet()) },
                            sort = currentGrid.sort, onSort = if (state.saving) null else { sort ->
                                navigation.clearStatsTimeline()
                                viewModel.setSort(sort)
                            },
                            selectionActions = selectionActions, notice = notice.takeIf { viewer == null },
                            onAlbumsDisplay = if (state.saving) null else ({ displayPicker = true }),
                            onStats = stats?.let { { navigation.open(GalleryScreen.STATS) } },
                            onCleaner = cleaner?.let { { navigation.open(GalleryScreen.CLEANER) } },
                            ciemnia = ciemniaState.indicator)
                    }
                }
                if (viewer != null) Viewer(currentGrid.items, viewer, viewerOpening, viewerAnchor::tile,
                    { navigation.back() }, navigation::viewMedia, navigation::toggleViewerChrome,
                    observeMetadata = photosViewModel?.let { it::viewerMetadata },
                    observeDetails = photosViewModel?.let { it::viewerDetails },
                    videoMuted = state.settings!!.videoMuted, onVideoMuted = viewModel::setVideoMuted.takeUnless { state.saving },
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
                    }, followSystemBars = followSystemBars)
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
