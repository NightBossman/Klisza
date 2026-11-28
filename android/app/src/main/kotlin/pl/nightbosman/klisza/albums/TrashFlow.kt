package pl.nightbosman.klisza.albums

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.trashDayMs
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.model.GridMediaItem

@Composable
internal fun rememberMoveToTrash(coordinator: DeleteCoordinator?, notice: SnackbarHostState, retentionDays: Int?,
    allFiles: Boolean, privateUnlocked: () -> Boolean, expectedItems: ((Set<String>) -> Map<String, GridMediaItem>)? = null,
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
        val move: (Set<String>) -> Unit = { ids ->
            if (!writing && ids.isNotEmpty()) scope.launch {
                if (!allFiles) {
                    notice.showSnackbar(access)
                    return@launch
                }
                writing = true
                val result = try {
                    coordinator.moveToTrash(ids, retentionDays, trashDayMs,
                        expectedItems = expectedItems?.invoke(ids), privateUnlocked = privateUnlocked)
                } finally { writing = false }
                val undo = result.undo
                if (undo == null) {
                    haptics.play(KliszaHaptic.REJECT)
                    notice.showSnackbar(failure)
                } else {
                    haptics.play(KliszaHaptic.CONFIRM)
                    onMoved(ids)
                    notice.currentSnackbarData?.dismiss()
                    val message = if (result.failed == 0) success else partial
                    if (notice.showSnackbar(message, undoLabel, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        val restored = coordinator.undo(undo, privateUnlocked)
                        if (restored.failed != 0) notice.showSnackbar(undoFailure)
                    }
                }
            }
        }
        move
    }
}
