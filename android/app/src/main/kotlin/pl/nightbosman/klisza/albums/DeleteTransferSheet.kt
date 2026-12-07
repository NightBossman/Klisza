package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.Image
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.DeleteTransferChoice
import pl.nightbosman.klisza.core.files.DeleteTransferReview
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.TransferState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteTransferSheet(review: DeleteTransferReview, total: Int,
    load: suspend (ThumbnailRequest) -> Bitmap?, onDismiss: () -> Unit, onChoose: (DeleteTransferChoice) -> Unit) {
    val format = PolishFormats.number()
    val warnings = review.warnings
    ModalBottomSheet(onDismissRequest = onDismiss, shape = KliszaShapes.sheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val fling = rememberKliszaFlingBehavior()
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), flingBehavior = fling).padding(KliszaSpacing.screen)
            .testTag("delete_transfer_review"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.delete_transfer_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), flingBehavior = fling) {
                items(warnings.size.coerceAtMost(6)) { index ->
                    val item = warnings[index].item
                    Box(Modifier.size(48.dp)) {
                        CoverImage(item, Modifier.fillMaxSize(),
                            KliszaShapes.chip, KliszaIcons.Image, load)
                        if (index == 5 && warnings.size > 6) {
                            Surface(Modifier.align(Alignment.BottomEnd), KliszaShapes.chip,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Text(stringResource(R.string.ciemnia_private_more, format.format(warnings.size - 6)),
                                    Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            warnings.groupingBy { it.transferState to it.errorCode }.eachCount().forEach { (stateAndCode, count) ->
                val (state, code) = stateAndCode
                val label = stringResource(when (state) {
                    TransferState.QUEUED -> R.string.ciemnia_hub_queued
                    TransferState.SENDING -> R.string.ciemnia_hub_sending
                    TransferState.VERIFYING -> R.string.ciemnia_hub_verifying
                    TransferState.FAILED -> R.string.ciemnia_hub_failed
                    else -> R.string.delete_transfer_not_sent
                })
                Text(if (code == null) stringResource(R.string.delete_transfer_state, label, format.format(count))
                    else stringResource(R.string.delete_transfer_state_code, label, format.format(count), code.removePrefix("E-")))
                if (state == TransferState.FAILED && code != null) {
                    Text(PolishFormats.text(pluralStringResource(R.plurals.delete_transfer_permanent, count,
                        format.format(count), code.removePrefix("E-"))), color = MaterialTheme.colorScheme.error)
                }
            }
            Text(stringResource(R.string.delete_transfer_hold_detail))
            val privateCount = review.unreceivedPrivateCount
            if (privateCount > 0) Text(PolishFormats.text(pluralStringResource(R.plurals.ciemnia_private_count,
                privateCount, format.format(privateCount))))
            KliszaButton({ onChoose(DeleteTransferChoice.AFTER_RECEIPT) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.delete_transfer_after_receipt))
            }
            if (review.received.size in 1 until total) {
                KliszaTextButton({ onChoose(DeleteTransferChoice.RECEIVED_ONLY) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.delete_transfer_received_only))
                }
            }
            KliszaTextButton({ onChoose(DeleteTransferChoice.ANYWAY) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.delete_transfer_anyway), color = MaterialTheme.colorScheme.error)
            }
            KliszaTextButton(onDismiss, Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_album_cancel)) }
        }
    }
}
