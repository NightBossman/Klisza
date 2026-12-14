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
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.AlbumsViewModel
import pl.nightbosman.klisza.albums.rememberAddToAlbum
import pl.nightbosman.klisza.albums.rememberAlbumRename
import pl.nightbosman.klisza.albums.rememberSetAlbumCover
import pl.nightbosman.klisza.ciemnia.CiemniaViewModel
import pl.nightbosman.klisza.ciemnia.rememberCiemniaSend
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.data.MediaDao
import pl.nightbosman.klisza.core.designsystem.KliszaLoadingIndicator
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.WatermarkSource
import pl.nightbosman.klisza.core.media.ThumbnailLoader
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaSort
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.navigation.ViewerState
import pl.nightbosman.klisza.onboarding.OnboardingUiState
import pl.nightbosman.klisza.photos.PhotosViewModel
import pl.nightbosman.klisza.rememberToggleFavorites
import pl.nightbosman.klisza.watermark.WatermarkRequest
import pl.nightbosman.klisza.watermark.rememberWatermarkFlow

private data class ExternalViewerLoaded(val media: ExternalMedia?, val pages: ExternalViewerPages? = null)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExternalViewer(uri: Uri?, mime: String?, state: OnboardingUiState, dao: MediaDao,
    photos: PhotosViewModel, albums: AlbumsViewModel, thumbnails: ThumbnailLoader, transfers: AlbumTransfers,
    setVideoMuted: (Boolean) -> Unit, onClose: () -> Unit, onOpenAlbum: (String) -> Unit,
    ciemnia: CiemniaViewModel? = null, onOpenHub: () -> Unit = {}, followSystemBars: Boolean = false,
    systemBars: @Composable (ViewerChrome?) -> Unit) {
    val context = LocalContext.current
    val unnamed = stringResource(R.string.viewer_external_element)
    val settings = state.settings ?: AppSettings()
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
            value = ExternalViewerLoaded(media, pages)
        } else {
            // Render the opened URI immediately while the surrounding album loads in the background.
            value = ExternalViewerLoaded(media, ExternalViewerPages(listOf(media.fallback), media.fallback.mediaId, indexed = false))
            val albumFlow = dao.observeExternalAlbum(index.volume, index.id).catch { error ->
                if (error !is SQLiteException) throw error
                emit(emptyList())
            }
            val optionsFlow = snapshotFlow { accessAndSort }.distinctUntilChanged()
            combine(albumFlow, optionsFlow) { album, (access, currentSort) ->
                ExternalViewerLoaded(media, externalViewerPages(index, media.fallback, album, access, currentSort))
            }.flowOn(Dispatchers.Default).collect { value = it }
        }
    }
    val pages = content?.pages
    var requestedChrome by rememberSaveable { mutableStateOf<ViewerChrome?>(null) }
    var currentPage by rememberSaveable { mutableStateOf<String?>(null) }
    val chrome = requestedChrome ?: settings.viewerChrome
    systemBars(chrome.takeIf { pages != null })
    ReportDrawnWhen { content != null }
    Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        color = KliszaSpecialColors.viewerBackground, contentColor = KliszaSpecialColors.viewerContent) {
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
                    contentColor = KliszaSpecialColors.viewerContent)
            }
        } else key(uri) {
            val positions = remember(pages.items) {
                HashMap<String, Int>(pages.items.size * 2).apply {
                    for (i in pages.items.indices) this[pages.items[i].mediaId] = i
                }
            }
            val send = rememberCiemniaSend(ciemnia.takeIf { pages.indexed }, notice, onOpenHub, thumbnails::load)
            val openWatermark = rememberWatermarkFlow(notice)
            val favorite = rememberToggleFavorites(photos.takeIf { pages.indexed }, notice)
            val setCover = rememberSetAlbumCover(albums.takeIf { pages.indexed }, notice)
            val rename = rememberAlbumRename(transfers.names.takeIf { pages.indexed }, notice)
            val current = currentPage?.takeIf { it in positions } ?: pages.startId
            Viewer(pages.items, ViewerState(current, chrome), opening = null, tile = { null },
                onClose = onClose, onPage = { currentPage = it },
                onToggleChrome = { requestedChrome = if (chrome == ViewerChrome.VISIBLE) ViewerChrome.HIDDEN else ViewerChrome.VISIBLE },
                observeMetadata = photos::viewerMetadata.takeIf { pages.indexed },
                observeDetails = photos::viewerDetails.takeIf { pages.indexed },
                onOpen = photos::recordOpen.takeIf { pages.indexed },
                videoMuted = settings.videoMuted, onVideoMuted = setVideoMuted,
                loadVideoPosition = photos::videoPosition.takeIf { pages.indexed },
                saveVideoPosition = photos::saveVideoPosition.takeIf { pages.indexed },
                onToggleFavorite = favorite?.let { toggle -> { toggle(setOf(it)) } }, notice = notice,
                onAddToAlbum = addToAlbum?.takeIf { pages.indexed }?.let { open -> { open(listOf(it), null) } },
                onSetCover = setCover?.let { save -> { save(it, null) } },
                onRename = rename?.file,
                onSend = send?.let { add -> { add(listOf(it)) } },
                originalUri = pages.startId to requireNotNull(content?.media).uri,
                onWatermark = { item, uri -> openWatermark(WatermarkRequest(listOf(WatermarkSource(uri, item.takenAt)))) },
                followSystemBars = followSystemBars,
                initialIndex = positions[current] ?: -1,
                syncPageKey = pages.startId)
        }
    }
}
