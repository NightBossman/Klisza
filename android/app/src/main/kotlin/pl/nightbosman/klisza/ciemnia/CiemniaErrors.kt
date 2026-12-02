package pl.nightbosman.klisza.ciemnia

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.HubBatch
import pl.nightbosman.klisza.core.data.HubTransferEntry
import pl.nightbosman.klisza.core.data.HubTransferError
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.core.transfer.ErrorCode

private const val ERROR_PREVIEW_LIMIT = 4

internal fun LazyListScope.ciemniaErrors(
    state: CiemniaState, model: CiemniaViewModel, batches: List<HubBatch>, errors: List<HubTransferError>,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
) {
    val byBatch = batches.associateBy { it.batch.batchId }
    val batchCodes = errors.groupBy { it.batchId }
    val withoutFiles = batches.mapNotNull { summary ->
        val batch = summary.batch
        val code = batch.errorCode ?: return@mapNotNull null
        if (batch.state == TransferState.PAUSED ||
            (batch.state != TransferState.FAILED && batch.attemptCount == 0) ||
            batchCodes[batch.batchId].orEmpty().any { it.errorCode == code }
        ) null else HubTransferError(batch.batchId, code, 0, batch.retryAtMs)
    }
    val connection = state.connectionError ?: ErrorCode.C1.takeIf { state.connection?.status?.receiving == false }
    val showConnection = state.device != null && connection != null && errors.none {
        it.errorCode == connection.wireCode && it.batchId in byBatch
    } && withoutFiles.none { it.errorCode == connection.wireCode }
    if (showConnection || errors.isNotEmpty() || withoutFiles.isNotEmpty()) item("errors_heading") {
        Text(stringResource(R.string.ciemnia_hub_errors), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge)
    }
    if (showConnection && connection != null) item("connection_error") {
        CiemniaErrorCard(connection, null, emptyList(), 0, false, true, model::retryConnection, loadThumbnail)
    }
    for (error in errors + withoutFiles) {
        val batch = byBatch[error.batchId]?.batch ?: continue
        val code = ErrorCode.entries.firstOrNull { it.wireCode == error.errorCode } ?: continue
        val receiver = state.device?.ciemniaId
        val canRetry = receiver != null && (batch.ciemniaId == null || batch.ciemniaId == receiver) &&
            batch.state != TransferState.PAUSED && model.canSendInBackground
        val currentBatchFailure = batch.errorCode == error.errorCode && batch.finishedAtMs == null &&
            batch.state != TransferState.PAUSED && batch.attemptCount > 0
        val retryAt = listOfNotNull(error.retryAtMs, batch.retryAtMs.takeIf { currentBatchFailure }).maxOrNull()
        item("error-${error.batchId}-${code.name}") {
            val previews = if (error.itemCount == 0) emptyList() else {
                remember(model, error.batchId, error.errorCode) {
                    model.batchEntries(error.batchId, ERROR_PREVIEW_LIMIT, error.errorCode)
                }.collectAsStateWithLifecycle(emptyList()).value
            }
            CiemniaErrorCard(code, retryAt, previews, error.itemCount, currentBatchFailure, canRetry,
                { model.retryTransferError(error.batchId, code) }, loadThumbnail)
        }
    }
}

@Composable
internal fun CiemniaErrorCard(
    code: ErrorCode, retryAtMs: Long?, previews: List<HubTransferEntry>, itemCount: Int, waiting: Boolean, canRetry: Boolean,
    onRetry: () -> Unit, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
) {
    val text = code.errorText()
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = KliszaShapes.card, color = colors.errorContainer) {
        Column(Modifier.padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                itemVerticalAlignment = Alignment.CenterVertically) {
                Surface(shape = KliszaShapes.chip, color = colors.error) {
                    Text(code.name, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium)
                }
                Text(stringResource(text.title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(text.cause))
            Text(stringResource(text.advice))
            if (retryAtMs != null) RetryCountdown(retryAtMs)
            else if (text.waiting != null) Text(stringResource(text.waiting))
            else if (waiting) Text(stringResource(R.string.ciemnia_error_wait_retry))
            if (previews.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                    verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    for (entry in previews) HubThumbnail(entry, 40.dp, loadThumbnail)
                    val remaining = itemCount - previews.size
                    if (remaining > 0) Text(stringResource(R.string.ciemnia_error_more_items, PolishFormats.number().format(remaining)))
                }
            }
            KliszaTextButton(onRetry, enabled = canRetry) { Text(stringResource(R.string.ciemnia_queue_retry)) }
        }
    }
}

@Composable
private fun RetryCountdown(retryAtMs: Long) {
    val seconds by produceState(retrySeconds(retryAtMs, System.currentTimeMillis()), retryAtMs) {
        do {
            val now = System.currentTimeMillis()
            value = retrySeconds(retryAtMs, now)
            if (value > 0) delay((retryAtMs - now - (value - 1) * 1_000).coerceIn(1, 1_000))
        } while (value > 0)
    }
    if (seconds == 0L) Text(stringResource(R.string.ciemnia_error_wait_retry))
    else Text(stringResource(R.string.ciemnia_error_next_retry, PolishFormats.number().format(seconds)))
}

internal fun retrySeconds(retryAtMs: Long, now: Long) = ((retryAtMs - now).coerceAtLeast(0) + 999) / 1_000

internal data class ErrorText(val title: Int, val cause: Int, val advice: Int, val waiting: Int? = null)

internal fun ErrorCode.errorText(): ErrorText = when (this) {
    ErrorCode.N1 -> ErrorText(R.string.ciemnia_card_n1_title, R.string.ciemnia_card_n1_cause,
        R.string.ciemnia_card_n1_advice, R.string.ciemnia_card_n1_wait)
    ErrorCode.N2 -> ErrorText(R.string.ciemnia_card_n2_title, R.string.ciemnia_card_n2_cause,
        R.string.ciemnia_card_n2_advice, R.string.ciemnia_card_n2_wait)
    ErrorCode.N3 -> ErrorText(R.string.ciemnia_card_n3_title, R.string.ciemnia_card_n3_cause,
        R.string.ciemnia_card_n3_advice, R.string.ciemnia_card_n3_wait)
    ErrorCode.N4 -> ErrorText(R.string.ciemnia_card_n4_title, R.string.ciemnia_card_n4_cause,
        R.string.ciemnia_card_n4_advice)
    ErrorCode.N5 -> ErrorText(R.string.ciemnia_card_n5_title, R.string.ciemnia_card_n5_cause,
        R.string.ciemnia_card_n5_advice)
    ErrorCode.S1 -> ErrorText(R.string.ciemnia_card_s1_title, R.string.ciemnia_card_s1_cause,
        R.string.ciemnia_card_s1_advice)
    ErrorCode.S2 -> ErrorText(R.string.ciemnia_card_s2_title, R.string.ciemnia_card_s2_cause,
        R.string.ciemnia_card_s2_advice)
    ErrorCode.S3 -> ErrorText(R.string.ciemnia_card_s3_title, R.string.ciemnia_card_s3_cause,
        R.string.ciemnia_card_s3_advice)
    ErrorCode.S4 -> ErrorText(R.string.ciemnia_card_s4_title, R.string.ciemnia_card_s4_cause,
        R.string.ciemnia_card_s4_advice)
    ErrorCode.C1 -> ErrorText(R.string.ciemnia_card_c1_title, R.string.ciemnia_card_c1_cause,
        R.string.ciemnia_card_c1_advice, R.string.ciemnia_card_c1_wait)
    ErrorCode.C2 -> ErrorText(R.string.ciemnia_card_c2_title, R.string.ciemnia_card_c2_cause,
        R.string.ciemnia_card_c2_advice)
    ErrorCode.C3 -> ErrorText(R.string.ciemnia_card_c3_title, R.string.ciemnia_card_c3_cause,
        R.string.ciemnia_card_c3_advice)
    ErrorCode.C4 -> ErrorText(R.string.ciemnia_card_c4_title, R.string.ciemnia_card_c4_cause,
        R.string.ciemnia_card_c4_advice)
    ErrorCode.C5 -> ErrorText(R.string.ciemnia_card_c5_title, R.string.ciemnia_card_c5_cause,
        R.string.ciemnia_card_c5_advice)
    ErrorCode.C6 -> ErrorText(R.string.ciemnia_card_c6_title, R.string.ciemnia_card_c6_cause,
        R.string.ciemnia_card_c6_advice)
    ErrorCode.F1 -> ErrorText(R.string.ciemnia_card_f1_title, R.string.ciemnia_card_f1_cause,
        R.string.ciemnia_card_f1_advice)
    ErrorCode.F2 -> ErrorText(R.string.ciemnia_card_f2_title, R.string.ciemnia_card_f2_cause,
        R.string.ciemnia_card_f2_advice)
    ErrorCode.F3 -> ErrorText(R.string.ciemnia_card_f3_title, R.string.ciemnia_card_f3_cause,
        R.string.ciemnia_card_f3_advice)
    ErrorCode.F4 -> ErrorText(R.string.ciemnia_card_f4_title, R.string.ciemnia_card_f4_cause,
        R.string.ciemnia_card_f4_advice)
    ErrorCode.A1 -> ErrorText(R.string.ciemnia_card_a1_title, R.string.ciemnia_card_a1_cause,
        R.string.ciemnia_card_a1_advice)
    ErrorCode.A2 -> ErrorText(R.string.ciemnia_card_a2_title, R.string.ciemnia_card_a2_cause,
        R.string.ciemnia_card_a2_advice)
    ErrorCode.A3 -> ErrorText(R.string.ciemnia_card_a3_title, R.string.ciemnia_card_a3_cause,
        R.string.ciemnia_card_a3_advice)
    ErrorCode.X1 -> ErrorText(R.string.ciemnia_card_x1_title, R.string.ciemnia_card_x1_cause,
        R.string.ciemnia_card_x1_advice)
}
