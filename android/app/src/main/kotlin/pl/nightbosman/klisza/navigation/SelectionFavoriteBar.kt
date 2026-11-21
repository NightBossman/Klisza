package pl.nightbosman.klisza.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.photos.FavoriteIcon

@Composable
internal fun SelectionFavoriteBar(selection: SelectionSummary, onToggle: () -> Unit) {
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
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.testTag("selection_favorite")
                .triStateToggleable(state, role = Role.Checkbox, onClick = onToggle)
                .semantics { stateDescription = label }
                .sizeIn(minWidth = KliszaSpacing.touchTarget, minHeight = KliszaSpacing.touchTarget)
                .padding(horizontal = KliszaSpacing.screen, vertical = spacing),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) {
                FavoriteIcon(state == ToggleableState.On, null, Modifier.size(KliszaIconSizes.action), LocalContentColor.current)
                Text(stringResource(R.string.favorites), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
