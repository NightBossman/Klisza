package pl.nightbosman.klisza.ciemnia

import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.CoverImage
import pl.nightbosman.klisza.core.data.HubBatch
import pl.nightbosman.klisza.core.data.HubTransferEntry
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.Image
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Lock
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.QueueMode
import pl.nightbosman.klisza.core.model.ReceiptVia
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

/** The Hub itself and the two pages its menu and history button open. */
internal enum class HubPage { MAIN, QUEUE, HISTORY }

internal const val HUB_HISTORY_PREVIEW = 4

internal fun LazyListScope.ciemniaBatches(
    page: HubPage, batches: List<HubBatch>, state: CiemniaState, model: CiemniaViewModel, expanded: String?,
    entries: List<HubTransferEntry>, onExpand: (String?) -> Unit, onCancel: (String) -> Unit,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onReveal: (String, String?, Boolean) -> Unit,
    onShowHistory: () -> Unit, errors: LazyListScope.() -> Unit,
) {
    val activeBatchId = state.activeBatchId ?: state.batchProgress?.batchId
    val active = batches.firstOrNull { it.batch.batchId == activeBatchId && it.batch.finishedAtMs == null }
    val pending = batches.filter { it.batch.finishedAtMs == null && it != active }
    val history = batches.filter { it.batch.finishedAtMs != null }.sortedByDescending { it.batch.finishedAtMs }
    fun batch(summary: HubBatch, progress: StateFlow<BatchProgress?>? = null) =
        hubBatch(summary, progress, state, model, expanded, entries, onExpand, onCancel, loadThumbnail, onReveal)
    when (page) {
        HubPage.MAIN -> {
            item("sending_heading") {
                Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    HubHeading(R.string.ciemnia_hub_active)
                    if (active == null) Text(stringResource(R.string.ciemnia_hub_empty_active))
                }
            }
            if (active != null) batch(active, model.batchProgress)
            errors()
            item("history_heading") {
                Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    HubHeading(R.string.ciemnia_hub_history)
                    if (history.isEmpty()) Text(stringResource(R.string.ciemnia_hub_empty_history))
                }
            }
            history.take(HUB_HISTORY_PREVIEW).forEach { batch(it) }
            if (history.size > HUB_HISTORY_PREVIEW) item("history_all") {
                KliszaTextButton(onShowHistory, Modifier.testTag("ciemnia_history_all")) {
                    Text(stringResource(R.string.ciemnia_hub_history_all))
                }
            }
        }
        HubPage.QUEUE -> {
            item("queue_settings") {
                Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    QueueModeChoices(state.queueMode, model::setQueueMode)
                    if (state.queueSettingsFailed) PairingMessage(R.string.ciemnia_queue_settings_failed)
                    if (state.queueMode == QueueMode.MANUAL && pending.any { it.batch.state != TransferState.PAUSED }) {
                        KliszaButton(model::requestQueue, enabled = state.device != null && model.canSendInBackground) {
                            Text(stringResource(R.string.ciemnia_hub_send_queue))
                        }
                    }
                    if (pending.isEmpty()) Text(stringResource(R.string.ciemnia_hub_empty_queue))
                }
            }
            pending.forEach { batch(it) }
        }
        HubPage.HISTORY -> {
            if (history.isEmpty()) item("history_empty") { Text(stringResource(R.string.ciemnia_hub_empty_history)) }
            history.forEach { batch(it) }
        }
    }
}

private fun LazyListScope.hubBatch(
    summary: HubBatch, progressFlow: StateFlow<BatchProgress?>?, state: CiemniaState, model: CiemniaViewModel,
    expanded: String?, entries: List<HubTransferEntry>, onExpand: (String?) -> Unit, onCancel: (String) -> Unit,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onReveal: (String, String?, Boolean) -> Unit,
) {
    val batch = summary.batch
    val id = batch.batchId
    val open = expanded == id
    val finished = batch.finishedAtMs != null
    val receiver = state.device?.ciemniaId
    val canSend = model.canSendInBackground && receiver != null && (batch.ciemniaId == null || batch.ciemniaId == receiver)
    item("batch-$id") {
        val previews by remember(model, id) { model.batchEntries(id, limit = 4) }.collectAsStateWithLifecycle(emptyList())
        HubBatchCard(summary, previews, progressFlow, open, onExpand = { onExpand(if (open) null else id) },
            onAction = { action ->
                if (action == HubTransferAction.CANCEL) onCancel(id) else model.transferAction(action, id)
            }, canEdit = model.canSendInBackground, canSend = canSend, loadThumbnail = loadThumbnail)
    }
    if (open) items(entries, key = { "transfer-${it.fileId}" }) { entry ->
        HubEntry(entry, finished, canEdit = model.canSendInBackground,
            canSend = canSend && batch.state != TransferState.PAUSED, receiver = receiver, loadThumbnail = loadThumbnail,
            onAction = { model.transferAction(it, id, entry.fileId) }, checkPresence = { model.checkPresence(entry) },
            findGridTarget = { model.findGridTarget(entry.item.mediaId)?.let {
                onReveal(it.item.mediaId, it.albumId, it.hidden)
                true
            } ?: false })
    }
}

@Composable
private fun HubHeading(text: Int) {
    Text(stringResource(text), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun HubBatchCard(
    summary: HubBatch, previews: List<HubTransferEntry>, progressFlow: StateFlow<BatchProgress?>?, expanded: Boolean, onExpand: () -> Unit,
    onAction: (HubTransferAction) -> Unit, canEdit: Boolean, canSend: Boolean, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
) {
    val batch = summary.batch
    val finished = batch.finishedAtMs != null
    val active = progressFlow != null
    val whenShown = batch.finishedAtMs ?: batch.createdAtMs
    val date = remember(whenShown) {
        PolishFormats.date("d MMMM yyyy, HH:mm").format(Instant.ofEpochMilli(whenShown).atZone(ZoneId.systemDefault()))
    }
    Surface(Modifier.fillMaxWidth(), shape = KliszaShapes.card, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
            Text(date, style = MaterialTheme.typography.titleMedium)
            val count = if (finished && summary.receivedCount > 0) summary.receivedCount else summary.itemCount
            val items = polishPluralStringResource(R.plurals.ciemnia_hub_item_count, count, PolishFormats.number().format(count))
            val bytes = if (finished && summary.receivedCount > 0) summary.receivedBytes else summary.queuedBytes
            Text(stringResource(R.string.ciemnia_hub_batch_size, items, PolishFormats.bytes(bytes)))
            if (active) HubProgressHost(progressFlow, summary.remainingBytes, summary.priorityRemainingBytes)
            else Text(stringResource(if (finished || batch.state == TransferState.PAUSED) batch.state.label()
                else R.string.ciemnia_hub_queued), style = MaterialTheme.typography.bodySmall)
            if (previews.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState(),
                flingBehavior = rememberKliszaFlingBehavior()).semantics { hideFromAccessibility() },
                horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                for (entry in previews) HubThumbnail(entry, 40.dp, loadThumbnail)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                KliszaTextButton(onExpand, Modifier.testTag("ciemnia_batch_items")) {
                    Text(stringResource(if (expanded) R.string.ciemnia_hub_hide_items else R.string.ciemnia_hub_show_items))
                }
                if (canEdit && !finished) {
                    if (active) KliszaTextButton({ onAction(HubTransferAction.PAUSE) }) {
                        Text(stringResource(R.string.ciemnia_transfer_pause))
                    }
                    if (batch.state == TransferState.PAUSED) KliszaTextButton({ onAction(HubTransferAction.RESUME) }, enabled = canSend) {
                        Text(stringResource(R.string.ciemnia_hub_resume))
                    }
                    KliszaTextButton({ onAction(HubTransferAction.CANCEL) }) { Text(stringResource(R.string.add_album_cancel)) }
                }
                if (canSend && !active && (batch.state == TransferState.FAILED || summary.failedCount > 0) &&
                    batch.state != TransferState.PAUSED) {
                    KliszaTextButton({ onAction(HubTransferAction.RETRY_FAILED) }) {
                        Text(stringResource(R.string.ciemnia_hub_retry_failed))
                    }
                }
            }
        }
    }
}

@Composable
private fun HubProgressHost(progressFlow: StateFlow<BatchProgress?>, remainingBytes: Long, priorityRemainingBytes: Long) {
    val progress = progressFlow.collectAsStateWithLifecycle().value ?: return
    HubProgress(progress, if (progress.entireBatch) remainingBytes else priorityRemainingBytes)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubProgress(progress: BatchProgress, remainingBytes: Long) {
    val fraction = progress.percent / 100f
    val number = PolishFormats.number()
    Text(stringResource(R.string.ciemnia_hub_progress, number.format(progress.completed), number.format(progress.total)))
    if (progress.bytesPerSecond > 0) {
        val speed = PolishFormats.bytes(progress.bytesPerSecond)
        val seconds = ceil(remainingBytes.toDouble() / progress.bytesPerSecond).toLong()
        val time = if (seconds < 60) PolishFormats.quantity(seconds, "s", 0)
            else PolishFormats.quantity(ceil(seconds / 60.0).toLong(), "min", 0)
        Text(stringResource(R.string.ciemnia_hub_speed, speed, time), style = MaterialTheme.typography.bodySmall)
    }
    if (LocalKliszaAnimationsEnabled.current) LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    else LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun HubEntry(
    entry: HubTransferEntry, history: Boolean, canEdit: Boolean, canSend: Boolean, receiver: String?,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onAction: (HubTransferAction) -> Unit,
    checkPresence: suspend () -> Boolean, findGridTarget: suspend () -> Boolean,
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var status by rememberSaveable(entry.fileId, receiver) { mutableStateOf<String?>(null) }
    var checking by remember(entry.fileId, receiver) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
            HubThumbnail(entry, 48.dp, loadThumbnail)
            Column(Modifier.weight(1f)) {
                Text(if (entry.isPrivate) stringResource(R.string.albums_private) else entry.item.displayName,
                    style = MaterialTheme.typography.titleSmall)
                val badge = entry.via?.label()
                if (badge != null) Surface(shape = KliszaShapes.chip, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(stringResource(badge), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium)
                } else Text(stringResource(entry.state.label()), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (history && entry.state == TransferState.RECEIVED) {
            if (entry.receiptHash != null) KliszaTextButton({
                checking = true
                status = null
                scope.launch {
                    status = try {
                        resources.getString(if (checkPresence()) R.string.ciemnia_hub_file_present else R.string.ciemnia_hub_file_absent)
                    } catch (failure: ProtocolFailure) {
                        resources.getString(R.string.ciemnia_hub_presence_error, failure.code.name)
                    } finally {
                        checking = false
                    }
                }
            }, enabled = !checking && receiver == entry.receiptCiemniaId) { Text(stringResource(R.string.ciemnia_hub_check_presence)) }
            if (!entry.isPrivate && !entry.isMissing && !entry.inTrash) KliszaTextButton({
                scope.launch {
                    val found = try { findGridTarget() } catch (_: SQLiteException) { false }
                    if (!found) status = resources.getString(R.string.ciemnia_hub_grid_unavailable)
                }
            }) { Text(stringResource(R.string.show_in_grid)) }
        }
        if (!history && canEdit && entry.state in setOf(TransferState.QUEUED, TransferState.SENDING, TransferState.VERIFYING)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                if (canSend && entry.state == TransferState.QUEUED) KliszaTextButton({ onAction(HubTransferAction.SEND_NOW) }) {
                    Text(stringResource(R.string.ciemnia_hub_send_now))
                }
                KliszaTextButton({ onAction(HubTransferAction.SKIP) }) { Text(stringResource(R.string.ciemnia_hub_skip)) }
                KliszaTextButton({ onAction(HubTransferAction.REMOVE) }) { Text(stringResource(R.string.ciemnia_hub_remove)) }
            }
        }
        val message = if (checking) stringResource(R.string.ciemnia_hub_presence_progress) else status?.let(PolishFormats::text)
        if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
internal fun HubThumbnail(entry: HubTransferEntry, size: androidx.compose.ui.unit.Dp,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?) {
    val cover = entry.item.takeUnless { entry.isPrivate || entry.isMissing || entry.inTrash }
    CoverImage(cover, Modifier.size(size), KliszaShapes.chip,
        if (entry.isPrivate) KliszaIcons.Lock else KliszaIcons.Image, loadThumbnail)
}

private fun TransferState.label() = when (this) {
    TransferState.QUEUED -> R.string.ciemnia_hub_queued
    TransferState.SENDING -> R.string.ciemnia_hub_sending
    TransferState.VERIFYING -> R.string.ciemnia_hub_verifying
    TransferState.RECEIVED -> R.string.ciemnia_hub_received
    TransferState.FAILED -> R.string.ciemnia_hub_failed
    TransferState.CANCELLED -> R.string.ciemnia_hub_cancelled
    TransferState.PAUSED -> R.string.ciemnia_hub_paused
}

private fun ReceiptVia.label() = when (this) {
    ReceiptVia.UPLOAD -> R.string.ciemnia_hub_receipt_upload
    ReceiptVia.COPY -> R.string.ciemnia_hub_receipt_copy
    ReceiptVia.DEDUP -> R.string.ciemnia_hub_receipt_dedup
}
