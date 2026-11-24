package pl.nightbosman.klisza.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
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
        val transfer = data.visuals as? AlbumTransferNotice
        if (transfer == null) Snackbar(data)
        else Snackbar(actionOnNewLine = true, action = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AlbumNoticeButton(transfer.actionLabel, "add_album_undo") { data.performAction() }
                AlbumNoticeButton(stringResource(R.string.add_album_open), "add_album_open") {
                    if (state.currentSnackbarData === data) {
                        data.dismiss()
                        transfer.onOpen()
                    }
                }
            }
        }) { Text(transfer.message) }
    }
}

@Composable
private fun AlbumNoticeButton(label: String, tag: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.heightIn(min = KliszaSpacing.touchTarget).testTag(tag),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary)) {
        Text(label)
    }
}
