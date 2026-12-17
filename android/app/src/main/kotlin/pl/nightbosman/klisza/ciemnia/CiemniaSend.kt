package pl.nightbosman.klisza.ciemnia

import android.content.res.Resources
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.CoverImage
import pl.nightbosman.klisza.core.data.EnqueueResult
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Lock
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.QueueMode
import pl.nightbosman.klisza.core.model.ThumbnailRequest

@Composable
internal fun rememberSendMissingArchive(model: CiemniaViewModel?, notice: SnackbarHostState, onOpenHub: () -> Unit,
    onTransferQueued: (() -> Unit)?): ((String) -> Unit)? {
    if (model?.canEnqueue != true) return null
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val hubLabel = stringResource(R.string.ciemnia_open_hub)
    val empty = stringResource(R.string.album_archive_empty)
    val failed = stringResource(R.string.ciemnia_queue_write_failed)
    val openHub by rememberUpdatedState(onOpenHub)
    val queuedCallback by rememberUpdatedState(onTransferQueued)
    return remember(model, notice, scope, resources, hubLabel, empty, failed) {
        { albumId ->
            scope.launch {
                when (val result = try { model.enqueueMissingArchive(albumId) } catch (_: SQLiteException) { null }) {
                    is EnqueueResult.Added -> {
                        queuedCallback?.invoke()
                        if (notice.showSendNotice(model.state.value, result, resources, hubLabel)) openHub()
                    }
                    EnqueueResult.Empty -> notice.showSnackbar(empty)
                    else -> notice.showSnackbar(failed)
                }
            }
        }
    }
}

/** Says the batch is being sent only when it goes out at once; a manual queue or an earlier batch means it waits. */
private suspend fun SnackbarHostState.showSendNotice(state: CiemniaState, result: EnqueueResult.Added,
    resources: Resources, hubLabel: String): Boolean {
    if (!state.sendNotice) return false
    val sendsNow = state.queueMode == QueueMode.IMMEDIATE && !result.queuedBehind
    val count = PolishFormats.number().format(result.itemCount)
    val message = PolishFormats.text(resources.getQuantityString(
        if (sendsNow) R.plurals.ciemnia_send_started else R.plurals.ciemnia_queue_added, result.itemCount, count))
    return showSnackbar(message, hubLabel, withDismissAction = true,
        duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed
}

private data class PrivateSendReview(val items: List<GridMediaItem>, val privateIds: Set<String>)

@Composable
internal fun rememberCiemniaSend(model: CiemniaViewModel?, notice: SnackbarHostState, onOpenHub: () -> Unit,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, privateUnlocked: () -> Boolean = { false }):
    ((List<GridMediaItem>) -> Unit)? {
    if (model?.canEnqueue != true) return null
    val scope = rememberCoroutineScope()
    val requestNotifications = if (model.canSendInBackground) rememberTransferNotificationPermission() else null
    val resources = LocalResources.current
    val openHub by rememberUpdatedState(onOpenHub)
    val unlocked by rememberUpdatedState(privateUnlocked)
    val hubLabel = stringResource(R.string.ciemnia_open_hub)
    val empty = stringResource(R.string.ciemnia_queue_empty_selection)
    val failed = stringResource(R.string.ciemnia_queue_write_failed)
    var review by remember(notice) { mutableStateOf<PrivateSendReview?>(null) }
    var saving by remember(notice) { mutableStateOf(false) }
    fun enqueue(items: List<GridMediaItem>, approved: Set<String> = emptySet(), omit: Boolean = false) {
        if (saving || items.isEmpty() || (approved.isNotEmpty() && !unlocked())) return
        saving = true
        review = null
        scope.launch {
            val result = try {
                model.enqueue(items.map { it.mediaId }, approved, omit)
            } catch (_: SQLiteException) {
                null
            } finally {
                saving = false
            }
            when (result) {
                is EnqueueResult.ReviewPrivate -> review = PrivateSendReview(items, result.mediaIds)
                is EnqueueResult.Added -> {
                    requestNotifications?.invoke()
                    if (notice.showSendNotice(model.state.value, result, resources, hubLabel)) openHub()
                }
                EnqueueResult.Empty -> if (!omit) notice.showSnackbar(empty)
                null -> notice.showSnackbar(failed)
            }
        }
    }

    KliszaDialogPresence(review) { request, visible, onExited ->
        val canConfirm = unlocked()
        PrivateSendDialog(request.privateIds.size,
            request.items.filter { canConfirm && it.mediaId in request.privateIds },
            loadThumbnail, onDismiss = { review = null }, onOmit = { enqueue(request.items, omit = true) },
            onConfirm = if (canConfirm) ({ enqueue(request.items, request.privateIds) }) else null,
            visible = visible, onExited = onExited)
    }
    val enqueueRef by rememberUpdatedState<(List<GridMediaItem>) -> Unit> { enqueue(it) }
    return remember(model, notice) { { enqueueRef(it) } }
}

@Composable
private fun PrivateSendDialog(count: Int, previews: List<GridMediaItem>,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onDismiss: () -> Unit, onOmit: () -> Unit,
    onConfirm: (() -> Unit)?, visible: Boolean = true, onExited: () -> Unit = {}) {
    val number = PolishFormats.number().format(count)
    val message = PolishFormats.text(androidx.compose.ui.res.pluralStringResource(R.plurals.ciemnia_private_count, count, number))
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.ciemnia_send_to)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
                Text(message)
                if (previews.isNotEmpty()) Row(
                    Modifier.horizontalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
                        .semantics { hideFromAccessibility() },
                    horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                ) {
                    previews.take(6).forEachIndexed { index, item ->
                        CoverImage(item, Modifier.size(48.dp), KliszaShapes.chip, KliszaIcons.Lock, loadThumbnail) {
                            if (index == 5 && count > 6) Surface(Modifier.align(Alignment.BottomEnd),
                                color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                                Text(stringResource(R.string.ciemnia_private_more, PolishFormats.number().format(count - 6)))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            KliszaButton(onOmit, Modifier.testTag("ciemnia_omit_private")) {
                Text(stringResource(R.string.ciemnia_omit_private))
            }
        },
        dismissButton = {
            FlowRow(horizontalArrangement = Arrangement.End) {
                KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) }
                if (onConfirm != null) KliszaTextButton(onConfirm, Modifier.testTag("ciemnia_include_private")) {
                    Text(stringResource(R.string.ciemnia_include_private))
                }
            }
        })
}
