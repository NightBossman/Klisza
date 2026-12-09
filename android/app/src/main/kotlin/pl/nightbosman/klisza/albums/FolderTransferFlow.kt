package pl.nightbosman.klisza.albums

import android.app.Activity
import android.app.PendingIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.AlbumTransferPreview
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.model.AddToAlbumAction
import pl.nightbosman.klisza.core.model.PolishFormats

private data class FolderTransfer(val ids: Set<String>, val albumId: String, val name: String)
private data class MovePermission(val folder: FolderTransfer, val preview: AlbumTransferPreview,
    val requests: List<PendingIntent>, val index: Int = 0)

@Composable
internal fun rememberFolderTransfer(transfers: AlbumTransfers?, albums: AlbumsViewModel,
    notice: SnackbarHostState, defaultAction: AddToAlbumAction, onOpenAlbum: (String) -> Unit):
    ((Set<String>, String, String) -> Unit)? {
    if (transfers == null) return null
    var selection by remember { mutableStateOf<FolderTransfer?>(null) }
    var running by remember { mutableStateOf<Int?>(null) }
    var permission by remember { mutableStateOf<MovePermission?>(null) }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val haptics = rememberKliszaHaptics()
    val denied = stringResource(R.string.add_album_write_denied)
    val unavailable = stringResource(R.string.add_album_target_unavailable)
    val undoLabel = stringResource(R.string.add_album_undo)

    fun start(folder: FolderTransfer, preview: AlbumTransferPreview, move: Boolean) {
        running = if (move) R.string.add_album_moving else R.string.add_album_copying
        scope.launch {
            val result = try { transfers.execute(preview, move) } finally { running = null }
            if (result.completed > 0) albums.rememberAlbumTarget(folder.albumId)
            val count = PolishFormats.number()
            val message = buildList {
                if (result.completed > 0) add(resources.getString(
                    if (move) R.string.add_album_moved else R.string.add_album_copied,
                    count.format(result.completed), folder.name))
                if (result.duplicates > 0) add(resources.getQuantityString(R.plurals.add_album_skipped,
                    result.duplicates, count.format(result.duplicates)))
                if (result.noSpace) add(resources.getString(R.string.add_album_no_space))
                else if (result.failed > 0) add(resources.getQuantityString(R.plurals.add_album_failed,
                    result.failed, count.format(result.failed)))
            }.joinToString(" ")
            haptics.play(if (result.completed > 0) KliszaHaptic.CONFIRM else KliszaHaptic.REJECT)
            val undo = result.undo
            if (undo == null) {
                if (message.isNotEmpty()) notice.showSnackbar(PolishFormats.text(message))
            } else {
                val visuals = AlbumTransferNotice(PolishFormats.text(message), undoLabel) { onOpenAlbum(folder.albumId) }
                notice.currentSnackbarData?.dismiss()
                if (notice.showAlbumTransferNotice(visuals) == SnackbarResult.ActionPerformed) {
                    running = R.string.add_album_undoing
                    val restored = try { transfers.undo(undo) } finally { running = null }
                    haptics.play(if (restored.failed == 0) KliszaHaptic.CONFIRM else KliszaHaptic.REJECT)
                    val feedback = if (restored.failed == 0) resources.getString(R.string.add_album_undone)
                    else resources.getQuantityString(R.plurals.add_album_undo_failed, restored.failed,
                        count.format(restored.failed))
                    notice.showSnackbar(PolishFormats.text(feedback))
                }
            }
        }
    }

    fun transfer(folder: FolderTransfer, preview: AlbumTransferPreview, move: Boolean) {
        if (!move) {
            start(folder, preview, move = false)
            return
        }
        if (preview.moveBytes > preview.availableBytes || preview.transferable == 0) {
            start(folder, preview, move = true)
            return
        }
        running = R.string.add_album_moving
        scope.launch {
            val requests = transfers.writeRequests(preview)
            when {
                requests == null -> {
                    running = null
                    haptics.play(KliszaHaptic.REJECT)
                    notice.showSnackbar(denied)
                }
                requests.isEmpty() -> start(folder, preview, move = true)
                else -> permission = MovePermission(folder, preview, requests)
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val current = permission ?: return@rememberLauncherForActivityResult
        when {
            result.resultCode != Activity.RESULT_OK -> {
                permission = null
                running = null
                haptics.play(KliszaHaptic.REJECT)
                scope.launch { notice.showSnackbar(denied) }
            }
            current.index < current.requests.lastIndex -> permission = current.copy(index = current.index + 1)
            else -> {
                permission = null
                start(current.folder, current.preview, move = true)
            }
        }
    }
    LaunchedEffect(permission) {
        permission?.let { launcher.launch(IntentSenderRequest.Builder(it.requests[it.index]).build()) }
    }

    KliszaDialogPresence(selection) { folder, visible, onExited -> key(folder) {
        FolderTransferDialog(folder, transfers, onDismiss = { selection = null }, visible = visible, onExited = onExited,
            onTransfer = { preview, move ->
                selection = null
                transfer(folder, preview, move)
            })
    } }
    KliszaDialogPresence(running?.takeIf { permission == null }) { title, visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = {}, shape = KliszaShapes.dialog, confirmButton = {},
            onExited = onExited,
            title = { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) },
            text = { KliszaLoadingIndicator(Modifier.fillMaxWidth().height(KliszaSpacing.touchTarget)) })
    }
    return { ids, albumId, name ->
        if (running == null) {
            val folder = FolderTransfer(ids, albumId, name)
            if (defaultAction == AddToAlbumAction.ASK) selection = folder
            else {
                running = R.string.add_album_preparing
                scope.launch {
                    val preview = transfers.preview(ids, albumId)
                    if (preview == null) {
                        running = null
                        haptics.play(KliszaHaptic.REJECT)
                        notice.showSnackbar(unavailable)
                    } else transfer(folder, preview, move = defaultAction == AddToAlbumAction.MOVE)
                }
            }
        }
    }
}

@Composable
private fun FolderTransferDialog(folder: FolderTransfer, transfers: AlbumTransfers, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {},
    onTransfer: (AlbumTransferPreview, Boolean) -> Unit) {
    var loading by remember { mutableStateOf(true) }
    val preview by produceState<AlbumTransferPreview?>(null, folder) {
        value = transfers.preview(folder.ids, folder.albumId)
        loading = false
    }
    val prepared = preview
    val count = PolishFormats.number().format(folder.ids.size)
    val title = PolishFormats.text(pluralStringResource(R.plurals.add_album_confirm, folder.ids.size, count, folder.name))
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog,
        modifier = Modifier.testTag("add_album_confirm"), onExited = onExited,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            when {
                loading -> KliszaLoadingIndicator(Modifier.fillMaxWidth().height(KliszaSpacing.touchTarget))
                prepared == null -> Text(stringResource(R.string.add_album_target_unavailable), style = MaterialTheme.typography.bodyLarge)
                else -> FolderTransferDetails(prepared)
            }
        },
        confirmButton = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) }
                KliszaTextButton({ prepared?.let { onTransfer(it, false) } }, Modifier.testTag("add_album_copy"),
                    enabled = prepared != null && prepared.transferable > 0 && prepared.copyBytes <= prepared.availableBytes) {
                    Text(stringResource(R.string.add_album_copy))
                }
                KliszaButton({ prepared?.let { onTransfer(it, true) } }, Modifier.testTag("add_album_move"),
                    enabled = prepared != null && prepared.transferable > 0 && prepared.moveBytes <= prepared.availableBytes) {
                    Text(stringResource(R.string.add_album_move))
                }
            }
        })
}

@Composable
private fun FolderTransferDetails(preview: AlbumTransferPreview) {
    val count = PolishFormats.number()
    val style = MaterialTheme.typography.bodyLarge
    Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
        verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
        if (preview.alreadyInAlbum > 0) Text(PolishFormats.text(pluralStringResource(R.plurals.add_album_duplicates,
            preview.alreadyInAlbum, count.format(preview.alreadyInAlbum))), style = style)
        if (preview.repeatedInSelection > 0) Text(PolishFormats.text(pluralStringResource(R.plurals.add_album_repeated,
            preview.repeatedInSelection, count.format(preview.repeatedInSelection))), style = style)
        if (preview.unavailable > 0) Text(PolishFormats.text(pluralStringResource(R.plurals.add_album_unavailable,
            preview.unavailable, count.format(preview.unavailable))), style = style)
        if (preview.transferable > 0) {
            Text(stringResource(R.string.add_album_copy_space, PolishFormats.bytes(preview.copyBytes),
                PolishFormats.bytes(preview.availableBytes)), style = style)
            if (preview.moveBytes > 0) Text(stringResource(R.string.add_album_move_space,
                PolishFormats.bytes(preview.moveBytes)), style = style)
            if (preview.copyBytes > preview.availableBytes) Text(stringResource(R.string.add_album_no_space),
                color = MaterialTheme.colorScheme.error, style = style)
        }
    }
}
