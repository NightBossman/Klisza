package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.trashDayMs
import pl.nightbosman.klisza.core.designsystem.KliszaDialogPresence
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.files.DeleteTransferChoice
import pl.nightbosman.klisza.core.files.DeleteTransferReview
import pl.nightbosman.klisza.core.model.DeleteWarningLevel
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.ThumbnailRequest

@Composable
internal fun rememberMoveToTrash(coordinator: DeleteCoordinator?, notice: SnackbarHostState, retentionDays: Int?,
    warningLevel: DeleteWarningLevel, allFiles: Boolean, privateUnlocked: () -> Boolean,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
    expectedItems: ((Set<String>) -> Map<String, GridMediaItem>)? = null,
    onTransferQueued: (() -> Unit)? = null,
    confirmedAfterReceipt: Boolean = false,
    onMoved: (Set<String>) -> Unit): ((Set<String>) -> Unit)? {
    if (coordinator == null) return null
    return key(notice) {
        val scope = rememberCoroutineScope()
        val haptics = rememberKliszaHaptics()
        val success = stringResource(R.string.trash_moved)
        val partial = stringResource(R.string.trash_moved_partial)
        val failure = stringResource(R.string.trash_move_failed)
        val access = stringResource(R.string.trash_access_required)
        val undoLabel = stringResource(R.string.add_album_undo)
        val undoFailure = stringResource(R.string.trash_undo_failed)
        var writing by remember { mutableStateOf(false) }
        var pending by remember { mutableStateOf<Pair<TrashRequest, DeleteTransferReview>?>(null) }
        suspend fun doMove(request: TrashRequest, choice: DeleteTransferChoice, received: Set<String> = emptySet()) {
            val ids = if (choice == DeleteTransferChoice.RECEIVED_ONLY) received else request.ids
            writing = true
            val result = try {
                coordinator.moveToTrash(ids, retentionDays, trashDayMs, expectedItems = request.expected,
                    privateUnlocked = privateUnlocked, choice = choice)
            } finally { writing = false }
            val undo = result.undo
            if (undo == null) {
                haptics.play(KliszaHaptic.REJECT)
                notice.showSnackbar(failure)
            } else {
                haptics.play(KliszaHaptic.CONFIRM)
                if (choice == DeleteTransferChoice.AFTER_RECEIPT && undo.mediaIds.any { it !in received }) {
                    onTransferQueued?.invoke()
                }
                onMoved(undo.mediaIds)
                notice.currentSnackbarData?.dismiss()
                val message = if (result.failed == 0) success else partial
                if (notice.showSnackbar(message, undoLabel, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                    val restored = coordinator.undo(undo, privateUnlocked)
                    if (restored.failed != 0) notice.showSnackbar(undoFailure)
                }
            }
        }
        KliszaDialogPresence(pending) { (request, review), visible, onExited ->
            DeleteTransferSheet(review, request.ids.size, loadThumbnail,
                onDismiss = { pending = null }, visible = visible, onExited = onExited) { choice ->
                pending = null
                scope.launch { doMove(request, choice, review.received) }
            }
        }
        val move: (Set<String>) -> Unit = { ids ->
            if (!writing && pending == null && ids.isNotEmpty()) scope.launch {
                if (!allFiles) {
                    notice.showSnackbar(access)
                    return@launch
                }
                val request = TrashRequest(ids, expectedItems?.invoke(ids))
                writing = true
                val review = try {
                    coordinator.reviewDeletion(ids,
                        if (confirmedAfterReceipt) DeleteWarningLevel.ALL else warningLevel, privateUnlocked)
                } finally { writing = false }
                if (review == null) notice.showSnackbar(failure)
                else if (confirmedAfterReceipt) doMove(request, DeleteTransferChoice.AFTER_RECEIPT, review.received)
                else if (review.warnings.isEmpty()) doMove(request, DeleteTransferChoice.ANYWAY)
                else pending = request to review
            }
        }
        move
    }
}

private data class TrashRequest(val ids: Set<String>, val expected: Map<String, GridMediaItem>?)
