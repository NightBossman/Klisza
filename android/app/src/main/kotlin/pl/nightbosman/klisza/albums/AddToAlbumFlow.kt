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
import pl.nightbosman.klisza.core.designsystem.KliszaDialogPresence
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
    settings: AppSettings, onOpenAlbum: (String) -> Unit, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
    fromPrivate: Boolean = false, privateAccess: PrivateAlbumAccess? = null, allFiles: Boolean = false,
    onPrivateMove: () -> Unit = {}): AddToAlbumActions? {
    if (photos == null || albums == null) return null
    var request by remember(fromPrivate, privateAccess?.unlocked) { mutableStateOf<AddToAlbumRequest?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = rememberKliszaHaptics()
    val resources = LocalResources.current
    val failed = stringResource(R.string.favorite_write_failed)
    val alreadyFavorite = stringResource(R.string.add_album_already_favorite)
    val undo = stringResource(R.string.add_album_undo)
    val ordinaryTransfer = rememberFolderTransfer(transfers, albums, notice, settings.addToAlbumAction, onOpenAlbum)
    val needsAccess = stringResource(R.string.private_move_access)
    var movingPrivate by remember { mutableStateOf(false) }
    fun movePrivate(ids: Set<String>, targetId: String?, targetName: String = "") {
        val album = transfers?.privateAlbum ?: return
        if (movingPrivate) return
        movingPrivate = true
        scope.launch {
            try {
                if (!allFiles) {
                    notice.showSnackbar(needsAccess)
                    return@launch
                }
                val result = if (targetId == null) album.add(ids)
                    else album.takeOut(ids, targetId) { privateAccess?.unlocked == true }
                if (result.completed > 0) {
                    if (targetId != null) albums.rememberAlbumTarget(targetId)
                    onPrivateMove()
                    haptics.play(KliszaHaptic.CONFIRM)
                }
                if (result.failed > 0) haptics.play(KliszaHaptic.REJECT)
                val count = PolishFormats.number()
                val message = buildList {
                    if (result.completed > 0) add(if (targetId == null) {
                        resources.getString(R.string.private_added, count.format(result.completed))
                    } else resources.getString(R.string.private_take_out_result, targetName, count.format(result.completed)))
                    if (result.failed > 0) add(resources.getString(R.string.private_move_failed, count.format(result.failed)))
                }.joinToString(" ")
                if (message.isNotEmpty()) notice.showSnackbar(PolishFormats.text(message))
            } finally {
                movingPrivate = false
            }
        }
    }
    val startFolderTransfer = if (fromPrivate && transfers != null) {
        { ids: Set<String>, id: String, name: String -> movePrivate(ids, id, name) }
    } else ordinaryTransfer
    val newAlbum = if (transfers != null && startFolderTransfer != null)
        rememberNewAlbum(transfers, photos, settings, loadThumbnail, startFolderTransfer) else null
    KliszaDialogPresence(request) { current, visible, onExited ->
        val targets by albums.addTargets.collectAsStateWithLifecycle()
        AddToAlbumSheet(current, targets, loadThumbnail, onDismiss = { request = null }, onRetry = albums::retry,
            onFolder = startFolderTransfer?.let { start -> { folder, name ->
                request = null
                start(current.mediaIds, folder.albumId, name)
            } }, onNewAlbum = newAlbum?.let { open -> { request = null; open(current.mediaIds) } },
            onPrivate = if (transfers != null && !fromPrivate) ({
                request = null
                movePrivate(current.mediaIds, null)
            }) else null, fromPrivate = fromPrivate, visible = visible, onExited = onExited) {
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
        if (items.isNotEmpty() && !movingPrivate) request = AddToAlbumRequest(items, albumId)
    }, newAlbum = newAlbum?.let { open -> { open(emptySet()) } })
}
