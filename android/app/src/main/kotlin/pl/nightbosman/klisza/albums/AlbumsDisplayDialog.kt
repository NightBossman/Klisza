package pl.nightbosman.klisza.albums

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.AlbumSort
import pl.nightbosman.klisza.core.model.AppSettings

@Composable
internal fun AlbumsDisplayDialog(settings: AppSettings, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {},
    onApply: (Int, Boolean, AlbumSort) -> Unit) {
    var columns by rememberSaveable { mutableIntStateOf(settings.albumColumns) }
    var list by rememberSaveable { mutableStateOf(settings.albumList) }
    var sort by rememberSaveable { mutableStateOf(settings.albumSort) }
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.albums_display)) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())) {
                Column(Modifier.selectableGroup()) {
                    for (option in 2..3) AlbumChoice(albumColumnsLabel(option), !list && columns == option) {
                        columns = option
                        list = false
                    }
                    AlbumChoice(R.string.albums_list, list) { list = true }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Column(Modifier.selectableGroup()) {
                    AlbumSort.entries.forEach { option -> AlbumChoice(option.label, option == sort) { sort = option } }
                }
            }
        }, confirmButton = {
            KliszaButton({ onApply(columns, list, sort) }) { Text(stringResource(R.string.sort_apply)) }
        }, dismissButton = {
            KliszaTextButton(onDismiss) { Text(stringResource(R.string.claim_folders_cancel)) }
        })
}

@Composable
private fun AlbumChoice(label: Int, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
        .selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadioButton(selected, onClick = null)
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}

internal fun albumColumnsLabel(columns: Int) =
    if (columns == 2) R.string.albums_columns_2 else R.string.albums_columns_3

private val AlbumSort.label: Int get() = when (this) {
    AlbumSort.LAST_ITEM -> R.string.albums_sort_last
    AlbumSort.NAME -> R.string.sort_name
    AlbumSort.COUNT -> R.string.albums_sort_count
}
