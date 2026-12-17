package pl.nightbosman.klisza.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.icons.FolderPlus
import pl.nightbosman.klisza.core.designsystem.icons.Ciemnia
import pl.nightbosman.klisza.core.designsystem.icons.FolderInput
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Share2
import pl.nightbosman.klisza.core.designsystem.icons.Stamp
import pl.nightbosman.klisza.core.designsystem.icons.Trash2
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.photos.FavoriteIcon

@Composable
internal fun SelectionActionBar(selection: SelectionSummary, onToggle: () -> Unit,
    onAddToAlbum: (() -> Unit)? = null, fromPrivate: Boolean = false, onWatermark: (() -> Unit)?,
    onTrash: (() -> Unit)? = null, onSend: (() -> Unit)? = null, onShare: (() -> Unit)? = null,
    selectionKey: Any? = Unit) {
    val state = when (selection.favoriteCount) {
        0 -> ToggleableState.Off
        selection.count -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    val label = stringResource(when (state) {
        ToggleableState.On -> R.string.favorite_on
        ToggleableState.Off -> R.string.favorite_off
        ToggleableState.Indeterminate -> R.string.favorite_mixed
    })
    val spacing = KliszaSpacing.unit * 2
    Box(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen, vertical = spacing),
        contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp, shadowElevation = 6.dp) {
            FlowRow(horizontalArrangement = Arrangement.Center) {
                if (onSend != null) SelectionAction(R.string.ciemnia_send_to, KliszaIcons.Ciemnia, "selection_send", onSend)
                if (onShare != null) SelectionAction(R.string.viewer_share, KliszaIcons.Share2, "selection_share", onShare)
                if (onAddToAlbum != null) SelectionAction(if (fromPrivate) R.string.private_take_out else R.string.add_to_album,
                    if (fromPrivate) KliszaIcons.FolderInput else KliszaIcons.FolderPlus,
                    "selection_add_album", onAddToAlbum)
                Row(Modifier.testTag("selection_favorite")
                    .triStateToggleable(state, role = Role.Checkbox, onClick = onToggle)
                    .semantics { stateDescription = label }
                    .sizeIn(minWidth = KliszaSpacing.touchTarget, minHeight = KliszaSpacing.touchTarget)
                    .padding(horizontal = KliszaSpacing.screen, vertical = spacing),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    FavoriteIcon(state == ToggleableState.On, null, Modifier.size(KliszaIconSizes.action), LocalContentColor.current, selectionKey)
                    Text(stringResource(R.string.favorites), style = MaterialTheme.typography.labelMedium)
                }
                if (onWatermark != null) SelectionAction(R.string.watermark, KliszaIcons.Stamp, "selection_watermark", onWatermark)
                if (onTrash != null) SelectionAction(R.string.trash_action, KliszaIcons.Trash2, "selection_trash", onTrash)
            }
        }
    }
}

@Composable
private fun SelectionAction(label: Int, icon: ImageVector, tag: String, onClick: () -> Unit) {
    val spacing = KliszaSpacing.unit * 2
    Row(Modifier.testTag(tag).clickable(role = Role.Button, onClick = onClick)
        .sizeIn(minWidth = KliszaSpacing.touchTarget, minHeight = KliszaSpacing.touchTarget)
        .padding(horizontal = KliszaSpacing.screen, vertical = spacing),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        Icon(icon, null, Modifier.size(KliszaIconSizes.action))
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
    }
}
