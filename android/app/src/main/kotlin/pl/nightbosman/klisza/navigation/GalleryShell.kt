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
import pl.nightbosman.klisza.MediaSortDialog
import pl.nightbosman.klisza.albums.AlbumSnackbarHost
import pl.nightbosman.klisza.ciemnia.CiemniaIndicator
import pl.nightbosman.klisza.ciemnia.CiemniaStatusIcon
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import kotlin.math.roundToInt
import pl.nightbosman.klisza.core.model.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GalleryShell(tab: GalleryTab, onTab: (GalleryTab) -> Unit, onSettings: () -> Unit,
    onCiemnia: () -> Unit, photos: @Composable () -> Unit, albums: @Composable () -> Unit,
    indexProgress: @Composable () -> Unit = {}, selection: SelectionSummary? = null,
    onClearSelection: () -> Unit = {}, sort: MediaSort = MediaSort(), onSort: ((MediaSort) -> Unit)? = null,
    selectionActions: @Composable () -> Unit = {}, notice: SnackbarHostState? = null,
    onAlbumsDisplay: (() -> Unit)? = null, onStats: (() -> Unit)? = null, onCleaner: (() -> Unit)? = null,
    ciemnia: CiemniaIndicator = CiemniaIndicator(), onNewAlbum: (() -> Unit)? = null) {
    val selecting = selection != null
    val currentSelecting by rememberUpdatedState(selecting)
    BackHandler(enabled = selecting, onBack = onClearSelection)
    val pager = rememberPagerState(initialPage = tab.ordinal, pageCount = { GalleryTab.entries.size })
    val animations = LocalKliszaAnimationsEnabled.current
    var barOffset by rememberSaveable { mutableFloatStateOf(0f) }
    var barHeight by remember { mutableIntStateOf(0) }
    val scroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!currentSelecting) barOffset = (barOffset + available.y).coerceIn(-barHeight.toFloat(), 0f)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(tab, selecting) {
        barOffset = 0f
        if (pager.currentPage != tab.ordinal) {
            if (animations) pager.animateScrollToPage(tab.ordinal) else pager.scrollToPage(tab.ordinal)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { onTab(GalleryTab.entries[it]) }
    }
    val topInsets = WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize().windowInsetsPadding(topInsets)
        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)) {
        val barModifier = Modifier.testTag("gallery_bar").clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val offset = barOffset.coerceIn(-placeable.height.toFloat(), 0f).roundToInt()
                layout(placeable.width, placeable.height + offset) { placeable.placeRelative(0, offset) }
            }.onSizeChanged { barHeight = it.height }
        if (selection == null) GalleryTopBar(tab, onTab, onSettings, onCiemnia, barModifier, sort,
            onSort.takeIf { tab == GalleryTab.PHOTOS }, onAlbumsDisplay.takeIf { tab == GalleryTab.ALBUMS }, onStats, onCleaner, ciemnia,
            onNewAlbum.takeIf { tab == GalleryTab.ALBUMS })
        else SelectionTopBar(selection, onClearSelection, barModifier)
        indexProgress()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(pager, Modifier.fillMaxSize().testTag("gallery_pages").nestedScroll(scroll),
                userScrollEnabled = !selecting, key = { GalleryTab.entries[it].name }) { page ->
                if (page == GalleryTab.PHOTOS.ordinal) photos() else albums()
            }
            if (notice != null) AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter))
        }
        if (selecting) selectionActions()
    }
}

@Composable
internal fun SelectionTopBar(selection: SelectionSummary, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val size = PolishFormats.bytes(selection.sizeBytes)
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = KliszaSpacing.screen), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.selection_count, PolishFormats.number().format(selection.count), size,
                PolishFormats.number().format(selection.onPc)), Modifier.weight(1f).testTag("selection_count")
                .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelLarge)
            val close = stringResource(R.string.selection_close)
            KliszaTextButton(onClear, Modifier.testTag("selection_close").semantics { contentDescription = close }) {
                Text(stringResource(R.string.claim_folders_done))
            }
        }
    }
}

@Composable
private fun GalleryTopBar(tab: GalleryTab, onTab: (GalleryTab) -> Unit, onSettings: () -> Unit,
    onCiemnia: () -> Unit, modifier: Modifier, sort: MediaSort, onSort: ((MediaSort) -> Unit)?,
    onAlbumsDisplay: (() -> Unit)?, onStats: (() -> Unit)?, onCleaner: (() -> Unit)?, ciemnia: CiemniaIndicator,
    onNewAlbum: (() -> Unit)?) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        if (largeText) Column(Modifier.padding(horizontal = KliszaSpacing.screen, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GalleryActions(onSettings, onCiemnia, sort, onSort, onAlbumsDisplay, onStats, onCleaner, ciemnia, onNewAlbum)
            }
            GalleryTabs(tab, onTab, Modifier.fillMaxWidth())
        } else Row(Modifier.heightIn(min = 64.dp).padding(horizontal = KliszaSpacing.screen),
            verticalAlignment = Alignment.CenterVertically) {
            GalleryTabs(tab, onTab, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            GalleryActions(onSettings, onCiemnia, sort, onSort, onAlbumsDisplay, onStats, onCleaner, ciemnia, onNewAlbum)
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
private fun GalleryActions(onSettings: () -> Unit, onCiemnia: () -> Unit, sort: MediaSort, onSort: ((MediaSort) -> Unit)?,
    onAlbumsDisplay: (() -> Unit)?, onStats: (() -> Unit)?, onCleaner: (() -> Unit)?, ciemnia: CiemniaIndicator,
    onNewAlbum: (() -> Unit)?) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var sortPicker by rememberSaveable { mutableStateOf(false) }
    if (sortPicker && onSort != null) MediaSortDialog(sort, { sortPicker = false }, { onSort(it); sortPicker = false })
    BackHandler(enabled = menu) { menu = false }
    CiemniaStatusIcon(ciemnia, onCiemnia)
    Box {
        IconButton({ menu = true }, Modifier.size(KliszaSpacing.touchTarget)) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.gallery_menu), Modifier.size(KliszaIconSizes.action))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (onSort != null) DropdownMenuItem(text = { Text(stringResource(R.string.sort_title)) },
                onClick = { menu = false; sortPicker = true }, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget),
                leadingIcon = { Icon(KliszaIcons.ArrowUpDown, null, Modifier.size(KliszaIconSizes.action)) })
            if (onAlbumsDisplay != null) DropdownMenuItem(text = { Text(stringResource(R.string.albums_display)) },
                onClick = { menu = false; onAlbumsDisplay() }, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget))
            if (onCleaner != null) DropdownMenuItem(text = { Text(stringResource(R.string.cleaner_title)) },
                onClick = { menu = false; onCleaner() }, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget))
            if (onStats != null) DropdownMenuItem(text = { Text(stringResource(R.string.stats_title)) },
                onClick = { menu = false; onStats() }, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget),
                leadingIcon = { Icon(KliszaIcons.ChartColumn, null, Modifier.size(KliszaIconSizes.action)) })
            DropdownMenuItem(text = { Text(stringResource(R.string.settings_title)) },
                onClick = { menu = false; onSettings() }, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget),
                leadingIcon = { Icon(KliszaIcons.Settings, null, Modifier.size(KliszaIconSizes.action)) })
        }
    }
    if (onNewAlbum != null) IconButton(onNewAlbum, Modifier.size(KliszaSpacing.touchTarget).testTag("albums_new")) {
        Icon(KliszaIcons.FolderPlus, stringResource(R.string.new_album), Modifier.size(KliszaIconSizes.action))
    }
}
