package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.files.CreateAlbumResult
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.PhotosTab
import pl.nightbosman.klisza.photos.PhotosViewModel

@Composable
internal fun rememberNewAlbum(transfers: AlbumTransfers, photos: PhotosViewModel, settings: AppSettings,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onAdd: (Set<String>, String, String) -> Unit):
    (Set<String>) -> Unit {
    var sourceIds by remember { mutableStateOf<Set<String>?>(null) }
    var pickFor by remember { mutableStateOf<AlbumEntity?>(null) }
    KliszaDialogPresence(sourceIds) { ids, visible, onExited ->
        NewAlbumDialog(transfers, onDismiss = { sourceIds = null }, visible = visible, onExited = onExited) { album ->
            sourceIds = null
            if (ids.isEmpty()) pickFor = album else onAdd(ids, album.albumId, album.name)
        }
    }
    KliszaDialogPresence(pickFor) { album, visible, onExited ->
        NewAlbumMediaPicker(album, photos, settings, loadThumbnail, onDismiss = { pickFor = null },
            visible = visible, onExited = onExited) { ids ->
            pickFor = null
            onAdd(ids, album.albumId, album.name)
        }
    }
    return { sourceIds = it }
}

@Composable
private fun NewAlbumDialog(transfers: AlbumTransfers, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onCreated: (AlbumEntity) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var failure by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val folderName = visibleFolderName(name)
    val invalid = folderNameError(folderName)
    val error = failure ?: invalid?.label()?.takeIf { attempted || name.isNotEmpty() }
    val cancel = { if (!saving) onDismiss() }
    KliszaAlertDialog(visible = visible, onDismissRequest = cancel, shape = KliszaShapes.dialog,
        modifier = Modifier.testTag("new_album_dialog"), onExited = onExited,
        title = { Text(stringResource(R.string.new_album), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
                verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                OutlinedTextField(name, { name = it; failure = null }, Modifier.fillMaxWidth().testTag("new_album_name"),
                    label = { Text(stringResource(R.string.new_album_name)) }, enabled = !saving, singleLine = true,
                    isError = error != null, supportingText = {
                        if (error != null) Text(stringResource(error))
                        else if (name != folderName) Text(stringResource(R.string.new_album_dot_name, folderName))
                    })
            }
        },
        dismissButton = { KliszaTextButton(cancel, enabled = !saving) { Text(stringResource(R.string.add_album_cancel)) } },
        confirmButton = {
            KliszaButton({
                attempted = true
                if (invalid == null && !saving) {
                    saving = true
                    scope.launch {
                        val result = try { transfers.createAlbum(name) } finally { saving = false }
                        when (result) {
                            is CreateAlbumResult.Created -> onCreated(result.album)
                            CreateAlbumResult.NameTaken -> failure = R.string.new_album_name_taken
                            CreateAlbumResult.Failed -> failure = R.string.new_album_failed
                        }
                    }
                }
            }, Modifier.testTag("new_album_create"), enabled = !saving) { Text(stringResource(R.string.new_album_create)) }
        })
}

@Composable
private fun NewAlbumMediaPicker(album: AlbumEntity, photos: PhotosViewModel, settings: AppSettings,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onAdd: (Set<String>) -> Unit) {
    val grid by photos.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val available = remember(grid.items, grid.layout, selected) {
        if (selected.isEmpty()) emptySet()
        else {
            val positions = grid.layout?.positions
            if (positions != null) selected.filterTo(linkedSetOf()) { it in positions }
            else grid.items.filter { it.mediaId in selected }.mapTo(linkedSetOf()) { it.mediaId }
        }
    }
    KliszaBottomSheet(visible = visible, onDismissRequest = onDismiss, onExited = onExited) {
        Column(Modifier.fillMaxHeight(.9f).testTag("new_album_media_picker")) {
            Text(stringResource(R.string.new_album_pick, album.name), Modifier.padding(horizontal = KliszaSpacing.screen),
                style = MaterialTheme.typography.titleLarge)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val peek = LocalThumbnailPeek.current
                val pickItem: (pl.nightbosman.klisza.core.model.GridMediaItem, Bitmap?) -> Unit = remember {
                    { item, _ -> selected = selected + item.mediaId }
                }
                PhotosTab(grid, loadThumbnail = loadThumbnail, onRetry = photos::retry, density = settings.gridDensity,
                    sparseBadges = settings.sparseBadges, selected = selected, onSelection = { selected = it },
                    onOpen = pickItem, peekThumbnail = peek, peekBestThumbnail = peek)
            }
            FlowRow(Modifier.fillMaxWidth().padding(KliszaSpacing.screen), horizontalArrangement = Arrangement.End) {
                KliszaTextButton(onDismiss) { Text(stringResource(R.string.onboarding_skip)) }
                KliszaButton({ onAdd(available) }, Modifier.testTag("new_album_add_selected"), enabled = available.isNotEmpty()) {
                    Text(stringResource(R.string.add_to_album))
                }
            }
        }
    }
}

internal fun FolderNameError.label(file: Boolean = false) = when (this) {
    FolderNameError.EMPTY -> if (file) R.string.rename_file_name_empty else R.string.new_album_name_empty
    FolderNameError.INVALID_CHARACTERS -> if (file) R.string.rename_file_name_characters else R.string.new_album_name_characters
    FolderNameError.RESERVED -> R.string.new_album_name_reserved
    FolderNameError.INVALID_ENDING -> R.string.new_album_name_ending
    FolderNameError.TOO_LONG -> if (file) R.string.rename_file_name_long else R.string.new_album_name_long
}
