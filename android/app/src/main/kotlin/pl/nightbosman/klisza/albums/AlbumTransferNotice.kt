package pl.nightbosman.klisza.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaButton
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.X
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource

internal class AlbumTransferNotice(
    override val message: String,
    override val actionLabel: String,
    val onOpen: () -> Unit,
) : SnackbarVisuals {
    override val withDismissAction = false
    override val duration = SnackbarDuration.Indefinite
}

internal suspend fun SnackbarHostState.showAlbumTransferNotice(visuals: AlbumTransferNotice): SnackbarResult =
    coroutineScope {
        val expiration = launch {
            val displayed = snapshotFlow { currentSnackbarData }.filterNotNull().first { it.visuals === visuals }
            delay(8_000)
            displayed.dismiss()
        }
        try {
            showSnackbar(visuals)
        } finally {
            expiration.cancel()
        }
    }

@Composable
internal fun AlbumSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        val visuals = data.visuals
        val transfer = visuals as? AlbumTransferNotice
        if (transfer == null) Snackbar(Modifier.padding(12.dp),
            action = visuals.actionLabel?.let { label -> { NoticeButton(label, "notice_action") { data.performAction() } } },
            dismissAction = if (visuals.withDismissAction) ({
                IconButton(data::dismiss, Modifier.size(KliszaSpacing.touchTarget)) {
                    Icon(KliszaIcons.X, stringResource(R.string.notice_dismiss), Modifier.size(KliszaIconSizes.action))
                }
            }) else null) { Text(visuals.message) }
        else Snackbar(Modifier.padding(12.dp), actionOnNewLine = true, action = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2, Alignment.End)) {
                NoticeButton(transfer.actionLabel, "add_album_undo") { data.performAction() }
                NoticeButton(stringResource(R.string.add_album_open), "add_album_open") {
                    if (state.currentSnackbarData === data) {
                        data.dismiss()
                        transfer.onOpen()
                    }
                }
            }
        }) { Text(transfer.message) }
    }
}

/** A filled button, so the action reads as one on the dark notice and not as plain text. */
@Composable
private fun NoticeButton(label: String, tag: String, onClick: () -> Unit) {
    KliszaButton(onClick, Modifier.testTag(tag),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inversePrimary,
            contentColor = MaterialTheme.colorScheme.inverseSurface)) {
        Text(label)
    }
}
