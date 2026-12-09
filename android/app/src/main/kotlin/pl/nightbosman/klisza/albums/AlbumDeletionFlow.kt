package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.trashDayMs
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.AlbumDeletionPreview
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.files.DeleteTransferChoice
import pl.nightbosman.klisza.core.files.DeleteTransferReview
import pl.nightbosman.klisza.core.model.DeleteWarningLevel
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.ThumbnailRequest

@Composable
internal fun rememberDeleteAlbum(coordinator: DeleteCoordinator?, albumId: String?, showHidden: Boolean,
    retentionDays: Int?, warningLevel: DeleteWarningLevel, allFiles: Boolean, scope: CoroutineScope, notice: SnackbarHostState,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onTransferQueued: (() -> Unit)?,
    onHide: () -> Unit, onCompleted: () -> Unit): (() -> Unit)? {
    if (coordinator == null || albumId == null) return null
    var preview by remember { mutableStateOf<AlbumDeletionPreview?>(null) }
    var review by remember { mutableStateOf<Pair<AlbumDeletionPreview, DeleteTransferReview>?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var total by remember { mutableStateOf<Int?>(null) }
    val progress = remember { MutableStateFlow(0) }
    val stop = remember { AtomicBoolean(false) }
    var stopping by remember { mutableStateOf(false) }
    val haptics = rememberKliszaHaptics()
    val access = stringResource(R.string.trash_access_required)
    val stale = stringResource(R.string.album_delete_changed)
    val partial = stringResource(R.string.trash_moved_partial)
    val failure = stringResource(R.string.trash_move_failed)
    val interrupted = stringResource(R.string.album_delete_interrupted)
    val stopped = stringResource(R.string.album_delete_stopped)
    val folderKept = stringResource(R.string.album_delete_kept_after_change)
    val contentsMoved = stringResource(R.string.album_delete_contents_moved)
    val moved = stringResource(R.string.trash_moved)
    val done = stringResource(R.string.album_delete_done)
    val undo = stringResource(R.string.add_album_undo)
    val undoFailed = stringResource(R.string.trash_undo_failed)
    fun execute(plan: AlbumDeletionPreview, choice: DeleteTransferChoice, received: Set<String> = emptySet()) {
        stop.set(false)
        stopping = false
        progress.value = 0
        total = if (choice == DeleteTransferChoice.RECEIVED_ONLY) received.size else plan.count
        scope.launch {
            val result = try {
                coordinator.deleteAlbum(plan, retentionDays, trashDayMs, stop::get, choice, received) { progress.value = it }
            } finally {
                total = null
            }
            val message = when {
                result == null -> stale
                result.resumable -> interrupted
                result.stopped -> stopped
                result.failed > 0 && result.moved == 0 -> failure
                result.failed > 0 -> partial
                result.keptFolder -> folderKept
                choice == DeleteTransferChoice.RECEIVED_ONLY -> moved
                !plan.removesFolder -> contentsMoved
                else -> done
            }
            val completed = result != null && !result.resumable && !result.stopped && result.failed == 0
            if (choice == DeleteTransferChoice.AFTER_RECEIPT && plan.unreceived > 0 && (result?.moved ?: 0) > 0) {
                onTransferQueued?.invoke()
            }
            haptics.play(if (completed || (result?.moved ?: 0) > 0) KliszaHaptic.CONFIRM else KliszaHaptic.REJECT)
            if (completed && choice != DeleteTransferChoice.RECEIVED_ONLY) onCompleted()
            val action = result?.takeUnless { it.resumable }?.undo
            notice.currentSnackbarData?.dismiss()
            if (notice.showSnackbar(message, undo.takeIf { action != null }, duration = SnackbarDuration.Long) ==
                SnackbarResult.ActionPerformed && action != null && coordinator.undo(action).failed > 0) {
                notice.showSnackbar(undoFailed)
            }
        }
    }
    KliszaDialogPresence(preview) { plan, visible, onExited ->
        ConfirmAlbumDeletion(plan, retentionDays, { preview = null }, onHide = { preview = null; onHide() },
            visible = visible, onExited = onExited) {
            preview = null
            preparing = true
            scope.launch {
                val transfers = try {
                    coordinator.reviewDeletion(plan.mediaIds, warningLevel)
                } finally { preparing = false }
                if (transfers == null) notice.showSnackbar(stale)
                else if (transfers.warnings.isEmpty()) execute(plan, DeleteTransferChoice.ANYWAY)
                else review = plan to transfers
            }
        }
    }
    KliszaDialogPresence(review) { (plan, transfers), visible, onExited ->
        DeleteTransferSheet(transfers, plan.count, loadThumbnail, onDismiss = { review = null },
            visible = visible, onExited = onExited) { choice ->
            review = null
            execute(plan, choice, transfers.received)
        }
    }
    KliszaDialogPresence(total) { count, visible, onExited ->
        val current by progress.collectAsState()
        AlbumDeletionProgress(current, count, stopping, visible = visible, onExited = onExited) {
            stop.set(true)
            stopping = true
        }
    }
    return {
        if (!preparing && total == null && review == null) {
            preparing = true
            scope.launch {
                try {
                    if (allFiles) preview = coordinator.previewAlbumDeletion(albumId, showHidden)
                } finally {
                    preparing = false
                }
                if (preview == null) {
                    haptics.play(KliszaHaptic.REJECT)
                    notice.showSnackbar(if (allFiles) stale else access)
                }
            }
        }
    }
}

@Composable
private fun ConfirmAlbumDeletion(plan: AlbumDeletionPreview, retentionDays: Int?, onDismiss: () -> Unit,
    onHide: () -> Unit, visible: Boolean = true, onExited: () -> Unit = {}, onConfirm: () -> Unit) {
    val number = PolishFormats.number()
    val retention = when (retentionDays) {
        null -> stringResource(R.string.album_delete_retention_never)
        1 -> stringResource(R.string.album_delete_retention_one)
        else -> stringResource(R.string.album_delete_retention_days, number.format(retentionDays))
    }
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog,
        modifier = Modifier.testTag("album_delete_dialog"), onExited = onExited,
        title = { Text(stringResource(R.string.album_delete_title, albumTitle(plan.album))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(PolishFormats.text(pluralStringResource(R.plurals.album_delete_summary, plan.count,
                    number.format(plan.count), PolishFormats.bytes(plan.bytes))))
                Text(retention)
                if (plan.unreceived > 0) {
                    Text(PolishFormats.text(pluralStringResource(R.plurals.album_delete_unreceived,
                        plan.unreceived, number.format(plan.unreceived))))
                }
                Text(stringResource(when {
                    plan.album.folderClass == FolderClass.SYSTEM || plan.album.folderClass == FolderClass.APP ->
                        R.string.album_delete_keep_managed
                    plan.hasOtherFiles -> R.string.album_delete_keep_other
                    else -> R.string.album_delete_remove_folder
                }))
                if (plan.album.folderClass == FolderClass.APP) {
                    KliszaTextButton(onHide, Modifier.testTag("album_delete_hide")) {
                        Text(stringResource(R.string.album_delete_hide))
                    }
                }
            }
        },
        confirmButton = {
            KliszaTextButton(onConfirm, Modifier.testTag("album_delete_confirm")) {
                Text(stringResource(R.string.album_delete_action), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) } })
}

@Composable
private fun AlbumDeletionProgress(current: Int, total: Int, stopping: Boolean,
    visible: Boolean = true, onExited: () -> Unit = {}, onStop: () -> Unit) {
    val number = PolishFormats.number()
    KliszaAlertDialog(visible = visible, onDismissRequest = {}, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.album_delete_progress)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(progress = { current.toFloat() / total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.album_delete_progress_count, number.format(current), number.format(total)),
                    Modifier.testTag("album_delete_progress_count"))
            }
        },
        confirmButton = {
            KliszaTextButton(onStop, enabled = !stopping) {
                Text(stringResource(if (stopping) R.string.album_delete_stopping else R.string.album_delete_stop))
            }
        })
}
