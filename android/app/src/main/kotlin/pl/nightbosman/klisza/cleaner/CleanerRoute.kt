package pl.nightbosman.klisza.cleaner

import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.AlbumSnackbarHost
import pl.nightbosman.klisza.albums.rememberMoveToTrash
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.NavigationState
import pl.nightbosman.klisza.navigation.NavigationViewModel
import pl.nightbosman.klisza.navigation.ViewerState
import pl.nightbosman.klisza.photos.PhotosEmptyState
import pl.nightbosman.klisza.photos.PhotosViewModel
import pl.nightbosman.klisza.viewer.Viewer

private sealed interface CleanerRead {
    data object Loading : CleanerRead
    data object Failed : CleanerRead
    data class Ready(val snapshot: CleanerSnapshot) : CleanerRead
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CleanerRoute(cleaner: Cleaner, settings: AppSettings, albumName: String?, canReadMedia: Boolean,
    onGrantMedia: () -> Unit, coordinator: DeleteCoordinator?, allFiles: Boolean, onGrantFiles: () -> Unit,
    navigation: NavigationViewModel, destination: NavigationState, viewer: ViewerState?, photos: PhotosViewModel?,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, setVideoMuted: ((Boolean) -> Unit)?, onDensity: (GridDensity) -> Unit,
    onTransferQueued: (() -> Unit)?, followSystemBars: Boolean = false) {
    val albumId = destination.albumId
    var attempt by remember { mutableIntStateOf(0) }
    val flow = remember(cleaner, settings.cleanerLargeBytes, settings.cleanerUnopenedDays, settings.cleanerScreenshotDays,
        settings.cleanerTinyPx, albumId, attempt) {
        cleaner.observeResult(settings, albumId, attempt)
    }
    val read = if (canReadMedia) key(flow) {
        val initial = (flow as? SharedFlow<Result<CleanerSnapshot>>)?.replayCache?.lastOrNull()
        val latest = flow.collectAsStateWithLifecycle(initialValue = initial).value
        when {
            latest == null -> CleanerRead.Loading
            latest.isSuccess -> CleanerRead.Ready(latest.getOrThrow())
            else -> CleanerRead.Failed
        }
    } else null
    val snapshot = (read as? CleanerRead.Ready)?.snapshot
    val category = destination.cleanerCategory
    val result = snapshot?.categories?.firstOrNull { it.category == category }
    val itemsById = remember(result) {
        if (result == null) emptyMap()
        else {
            val map = HashMap<String, GridMediaItem>()
            for (group in result.groups) for (item in group.items) map[item.mediaId] = item
            map
        }
    }
    val selected = remember(result, itemsById, destination.selected) {
        if (result == null || destination.selected.isEmpty()) destination.selected
        else destination.selected.filterTo(HashSet(destination.selected.size * 2)) { it in itemsById }
    }
    LaunchedEffect(selected, destination.selected) {
        if (selected != destination.selected) navigation.select(selected)
    }
    val scroll = rememberLazyListState()
    val notice = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val actionFailed = stringResource(R.string.cleaner_action_failed)
    val moveToTrash = rememberMoveToTrash(coordinator, notice, settings.trashRetention, settings.deleteWarningLevel, allFiles,
        askFirst = false, privateUnlocked = { false }, loadThumbnail = loadThumbnail, expectedItems = { ids ->
            buildMap(ids.size) { for (id in ids) itemsById[id]?.let { put(id, it) } }
        }, onTransferQueued = onTransferQueued, onMoved = { ids ->
            if (navigation.state.value.cleanerCategory == category)
                navigation.select(navigation.state.value.selected - ids)
        })
    val ignore: (Set<String>) -> Unit = { ids ->
        if (category != null) scope.launch {
            try {
                cleaner.ignore(category, ids)
                if (navigation.state.value.cleanerCategory == category)
                    navigation.select(navigation.state.value.selected - ids)
            } catch (_: SQLiteException) {
                notice.showSnackbar(actionFailed)
            }
        }
    }
    val reveal: (String) -> Unit = { id ->
        scope.launch {
            val media = try { cleaner.albumFor(id) } catch (_: SQLiteException) { null }
            if (media != null && (albumId == null || media.albumId == albumId)) navigation.revealInGrid(id, media.albumId)
            else notice.showSnackbar(actionFailed)
        }
    }
    BackHandler(enabled = LocalOverlayActive.current) { navigation.back() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility))
            .then(if (viewer == null) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() })
            .testTag("cleaner_screen")) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = KliszaSpacing.unit),
                verticalAlignment = Alignment.CenterVertically) {
                BackButton({ navigation.back() })
                Column(Modifier.weight(1f).padding(horizontal = KliszaSpacing.unit)) {
                    Text(stringResource(category?.cleanerLabel ?: R.string.cleaner_title),
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    if (albumName != null) Text(albumName, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Box(Modifier.weight(1f)) {
                val contentKey = when (read) {
                    null -> "no_access"
                    CleanerRead.Loading -> "loading"
                    CleanerRead.Failed -> "failed"
                    is CleanerRead.Ready -> result?.category?.name ?: "overview"
                }
                KliszaSectionTransition(contentKey, Modifier.fillMaxSize()) { key ->
                    when {
                        key == "no_access" -> PhotosEmptyState(KliszaIcons.Lock, stringResource(R.string.onboarding_media_description),
                            stringResource(R.string.onboarding_grant), onGrantMedia)
                        key == "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            KliszaLoadingIndicator(Modifier.size(48.dp))
                        }
                        key == "failed" -> PhotosEmptyState(KliszaIcons.TriangleAlert, stringResource(R.string.cleaner_read_failed),
                            stringResource(R.string.onboarding_retry), { attempt++ })
                        else -> {
                            val ready = read as? CleanerRead.Ready
                            val cat = ready?.snapshot?.categories?.firstOrNull { it.category.name == key }
                            if (cat == null && ready != null) {
                                CleanerOverview(ready.snapshot, scroll, loadThumbnail, navigation::openCleanerCategory)
                            } else if (cat != null) {
                                CleanerCategoryContent(cat, selected, loadThumbnail, navigation::select,
                                    open = { item, group ->
                                        navigation.openCleanerViewer(item.mediaId, group.keeper?.mediaId, settings.viewerChrome)
                                    }, ignore = ignore, reveal = reveal, move = moveToTrash,
                                    allFiles = allFiles, onGrantFiles = onGrantFiles, settings = settings,
                                    onDensity = onDensity, active = viewer == null)
                            }
                        }
                    }
                }
                if (viewer == null) AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter))
            }
        }
        if (viewer != null) {
            val items = if (destination.cleanerGroup == null) {
                val itemFlow = remember(cleaner, viewer.mediaId, albumId) {
                    cleaner.observeVisibleItem(viewer.mediaId)
                        .map { entry -> listOfNotNull(entry?.takeIf { albumId == null || albumId == it.albumId }?.item) }
                        .catch { if (it !is SQLiteException) throw it else emit(emptyList()) }
                }
                key(itemFlow) { itemFlow.collectAsStateWithLifecycle(initialValue = null).value }
            } else if (snapshot != null) {
                result?.groups?.firstOrNull { it.keeper?.mediaId == destination.cleanerGroup }?.items.orEmpty()
            } else null
            LaunchedEffect(items, viewer.mediaId) {
                if (items != null && items.none { it.mediaId == viewer.mediaId }) navigation.back()
            }
            if (items?.any { it.mediaId == viewer.mediaId } == true)
                Viewer(items, viewer, null, { null }, { navigation.back() }, navigation::viewMedia,
                    navigation::toggleViewerChrome, observeMetadata = photos?.let { it::viewerMetadata },
                    observeDetails = photos?.let { it::viewerDetails }, videoMuted = settings.videoMuted, onVideoMuted = setVideoMuted,
                    loadVideoPosition = photos?.let { it::videoPosition }, saveVideoPosition = photos?.let { it::saveVideoPosition },
                    onOpen = photos?.let { it::recordOpen }, followSystemBars = followSystemBars)
        }
    }
}
