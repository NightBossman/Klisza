package pl.nightbosman.klisza.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.text.Collator
import pl.nightbosman.klisza.core.model.PolishFormats

/** Counts open menus, so a single layer under all popups dims the screen. */
@Stable
class MenuScrimState {
    internal var open by mutableIntStateOf(0)
    val visible: Boolean get() = open > 0
}

val LocalMenuScrim = staticCompositionLocalOf<MenuScrimState?> { null }

/** Dims the content with the theme's dialog dim amount while any [KliszaDropdownMenu] is open. */
@Composable
fun MenuScrimHost(content: @Composable () -> Unit) {
    val state = remember { MenuScrimState() }
    val context = LocalContext.current
    val dim = remember(context) {
        context.obtainStyledAttributes(intArrayOf(android.R.attr.backgroundDimAmount)).use { it.getFloat(0, .6f) }
    }
    CompositionLocalProvider(LocalMenuScrim provides state) {
        Box {
            content()
            MenuScrimOverlay(state, dim, Modifier.matchParentSize())
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MenuScrimOverlay(state: MenuScrimState, dim: Float, modifier: Modifier) {
    val spec = if (LocalKliszaAnimationsEnabled.current) MaterialTheme.motionScheme.fastEffectsSpec<Float>() else snap()
    val alpha = animateFloatAsState(if (state.visible) dim else 0f, spec, label = "menuScrim")
    Spacer(modifier.testTag("menu_scrim").drawBehind {
        if (alpha.value > 0f) drawRect(Color.Black, alpha = alpha.value)
    })
}

@Composable
fun KliszaDropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    val scrim = LocalMenuScrim.current
    if (expanded && scrim != null) DisposableEffect(scrim) {
        scrim.open++
        onDispose { scrim.open-- }
    }
    DropdownMenu(expanded, onDismissRequest, modifier, content = content)
}

/** One menu row; every row carries its own Lucide icon (DS-IKONY-3). A non-null [checked] adds a switch. */
class KliszaMenuEntry(val label: String, val icon: ImageVector, val enabled: Boolean = true,
    val tag: String? = null, val checked: Boolean? = null, val onClick: () -> Unit)

@Composable
fun KliszaMenuItem(entry: KliszaMenuEntry, close: () -> Unit, color: Color = Color.Unspecified) {
    val tint = if (color.isSpecified) color else LocalContentColor.current
    DropdownMenuItem(text = { Text(entry.label, color = color) }, onClick = { close(); entry.onClick() },
        modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget).then(entry.tag?.let { Modifier.testTag(it) } ?: Modifier)
            .then(entry.checked?.let { checked -> Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            } } ?: Modifier),
        enabled = entry.enabled,
        leadingIcon = { Icon(entry.icon, null, Modifier.size(KliszaIconSizes.action), tint = tint) },
        trailingIcon = entry.checked?.let { checked -> { Switch(checked, onCheckedChange = null, enabled = entry.enabled) } })
}

/** Rows in Polish alphabetical order, then the destructive row under a divider. */
@Composable
fun KliszaSortedMenuItems(entries: List<KliszaMenuEntry>, close: () -> Unit, destructive: KliszaMenuEntry? = null) {
    val sorted = remember(entries) {
        val collator = Collator.getInstance(PolishFormats.locale)
        entries.sortedWith(compareBy(collator) { it.label })
    }
    sorted.forEach { KliszaMenuItem(it, close) }
    if (destructive != null) {
        if (sorted.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp).testTag("menu_divider"),
            thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        KliszaMenuItem(destructive, close, MaterialTheme.colorScheme.error)
    }
}
