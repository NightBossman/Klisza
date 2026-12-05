package pl.nightbosman.klisza

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.icons.ArrowLeft
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource

/** Shift that puts the arrow glyph, not the 48 dp touch target, on the content edge. */
internal val BackButtonInset = (KliszaSpacing.touchTarget - KliszaIconSizes.action) / 2

@Composable
internal fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentColor: Color = Color.Unspecified) {
    val colors = if (contentColor == Color.Unspecified) IconButtonDefaults.iconButtonColors()
        else IconButtonDefaults.iconButtonColors(contentColor = contentColor)
    IconButton(onBack, modifier.size(KliszaSpacing.touchTarget).testTag("navigation_back"), enabled = enabled,
        colors = colors) {
        Icon(KliszaIcons.ArrowLeft, stringResource(R.string.navigation_back), Modifier.size(KliszaIconSizes.action))
    }
}

/** Screen heading with the back arrow in the same line, aligned with the content below. */
@Composable
internal fun BackTitle(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    style: TextStyle = MaterialTheme.typography.headlineMedium) {
    Row(modifier.fillMaxWidth().offset(x = -BackButtonInset), verticalAlignment = Alignment.CenterVertically) {
        BackButton(onBack, enabled = enabled)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = style)
    }
}
