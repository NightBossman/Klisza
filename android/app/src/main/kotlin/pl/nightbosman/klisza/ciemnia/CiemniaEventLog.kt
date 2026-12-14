package pl.nightbosman.klisza.ciemnia

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.BuildConfig
import pl.nightbosman.klisza.BackTitle
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.EventLogEntity
import pl.nightbosman.klisza.core.data.TransferEvent
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.transfer.ErrorCode
import pl.nightbosman.klisza.core.transfer.PROTOCOL_VERSION

internal data class LoggedTransferEvent(val id: Long, val at: Instant, val event: TransferEvent, val code: ErrorCode?)

internal fun EventLogEntity.asTransferRecord(): LoggedTransferEvent? {
    val event = TransferEvent.fromStoredType(type) ?: return null
    return LoggedTransferEvent(eventId, Instant.ofEpochMilli(occurredAtMs), event,
        ErrorCode.entries.firstOrNull { it.wireCode == errorCode })
}

internal fun formatEventLog(header: List<String>, events: List<LoggedTransferEvent>,
    label: (TransferEvent) -> String): String = buildString {
    for (line in header) appendLine(line)
    appendLine()
    for (event in events) {
        append(event.at).append("  ").append(label(event.event))
        event.code?.let { append(" (").append(it.wireCode).append(')') }
        appendLine()
    }
}

@Composable
internal fun CiemniaEventLog(entries: List<EventLogEntity>, writeFailed: Boolean, onBack: () -> Unit) {
    val events = remember(entries) { entries.mapNotNull(EventLogEntity::asTransferRecord) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val title = stringResource(R.string.ciemnia_event_log)
    val version = stringResource(R.string.ciemnia_log_klisza, BuildConfig.VERSION_NAME)
    val device = stringResource(R.string.ciemnia_log_device, Build.MODEL, Build.VERSION.RELEASE)
    val protocol = stringResource(R.string.ciemnia_log_protocol, PROTOCOL_VERSION)
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }
    val scope = rememberCoroutineScope()

    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(KliszaSpacing.screen),
            flingBehavior = rememberKliszaFlingBehavior(),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
        item("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                BackTitle(title, onBack)
                KliszaButton(onClick = {
                    val header = listOf(version, device, protocol)
                    val snapshot = events
                    scope.launch {
                        val text = withContext(Dispatchers.Default) {
                            formatEventLog(header, snapshot) { resources.getString(it.label()) }
                        }
                        clipboard?.setPrimaryClip(ClipData.newPlainText(title, text))
                    }
                }) { Text(stringResource(R.string.ciemnia_copy_log)) }
            }
        }
        item("metadata") {
            Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                Text(version)
                Text(device)
                Text(protocol)
            }
        }
        if (writeFailed) item("write_failed") { PairingMessage(R.string.ciemnia_log_write_failed) }
        if (events.isEmpty()) item("empty") { Text(stringResource(R.string.ciemnia_log_empty)) }
        items(events, key = { it.id }) { event ->
            val date = remember(event.at) {
                PolishFormats.date("d MMMM yyyy, HH:mm:ss").format(event.at.atZone(ZoneId.systemDefault()))
            }
            val label = stringResource(event.event.label())
            Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                Text(date, style = MaterialTheme.typography.bodySmall)
                Text(event.code?.let { stringResource(R.string.ciemnia_log_with_code, label, it.name) } ?: label)
            }
        }
        }
        KliszaVerticalScrollbar(list)
    }
}

private fun TransferEvent.label() = when (this) {
    TransferEvent.BATCH_QUEUED -> R.string.ciemnia_log_queued
    TransferEvent.BATCH_PAUSED -> R.string.ciemnia_log_paused
    TransferEvent.BATCH_RESUMED -> R.string.ciemnia_log_resumed
    TransferEvent.TRANSFER_RETRY -> R.string.ciemnia_log_retry
    TransferEvent.TRANSFER_CANCELLED -> R.string.ciemnia_log_cancelled
    TransferEvent.FILE_RECEIVED -> R.string.ciemnia_log_received
    TransferEvent.TRANSFER_FAILURE -> R.string.ciemnia_log_transfer_error
    TransferEvent.DIAGNOSTICS_FINISHED -> R.string.ciemnia_log_diagnostics
    TransferEvent.THROUGHPUT_FINISHED -> R.string.ciemnia_log_throughput
    TransferEvent.ALBUM_RENAMED -> R.string.ciemnia_log_album_renamed
    TransferEvent.ALBUM_RENAME_UNMAPPED -> R.string.ciemnia_log_album_rename_unmapped
    TransferEvent.ALBUM_RENAME_FAILED -> R.string.ciemnia_log_album_rename_failed
}
