package pl.nightbosman.klisza.albums

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.NewItemsPolicy

@Composable
internal fun ArchiveSettingsSheet(album: AlbumEntity, model: AlbumsViewModel,
    visible: Boolean = true, onExited: () -> Unit = {}, onDismiss: () -> Unit) {
    var enabled by rememberSaveable { mutableStateOf(true) }
    var policy by rememberSaveable { mutableStateOf(album.newItemsPolicy) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    KliszaBottomSheet(visible = visible, onDismissRequest = { if (!saving) onDismiss() },
        sheetGesturesEnabled = !saving, dismissOnBackPress = !saving, onExited = onExited) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
            .padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            Text(stringResource(R.string.album_archive_settings), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                .toggleable(enabled, enabled = !saving, role = Role.Switch) { enabled = it },
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.album_archive_enable), Modifier.weight(1f))
                Switch(enabled, onCheckedChange = null, enabled = !saving)
            }
            Text(stringResource(R.string.album_archive_policy), style = MaterialTheme.typography.titleSmall)
            Column(Modifier.selectableGroup()) {
                for (choice in NewItemsPolicy.entries) {
                    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                        .selectable(policy == choice, enabled = enabled && !saving, role = Role.RadioButton) { policy = choice },
                        horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(policy == choice, onClick = null, enabled = enabled && !saving)
                        Text(stringResource(choice.label))
                    }
                }
            }
            if (failed) Text(stringResource(R.string.onboarding_write_failed), color = MaterialTheme.colorScheme.error)
            KliszaButton({
                saving = true
                model.setArchive(album.albumId, enabled, policy) { success ->
                    saving = false
                    if (success) onDismiss() else failed = true
                }
            }, Modifier.fillMaxWidth(), enabled = !saving) { Text(stringResource(R.string.album_hide_save)) }
            KliszaTextButton(onDismiss, Modifier.fillMaxWidth(), enabled = !saving) {
                Text(stringResource(R.string.add_album_cancel))
            }
        }
    }
}

private val NewItemsPolicy.label get() = when (this) {
    NewItemsPolicy.NONE -> R.string.album_archive_none
    NewItemsPolicy.REMIND -> R.string.album_archive_remind
    NewItemsPolicy.AUTO -> R.string.album_archive_auto
}
