package pl.nightbosman.klisza

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import java.io.IOException
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
internal fun TrashRetentionSetting(current: Int?, enabled: Boolean, onChange: suspend (Int?, Int) -> Int) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var proposed by rememberSaveable { mutableStateOf<Int?>(null) }
    var toExpire by rememberSaveable { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun closePicker() {
        if (saving) return
        picking = false
        custom = false
        toExpire = 0
    }

    fun submit(days: Int?, acceptedCount: Int = 0) {
        saving = true
        failed = false
        scope.launch {
            try {
                toExpire = onChange(days, acceptedCount)
                proposed = days
                if (toExpire == 0) {
                    picking = false
                    custom = false
                }
            } catch (_: IOException) {
                failed = true
            } finally {
                saving = false
            }
        }
    }

    KliszaTextButton({ picking = true }, Modifier.testTag("settings_trash_retention"), enabled = enabled && !saving) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Text(stringResource(R.string.settings_trash_retention), style = MaterialTheme.typography.bodyLarge)
            Text(retentionLabel(current), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (failed && !picking) Text(stringResource(R.string.trash_retention_failed), color = MaterialTheme.colorScheme.error)

    val customDays = input.toIntOrNull()?.takeIf { it > 0 }
    KliszaModalSlot(picking) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = ::closePicker, shape = KliszaShapes.dialog,
            onExited = onExited, title = { Text(stringResource(R.string.settings_trash_retention)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
                    verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    if (failed) Text(stringResource(R.string.trash_retention_failed), color = MaterialTheme.colorScheme.error)
                    when {
                        toExpire > 0 -> Text(PolishFormats.text(pluralStringResource(R.plurals.trash_retention_warning,
                            toExpire, PolishFormats.number().format(toExpire))))
                        custom -> OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text(stringResource(R.string.trash_retention_custom_days)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = input.isNotEmpty() && customDays == null)
                        else -> Column(Modifier.selectableGroup()) {
                            for (days in trashRetentionOptions + listOf(null)) {
                                RetentionOption(retentionLabel(days), current == days, enabled && !saving) { submit(days) }
                            }
                            RetentionOption(stringResource(R.string.trash_retention_custom),
                                current != null && current !in trashRetentionOptions, enabled && !saving) {
                                input = current?.toString().orEmpty()
                                custom = true
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (toExpire > 0) KliszaButton({ submit(proposed, toExpire) }, enabled = !saving) {
                    Text(stringResource(R.string.trash_retention_confirm))
                } else if (custom) KliszaButton({ customDays?.let { submit(it) } }, enabled = !saving && customDays != null) {
                    Text(stringResource(R.string.album_hide_save))
                }
            },
            dismissButton = {
                KliszaTextButton(::closePicker, enabled = !saving) { Text(stringResource(R.string.claim_folders_cancel)) }
            })
    }
}

@Composable
private fun RetentionOption(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
        .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(KliszaSpacing.screen))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun retentionLabel(days: Int?) = when (days) {
    null -> stringResource(R.string.trash_retention_never)
    1 -> stringResource(R.string.trash_retention_one_day)
    else -> stringResource(R.string.trash_retention_days, PolishFormats.number().format(days))
}
