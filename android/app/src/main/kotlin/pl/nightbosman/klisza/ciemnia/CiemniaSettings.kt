package pl.nightbosman.klisza.ciemnia

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.VisibilitySwitch
import pl.nightbosman.klisza.core.designsystem.KliszaAlertDialog
import pl.nightbosman.klisza.core.designsystem.KliszaDestructiveButton
import pl.nightbosman.klisza.core.designsystem.KliszaModalSlot
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.transfer.CiemniaAddress
import pl.nightbosman.klisza.core.model.QueueMode

@Composable
internal fun CiemniaSettings(state: CiemniaSettingsState, model: CiemniaViewModel) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    var editingAddress by rememberSaveable { mutableStateOf(false) }
    var editingQueue by rememberSaveable { mutableStateOf(false) }
    val device = state.device
    if (device == null && !state.storageFailed && !model.canEnqueue) return
    Text(stringResource(R.string.ciemnia_settings), style = MaterialTheme.typography.titleSmall)
    if (model.canEnqueue) {
        KliszaTextButton({ editingQueue = true }) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ciemnia_queue_mode))
                Text(stringResource(state.queueMode.label()), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaModalSlot(editingQueue) { visible, onExited ->
            QueueModeDialog(state.queueMode, onDismiss = { editingQueue = false }, visible = visible, onExited = onExited) {
                editingQueue = false
                model.setQueueMode(it)
            }
        }
        VisibilitySwitch(state.sendNotice, saving = false, R.string.ciemnia_send_notice, model::setSendNotice)
        if (state.queueSettingsFailed) PairingMessage(R.string.ciemnia_queue_settings_failed)
    }
    if (device != null) {
        val address = device.addresses.manual
        KliszaTextButton({ editingAddress = true }, enabled = !state.saving) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ciemnia_manual_address))
                if (address != null) Text("${address.ipv4.hostAddress}:${address.port}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaModalSlot(editingAddress) { visible, onExited ->
            AddressDialog(address, { editingAddress = false }, visible = visible, onExited = onExited) {
                editingAddress = false
                model.setManualAddress(it)
            }
        }
    }
    if (device != null || state.storageFailed) {
        KliszaTextButton({ confirming = true }, enabled = !state.saving) {
            Text(stringResource(R.string.ciemnia_forget))
        }
    }
    KliszaModalSlot(confirming) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { confirming = false }, shape = KliszaShapes.dialog,
            onExited = onExited,
            title = { Text(stringResource(R.string.ciemnia_forget)) },
            text = { Text(stringResource(R.string.ciemnia_forget_confirm)) },
            confirmButton = { KliszaDestructiveButton({ confirming = false; model.forget() }) {
                Text(stringResource(R.string.ciemnia_forget))
            } },
            dismissButton = { KliszaTextButton({ confirming = false }) { Text(stringResource(R.string.add_album_cancel)) } })
    }
    if (state.storageFailed) PairingMessage(R.string.ciemnia_storage_failed)
}

@Composable
private fun QueueModeDialog(selected: QueueMode, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onSelect: (QueueMode) -> Unit) {
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.ciemnia_queue_mode)) },
        text = { QueueModeChoices(selected, onSelect) },
        confirmButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) } })
}

@Composable
internal fun QueueModeChoices(selected: QueueMode, onSelect: (QueueMode) -> Unit) {
    Column(Modifier.selectableGroup()) {
        for (mode in QueueMode.entries) {
            Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                .selectable(mode == selected, role = Role.RadioButton, onClick = { onSelect(mode) }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
                RadioButton(mode == selected, onClick = null)
                Text(stringResource(mode.label()))
            }
        }
    }
}

private fun QueueMode.label() = when (this) {
    QueueMode.IMMEDIATE -> R.string.ciemnia_queue_immediate
    QueueMode.MANUAL -> R.string.ciemnia_queue_manual
}

@Composable
private fun AddressDialog(current: CiemniaAddress?, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onSave: (CiemniaAddress?) -> Unit) {
    var input by rememberSaveable { mutableStateOf(current?.let { "${it.ipv4.hostAddress}:${it.port}" }.orEmpty()) }
    val address = CiemniaAddress.parse(input)
    val invalid = input.isNotBlank() && address == null
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.ciemnia_manual_address)) },
        text = {
            OutlinedTextField(input, { if (it.length <= 40) input = it }, label = {
                Text(stringResource(R.string.ciemnia_address_hint))
            }, singleLine = true, isError = invalid,
                textStyle = TextStyle(textDirection = TextDirection.Ltr),
                supportingText = { Text(stringResource(if (invalid) R.string.ciemnia_address_invalid
                    else R.string.ciemnia_address_optional)) })
        },
        confirmButton = { KliszaTextButton({ onSave(address) }, enabled = !invalid) {
            Text(stringResource(R.string.album_hide_save))
        } },
        dismissButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) } })
}
