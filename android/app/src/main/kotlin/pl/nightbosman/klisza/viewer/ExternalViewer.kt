package pl.nightbosman.klisza.viewer

import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.BackButtonInset
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.AlbumsViewModel
import pl.nightbosman.klisza.albums.rememberAddToAlbum
import pl.nightbosman.klisza.albums.rememberAlbumRename
import pl.nightbosman.klisza.albums.rememberMoveToTrash
import pl.nightbosman.klisza.albums.rememberSetAlbumCover
import pl.nightbosman.klisza.ciemnia.CiemniaViewModel
import pl.nightbosman.klisza.ciemnia.rememberCiemniaSend
import pl.nightbosman.klisza.ciemnia.rememberTransferNotificationPermission
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.data.MediaDao
import pl.nightbosman.klisza.core.designsystem.KliszaLoadingIndicator
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.kliszaViewerColors
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.WatermarkSource
import pl.nightbosman.klisza.core.media.ThumbnailLoader
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaSort
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.navigation.ViewerState
import pl.nightbosman.klisza.onboarding.OnboardingUiState
import pl.nightbosman.klisza.photos.PhotosViewModel
import pl.nightbosman.klisza.rememberToggleFavorites
import pl.nightbosman.klisza.watermark.WatermarkRequest
import pl.nightbosman.klisza.watermark.rememberWatermarkFlow

private data class ExternalViewerLoaded(val media: ExternalMedia?, val pages: ExternalViewerPages? = null,
    val focusId: String? = null, val exhausted: Boolean = false)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExternalViewer(uri: Uri?, mime: String?, state: OnboardingUiState, dao: MediaDao,
    photos: PhotosViewModel, albums: AlbumsViewModel, thumbnails: ThumbnailLoader, transfers: AlbumTransfers,
    setVideoMuted: (Boolean) -> Unit, onClose: () -> Unit, onOpenAlbum: (String) -> Unit,
    ciemnia: CiemniaViewModel? = null, onOpenHub: () -> Unit = {}, followSystemBars: Boolean = false,
    activeSettings: AppSettings? = null, systemBars: @Composable (ViewerChrome?) -> Unit) {
    val context = LocalContext.current
    val unnamed = stringResource(R.string.viewer_external_element)
    val settings = activeSettings ?: state.settings ?: AppSettings()
    val sort = MediaSort(settings.sortField, settings.sortDirection)
    val accessAndSort by rememberUpdatedState(state.access to sort)
    val content by produceState<ExternalViewerLoaded?>(null, uri, mime) {
        val media = readExternalMedia(context, uri, mime, unnamed)
        val index = media?.indexKey
        if (media == null) {
            value = ExternalViewerLoaded(null, null)
        } else if (index == null) {
            val (access, currentSort) = accessAndSort
            val pages = withContext(Dispatchers.Default) {
                externalViewerPages(null, media.fallback, emptyList(), access, currentSort)
            }
            value = ExternalViewerLoaded(media, pages, focusId = pages.startId)
        } else {
            // Render the opened URI immediately while the surrounding album loads in the background.
            value = ExternalViewerLoaded(media, ExternalViewerPages(listOf(media.fallback), media.fallback.mediaId, indexed = false),
                focusId = media.fallback.mediaId)
            val albumFlow = dao.observeExternalAlbum(index.volume, index.id).catch { error ->
                if (error !is SQLiteException) throw error
                emit(emptyList())
            }
            val sortFlow = dao.observeExternalAlbumSort(index.volume, index.id).catch { error ->
                if (error !is SQLiteException) throw error
                emit(null)
            }.distinctUntilChanged()
            val optionsFlow = snapshotFlow { accessAndSort }.distinctUntilChanged()
            var seenIndexed = false
            combine(albumFlow, sortFlow, optionsFlow) { album, albumSort, (access, fallbackSort) ->
                val effectiveSort = MediaSort(albumSort?.sortField ?: fallbackSort.field,
                    albumSort?.sortDirection ?: fallbackSort.direction)
                val resolved = externalViewerPages(index, media.fallback, album, access, effectiveSort)
                val pages = if (resolved.indexed) {
                    seenIndexed = true
                    resolved
                } else if (seenIndexed) {
                    val remaining = effectiveSort.sorted(album.filter {
                        when (it.mediaType) {
                            MediaType.IMAGE -> access.images
                            MediaType.VIDEO -> access.videos
                        }
                    })
                    ExternalViewerPages(remaining, remaining.firstOrNull()?.mediaId.orEmpty(), indexed = true)
                } else resolved
                ExternalViewerLoaded(media, pages,
                    focusId = resolved.startId.takeIf { resolved.indexed || !seenIndexed },
                    exhausted = seenIndexed && pages.items.isEmpty())
            }.flowOn(Dispatchers.Default).collect { value = it }
        }
    }
    val pages = content?.pages
    val currentClose by rememberUpdatedState(onClose)
    LaunchedEffect(content?.exhausted) {
        if (content?.exhausted == true) currentClose()
    }
    var requestedChrome by rememberSaveable(uri) { mutableStateOf<ViewerChrome?>(null) }
    var currentPage by rememberSaveable(uri) { mutableStateOf<String?>(null) }
    var lastIndexedIndex by remember(uri) { mutableIntStateOf(0) }
    val chrome = requestedChrome ?: settings.viewerChrome
    systemBars(chrome.takeIf { pages != null })
    ReportDrawnWhen { content != null }
    Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        color = kliszaViewerColors().background, contentColor = kliszaViewerColors().content) {
        val notice = remember { SnackbarHostState() }
        val addToAlbum = rememberAddToAlbum(photos, albums, transfers, notice, settings, onOpenAlbum, thumbnails::load,
            allFiles = state.access.allFiles, onPrivateMove = onClose)?.open
        if (pages == null) {
            BackHandler(onBack = onClose)
            Box(Modifier.fillMaxSize().systemBarsPadding().padding(KliszaSpacing.screen)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (content == null) KliszaLoadingIndicator(Modifier.size(48.dp))
                    else Text(stringResource(R.string.viewer_external_unavailable), Modifier.testTag("viewer_external_error"),
                        textAlign = TextAlign.Center)
                }
                if (content != null) BackButton(onClose, Modifier.offset(x = -BackButtonInset),
                    contentColor = kliszaViewerColors().content)
            }
        } else key(uri) {
            val positions = remember(pages.items) {
                HashMap<String, Int>(pages.items.size * 2).apply {
                    for (i in pages.items.indices) this[pages.items[i].mediaId] = i
                }
            }
            val requestTransferNotifications = if (ciemnia?.canSendInBackground == true) rememberTransferNotificationPermission() else null
            val send = rememberCiemniaSend(ciemnia.takeIf { pages.indexed }, notice, onOpenHub, thumbnails::load)
            val openWatermark = rememberWatermarkFlow(notice)
            val favorite = rememberToggleFavorites(photos.takeIf { pages.indexed }, notice)
            val setCover = rememberSetAlbumCover(albums.takeIf { pages.indexed }, notice)
            val rename = rememberAlbumRename(transfers.names.takeIf { pages.indexed }, notice)
            val moveToTrash = rememberMoveToTrash(transfers.deleteCoordinator
                .takeIf { pages.indexed && !BenchmarkMediaSetup.isolated && state.access.canReadMedia },
                notice, settings.trashRetention, settings.deleteWarningLevel, state.access.allFiles,
                privateUnlocked = { false }, loadThumbnail = thumbnails::load,
                onTransferQueued = requestTransferNotifications) { }
            val focusId = content?.focusId
            val current = when {
                currentPage != null && currentPage in positions -> currentPage!!
                focusId != null && focusId in positions -> focusId
                pages.items.isNotEmpty() -> pages.items[lastIndexedIndex.coerceIn(0, pages.items.lastIndex)].mediaId
                else -> ""
            }
            val currentIndex = positions[current] ?: -1
            if (pages.indexed && currentIndex >= 0) SideEffect { lastIndexedIndex = currentIndex }
            val observeMetadata = remember(photos, pages.indexed) {
                if (pages.indexed) ({ id: String -> photos.viewerMetadata(id) }) else null
            }
            val observeDetails = remember(photos, pages.indexed) {
                if (pages.indexed) ({ id: String -> photos.viewerDetails(id) }) else null
            }
            Viewer(pages.items, ViewerState(current, chrome), opening = null, tile = { null },
                onClose = onClose, onPage = { id ->
                    currentPage = id
                    if (pages.indexed) positions[id]?.let { lastIndexedIndex = it }
                },
                onToggleChrome = { requestedChrome = if (chrome == ViewerChrome.VISIBLE) ViewerChrome.HIDDEN else ViewerChrome.VISIBLE },
                observeMetadata = observeMetadata,
                observeDetails = observeDetails,
                onOpen = photos::recordOpen.takeIf { pages.indexed },
                videoMuted = settings.videoMuted, onVideoMuted = setVideoMuted,
                loadVideoPosition = photos::videoPosition.takeIf { pages.indexed },
                saveVideoPosition = photos::saveVideoPosition.takeIf { pages.indexed },
                onToggleFavorite = favorite?.let { toggle -> { toggle(setOf(it)) } }, notice = notice,
                onAddToAlbum = addToAlbum?.takeIf { pages.indexed }?.let { open -> { open(listOf(it), null) } },
                onSetCover = setCover?.let { save -> { save(it, null) } },
                onRename = rename?.file,
                onTrash = moveToTrash?.let { move -> { move(setOf(it)) } },
                onSend = send?.let { add -> { add(listOf(it)) } },
                originalUri = focusId?.let { it to requireNotNull(content?.media).uri },
                onWatermark = { item, uri -> openWatermark(WatermarkRequest(listOf(WatermarkSource(uri, item.takenAt)))) },
                followSystemBars = followSystemBars,
                initialIndex = currentIndex,
                syncPageKey = if (pages.indexed) "indexed" else "fallback")
        }
    }
}
