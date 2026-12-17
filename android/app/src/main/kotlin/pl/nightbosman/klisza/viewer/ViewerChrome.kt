package pl.nightbosman.klisza.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.kliszaViewerColors
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.icons.Ciemnia
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Edit
import pl.nightbosman.klisza.core.designsystem.icons.Info
import pl.nightbosman.klisza.core.designsystem.icons.Trash2
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.photos.FavoriteIcon

/** If system bars do not begin moving shortly after request, Klisza animates controls on its own. */
private const val SYSTEM_BARS_START_TIMEOUT_MS = 90L
private const val SYSTEM_BARS_FINISH_TIMEOUT_MS = 380L

/** 1 when the controls are fully shown. When Klisza drives the system bars, this follows the status bar's own
 *  animation, so the controls and the bars move as one; otherwise it animates by itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun viewerChromeProgress(visible: Boolean, followSystemBars: Boolean): State<Float> {
    val animations = LocalKliszaAnimationsEnabled.current
    val density = LocalDensity.current
    val bars = WindowInsets.statusBars
    val full = WindowInsets.statusBarsIgnoringVisibility
    val target = if (visible) 1f else 0f
    val own = remember { Animatable(target) }
    var followBars by remember { mutableStateOf(false) }
    var everVisible by remember { mutableStateOf(visible) }
    if (visible) everVisible = true
    val barsFraction = remember(bars, full, density) {
        { full.getTop(density).takeIf { it > 0 }?.let { (bars.getTop(density).toFloat() / it).coerceIn(0f, 1f) } }
    }
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    LaunchedEffect(target, followSystemBars, animations) {
        // Opening Viewer directly in HIDDEN mode must not flash controls while system bars finish hiding.
        if (!everVisible) {
            followBars = false
            own.snapTo(0f)
            return@LaunchedEffect
        }
        val initial = barsFraction()
        if (followSystemBars && animations && initial != null) {
            followBars = true
            val started = withTimeoutOrNull(SYSTEM_BARS_START_TIMEOUT_MS) {
                snapshotFlow { barsFraction() }.first {
                    it == null || abs(it - target) < .001f || abs(it - initial) > .01f
                }
            }
            val reached = if (started != null) {
                withTimeoutOrNull(SYSTEM_BARS_FINISH_TIMEOUT_MS) {
                    snapshotFlow { barsFraction() }.first { it == null || abs(it - target) < .001f }
                }
            } else null
            if (reached != null) {
                own.snapTo(target)
                // Stop mirroring once hidden so transient system bar peeks do not pop controls back open.
                if (target == 0f) followBars = false
                return@LaunchedEffect
            }
            own.snapTo(barsFraction() ?: own.value)
        }
        followBars = false
        if (animations) own.animateTo(target, spec) else own.snapTo(target)
    }
    return remember(barsFraction) { derivedStateOf { if (followBars) barsFraction() ?: own.value else own.value } }
}

/** Five fixed actions; one that does not apply here stays in place, disabled, so the bar never shifts. */
@Composable
internal fun ViewerBottomBar(modifier: Modifier = Modifier, enabled: Boolean, favoriteItem: GridMediaItem?,
    onToggleFavorite: (String) -> Unit, onSend: (() -> Unit)?, onEdit: () -> Unit, onTrash: (() -> Unit)?,
    onDetails: (() -> Unit)?, aboveActions: @Composable () -> Unit) {
    val colors = kliszaViewerColors()
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.windowInsetsPadding(viewerStableInsets.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = KliszaSpacing.screen, vertical = KliszaSpacing.unit)) { aboveActions() }
        val content = colors.content
        // A solid band that continues the navigation bar below it, raised a little above the gesture area.
        Row(Modifier.fillMaxWidth().background(colors.background)
            .windowInsetsPadding(viewerStableInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = KliszaSpacing.screen, end = KliszaSpacing.screen, top = KliszaSpacing.unit,
                bottom = KliszaSpacing.unit * 3)
            .testTag("viewer_bottom_bar"), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            ViewerBarButton(KliszaIcons.Edit, stringResource(R.string.viewer_edit), enabled, true, content,
                Modifier.testTag("viewer_edit"), onEdit)
            val favorite = favoriteItem?.isFavorite == true
            val state = stringResource(if (favorite) R.string.favorite_on else R.string.favorite_off)
            IconToggleButton(checked = favorite, onCheckedChange = { favoriteItem?.let { onToggleFavorite(it.mediaId) } },
                enabled = enabled && favoriteItem != null, modifier = Modifier.size(KliszaSpacing.touchTarget)
                    .testTag("viewer_favorite").semantics { stateDescription = state }) {
                FavoriteIcon(favorite, stringResource(R.string.favorites), Modifier.size(KliszaIconSizes.action),
                    viewerActionTint(favoriteItem != null, content), resetKey = favoriteItem?.mediaId)
            }
            ViewerBarButton(KliszaIcons.Ciemnia, stringResource(R.string.ciemnia_send_to), enabled, onSend != null, content,
                Modifier.testTag("viewer_send")) { onSend?.invoke() }
            ViewerBarButton(KliszaIcons.Trash2, stringResource(R.string.trash_action), enabled, onTrash != null, content,
                Modifier.testTag("viewer_trash")) { onTrash?.invoke() }
            ViewerBarButton(KliszaIcons.Info, stringResource(R.string.viewer_details), enabled, onDetails != null, content,
                Modifier.testTag("viewer_details")) { onDetails?.invoke() }
        }
    }
}

@Composable
private fun ViewerBarButton(icon: ImageVector, label: String, enabled: Boolean, available: Boolean, content: Color,
    modifier: Modifier, onClick: () -> Unit) {
    // Only dim genuinely unavailable actions; transitions disable clicks without flashing icons grey.
    IconButton(onClick, enabled = enabled && available, modifier = modifier.size(KliszaSpacing.touchTarget)) {
        Icon(icon, label, Modifier.size(KliszaIconSizes.action), tint = viewerActionTint(available, content))
    }
}

private fun viewerActionTint(enabled: Boolean, content: Color) = if (enabled) content else content.copy(alpha = .38f)

/** Insets that do not change while the bars hide, so the controls slide instead of jumping. */
internal val viewerStableInsets: WindowInsets
    @OptIn(ExperimentalLayoutApi::class) @Composable get() = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)
