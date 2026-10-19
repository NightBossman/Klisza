package pl.nightbosman.klisza.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import kotlin.math.roundToInt

@Composable
fun GalleryShell(tab: GalleryTab, onTab: (GalleryTab) -> Unit, onSettings: () -> Unit,
    onCiemnia: () -> Unit, photos: @Composable () -> Unit, albums: @Composable () -> Unit,
    indexProgress: @Composable () -> Unit = {}) {
    val pager = rememberPagerState(initialPage = tab.ordinal, pageCount = { GalleryTab.entries.size })
    val animations = LocalKliszaAnimationsEnabled.current
    var barOffset by rememberSaveable { mutableFloatStateOf(0f) }
    var barHeight by remember { mutableIntStateOf(0) }
    val scroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                barOffset = (barOffset + available.y).coerceIn(-barHeight.toFloat(), 0f)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(tab) {
        barOffset = 0f
        if (pager.currentPage != tab.ordinal) {
            if (animations) pager.animateScrollToPage(tab.ordinal) else pager.scrollToPage(tab.ordinal)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { onTab(GalleryTab.entries[it]) }
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).navigationBarsPadding()) {
        GalleryTopBar(tab, onTab, onSettings, onCiemnia, Modifier.testTag("gallery_bar").clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val offset = barOffset.coerceIn(-placeable.height.toFloat(), 0f).roundToInt()
                layout(placeable.width, placeable.height + offset) { placeable.placeRelative(0, offset) }
            }.onSizeChanged { barHeight = it.height })
        indexProgress()
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().testTag("gallery_pages").nestedScroll(scroll),
            key = { GalleryTab.entries[it].name }) { page ->
            if (page == GalleryTab.PHOTOS.ordinal) photos() else albums()
        }
    }
}

@Composable
private fun GalleryTopBar(tab: GalleryTab, onTab: (GalleryTab) -> Unit, onSettings: () -> Unit,
    onCiemnia: () -> Unit, modifier: Modifier) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        if (largeText) Column(Modifier.padding(horizontal = KliszaSpacing.screen, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GalleryActions(onSettings, onCiemnia) }
            GalleryTabs(tab, onTab, Modifier.fillMaxWidth())
        } else Row(Modifier.heightIn(min = 64.dp).padding(horizontal = KliszaSpacing.screen),
            verticalAlignment = Alignment.CenterVertically) {
            GalleryTabs(tab, onTab, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            GalleryActions(onSettings, onCiemnia)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GalleryTabs(tab: GalleryTab, onTab: (GalleryTab) -> Unit, modifier: Modifier) {
    val photosInteraction = remember { MutableInteractionSource() }
    val albumsInteraction = remember { MutableInteractionSource() }
    val photosPressed by photosInteraction.collectIsPressedAsState()
    val albumsPressed by albumsInteraction.collectIsPressedAsState()
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val segmentHeight = with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() + 16.dp }.coerceAtLeast(40.dp)
    val corner by animateDpAsState(if (photosPressed || albumsPressed) 12.dp else segmentHeight / 2,
        if (animations) motion.fastSpatialSpec() else snap(), label = "tabShape")
    BoxWithConstraints(modifier.height(segmentHeight + 8.dp).selectableGroup()) {
        val width = maxWidth / 2
        val offset by animateDpAsState(if (tab == GalleryTab.PHOTOS) 0.dp else width,
            if (animations) motion.defaultSpatialSpec() else snap(), label = "tabPosition")
        Box(Modifier.fillMaxWidth().height(segmentHeight).align(Alignment.Center)
            .background(MaterialTheme.colorScheme.surfaceContainer, KliszaShapes.button))
        Box(Modifier.offset(x = offset).width(width).height(segmentHeight).align(Alignment.CenterStart)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(corner)))
        Row(Modifier.fillMaxSize()) {
            GalleryTab.entries.forEach { entry ->
                Box(Modifier.weight(1f).fillMaxHeight().testTag("tab_${entry.name}").selectable(
                    selected = entry == tab, role = Role.Tab,
                    interactionSource = if (entry == GalleryTab.PHOTOS) photosInteraction else albumsInteraction,
                    indication = null, onClick = { onTab(entry) }), contentAlignment = Alignment.Center) {
                    Text(stringResource(if (entry == GalleryTab.PHOTOS) R.string.photos_title else R.string.albums_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (entry == tab) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun GalleryActions(onSettings: () -> Unit, onCiemnia: () -> Unit) {
    var menu by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = menu) { menu = false }
    CiemniaStatusIcon(onCiemnia)
    Box {
        IconButton({ menu = true }, Modifier.size(KliszaSpacing.touchTarget)) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.gallery_menu), Modifier.size(KliszaIconSizes.action))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.settings_title)) },
                onClick = { menu = false; onSettings() }, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget),
                leadingIcon = { Icon(KliszaIcons.Settings, null, Modifier.size(KliszaIconSizes.action)) })
        }
    }
}

@Composable
private fun CiemniaStatusIcon(onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(KliszaSpacing.touchTarget)) {
        Box(Modifier.size(KliszaIconSizes.action)) {
            Icon(KliszaIcons.Ciemnia, stringResource(R.string.ciemnia_unpaired_status),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.size(6.dp).align(Alignment.TopEnd)
                .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
        }
    }
}
