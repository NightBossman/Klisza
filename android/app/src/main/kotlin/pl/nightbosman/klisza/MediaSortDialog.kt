package pl.nightbosman.klisza

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*

@Composable
internal fun MediaSortDialog(sort: MediaSort, onDismiss: () -> Unit, onApply: (MediaSort) -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}) {
    var field by rememberSaveable { mutableStateOf(sort.field) }
    var direction by rememberSaveable { mutableStateOf(sort.direction) }
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.sort_title)) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()).testTag("sort_choices")) {
                Column(Modifier.selectableGroup()) {
                    SortField.entries.forEach { option ->
                        SortChoice(stringResource(sortFieldLabel(option)), option == field, "sort_${option.name}") { field = option }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Column(Modifier.selectableGroup()) {
                    SortDirection.entries.forEach { option ->
                        SortChoice(stringResource(sortDirectionLabel(field, option)), option == direction,
                            "sort_${option.name}") { direction = option }
                    }
                }
                if (field == SortField.DURATION) Text(stringResource(R.string.sort_duration_description),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, confirmButton = {
            KliszaButton({ onApply(MediaSort(field, direction)) }, Modifier.testTag("sort_apply")) {
                Text(stringResource(R.string.sort_apply))
            }
        }, dismissButton = {
            KliszaTextButton(onDismiss) { Text(stringResource(R.string.claim_folders_cancel)) }
        })
}

@Composable
private fun SortChoice(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget).testTag(tag)
        .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

internal fun sortFieldLabel(field: SortField): Int = when (field) {
    SortField.DATE -> R.string.sort_date
    SortField.NAME -> R.string.sort_name
    SortField.SIZE -> R.string.sort_size
    SortField.PIXEL_AREA -> R.string.sort_dimensions
    SortField.DURATION -> R.string.sort_duration
}

internal fun sortDirectionLabel(field: SortField, direction: SortDirection): Int =
    if (field == SortField.DATE) {
        if (direction == SortDirection.ASCENDING) R.string.sort_oldest else R.string.sort_newest
    } else if (direction == SortDirection.ASCENDING) R.string.sort_ascending else R.string.sort_descending

@Composable
internal fun sortSummary(sort: MediaSort) = stringResource(R.string.sort_summary,
    stringResource(sortFieldLabel(sort.field)), stringResource(sortDirectionLabel(sort.field, sort.direction)))
