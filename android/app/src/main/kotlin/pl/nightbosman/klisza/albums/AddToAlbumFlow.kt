package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumTargetCard
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.photos.PhotosViewModel

internal const val FAVORITES_TARGET_ID = "favorites"

internal data class AddToAlbumTargets(
    val folders: List<AlbumTargetCard> = emptyList(),
    val favoritesCover: GridMediaItem? = null,
    val recent: List<String> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
)

internal class AddToAlbumRequest(items: List<GridMediaItem>, private val albumId: String?) {
    val mediaIds = items.mapTo(linkedSetOf()) { it.mediaId }
    val previews = items.take(3)
    val summary = SelectionSummary.from(items, mediaIds)
    private val source = items.firstOrNull()?.folder()?.takeIf { folder -> items.all { it.folder() == folder } }

    fun isCurrent(card: AlbumTargetCard): Boolean = if (albumId != null) card.albumId == albumId
        else source == (card.albumVolume to card.albumPath)

    private fun GridMediaItem.folder() = volumeName to path.substringBeforeLast('/', "")
        .let { if (it.isEmpty()) "" else "$it/" }
}

internal class AddToAlbumActions(val open: (List<GridMediaItem>, String?) -> Unit, val newAlbum: (() -> Unit)?)

@Composable
internal fun rememberAddToAlbum(photos: PhotosViewModel?, albums: AlbumsViewModel?, transfers: AlbumTransfers?, notice: SnackbarHostState,
    settings: AppSettings, onOpenAlbum: (String) -> Unit, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?): AddToAlbumActions? {
    if (photos == null || albums == null) return null
    var request by remember { mutableStateOf<AddToAlbumRequest?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = rememberKliszaHaptics()
    val resources = LocalResources.current
    val failed = stringResource(R.string.favorite_write_failed)
    val alreadyFavorite = stringResource(R.string.add_album_already_favorite)
    val undo = stringResource(R.string.add_album_undo)
    val startFolderTransfer = rememberFolderTransfer(transfers, albums, notice, settings.addToAlbumAction, onOpenAlbum)
    val newAlbum = if (transfers != null && startFolderTransfer != null)
        rememberNewAlbum(transfers, photos, settings, loadThumbnail, startFolderTransfer) else null
    request?.let { current ->
        val targets by albums.addTargets.collectAsStateWithLifecycle()
        AddToAlbumSheet(current, targets, loadThumbnail, onDismiss = { request = null }, onRetry = albums::retry,
            onFolder = startFolderTransfer?.let { start -> { folder, name ->
                request = null
                start(current.mediaIds, folder.albumId, name)
            } }, onNewAlbum = newAlbum?.let { open -> { request = null; open(current.mediaIds) } }) {
            request = null
            scope.launch {
                val addedAt = System.currentTimeMillis()
                val added = photos.addFavorites(current.mediaIds, addedAt)
                if (added == null) {
                    haptics.play(KliszaHaptic.REJECT)
                    notice.showSnackbar(failed)
                } else {
                    albums.rememberAlbumTarget(FAVORITES_TARGET_ID)
                    if (added.isEmpty()) {
                        notice.showSnackbar(alreadyFavorite)
                    } else {
                        haptics.play(KliszaHaptic.FAVORITE_ON)
                        val message = PolishFormats.text(resources.getString(R.string.add_album_favorites_added,
                            PolishFormats.number().format(added.size)))
                        if (notice.showSnackbar(message, undo, withDismissAction = true,
                                duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            val undone = photos.undoAddedFavorites(added, addedAt)
                            haptics.play(if (undone) KliszaHaptic.FAVORITE_OFF else KliszaHaptic.REJECT)
                            if (!undone) notice.showSnackbar(failed)
                        }
                    }
                }
            }
        }
    }
    return AddToAlbumActions(open = { items, albumId ->
        if (items.isNotEmpty()) request = AddToAlbumRequest(items, albumId)
    }, newAlbum = newAlbum?.let { open -> { open(emptySet()) } })
}
