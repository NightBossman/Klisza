package pl.nightbosman.klisza.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.MediaSortDialog
import pl.nightbosman.klisza.albums.AlbumSnackbarHost
import pl.nightbosman.klisza.ciemnia.CiemniaIndicator
import pl.nightbosman.klisza.ciemnia.CiemniaStatusIcon
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import kotlin.math.abs
import kotlin.math.roundToInt
import pl.nightbosman.klisza.core.model.*

internal val LocalGalleryTopPadding = compositionLocalOf { 0.dp }
internal val LocalGalleryBottomPadding = compositionLocalOf { 0.dp }
internal val LocalGalleryVisibleTopInset = compositionLocalOf<() -> Int> { { 0 } }
internal val LocalGalleryRevealTopBar = compositionLocalOf<() -> Unit> { {} }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GalleryShell(tab: GalleryTab, onTab: (GalleryTab) -> Unit, onSettings: () -> Unit,
    onCiemnia: () -> Unit, photos: @Composable () -> Unit, albums: @Composable () -> Unit,
    indexProgress: @Composable () -> Unit = {}, selection: SelectionSummary? = null,
    onClearSelection: () -> Unit = {}, sort: MediaSort = MediaSort(), onSort: ((MediaSort) -> Unit)? = null,
    selectionActions: @Composable () -> Unit = {}, notice: SnackbarHostState? = null,
    onAlbumsDisplay: (() -> Unit)? = null, onStats: (() -> Unit)? = null, onCleaner: (() -> Unit)? = null,
    ciemnia: CiemniaIndicator = CiemniaIndicator(), keepPagesWarm: Boolean = false,
    showNotice: () -> Boolean = { true }, ciemniaFlow: StateFlow<CiemniaIndicator>? = null) {
    val selecting = selection != null
    val currentSelecting by rememberUpdatedState(selecting)
    BackHandler(enabled = selecting, onBack = onClearSelection)
    val pager = rememberPagerState(initialPage = tab.ordinal, pageCount = { GalleryTab.entries.size })
    val animations = LocalKliszaAnimationsEnabled.current
    val currentAnimations by rememberUpdatedState(animations)
    val barScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val defaultBarHeight = with(density) { 64.dp.roundToPx() }
    var barOffset by rememberSaveable { mutableFloatStateOf(0f) }
    var barHeight by remember { mutableIntStateOf(defaultBarHeight) }
    var barSnapJob by remember { mutableStateOf<Job?>(null) }
    var progressHeight by remember { mutableIntStateOf(0) }
    var selectionBarHeight by remember { mutableIntStateOf(defaultBarHeight) }
    val animateBarTo = remember(barScope) {
        { target: Float ->
            barSnapJob?.cancel()
            val clamped = target.coerceIn(-barHeight.toFloat(), 0f)
            if (barOffset != clamped) {
                if (!currentAnimations) barOffset = clamped
                else {
                    val start = barOffset
                    val spec = if (clamped == 0f) KliszaMotion.barEnter() else KliszaMotion.barExit()
                    barSnapJob = barScope.launch {
                        animate(start, clamped, animationSpec = spec) { value, _ -> barOffset = value }
                        barOffset = clamped
                    }
                }
            }
        }
    }
    val scroll = remember(animateBarTo) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val delta = consumed.y + available.y.coerceAtLeast(0f)
                if (!currentSelecting && delta != 0f) {
                    barSnapJob?.cancel()
                    barOffset = (barOffset + delta).coerceIn(-barHeight.toFloat(), 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!currentSelecting && barHeight > 0) {
                    val minOffset = -barHeight.toFloat()
                    if (barOffset > minOffset + 1f && barOffset < -1f) {
                        val reveal = available.y > 0f || -barOffset < barHeight / 2f
                        animateBarTo(if (reveal) 0f else minOffset)
                    }
                }
                return Velocity.Zero
            }
        }
    }
    val revealTopBar = remember(animateBarTo) { { animateBarTo(0f) } }
    LaunchedEffect(tab, selecting) {
        animateBarTo(0f)
        if (pager.currentPage != tab.ordinal) {
            if (animations) pager.animateScrollToPage(tab.ordinal, animationSpec = KliszaMotion.pagerSpec())
            else pager.scrollToPage(tab.ordinal)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { onTab(GalleryTab.entries[it]) }
    }
    val topInsets = WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize().windowInsetsPadding(topInsets)
        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)) {
        val topPadding = with(density) { (barHeight + progressHeight).toDp() }
        val bottomPadding = with(density) { if (selecting) selectionBarHeight.toDp() else 0.dp }
        // Lambda defers barOffset reads to scrollbar layout/draw so scrolling triggers zero recompositions.
        val visibleTopInset = remember {
            { ((barHeight + barOffset.coerceIn(-barHeight.toFloat(), 0f)).roundToInt() + progressHeight).coerceAtLeast(0) }
        }
        // Overlays keep the pager fixed so bar collapse or selection mode never resizes both tabs.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(
                LocalGalleryTopPadding provides topPadding,
                LocalGalleryBottomPadding provides bottomPadding,
                LocalGalleryVisibleTopInset provides visibleTopInset,
                LocalGalleryRevealTopBar provides revealTopBar,
            ) {
                HorizontalPager(pager, Modifier.fillMaxSize().testTag("gallery_pages").nestedScroll(scroll),
                    beyondViewportPageCount = if (keepPagesWarm) 1 else 0,
                    flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = KliszaMotion.pagerSpec()),
                    userScrollEnabled = !selecting, key = { GalleryTab.entries[it].name }) { page ->
                    PagerPage(pager, page) {
                        if (page == GalleryTab.PHOTOS.ordinal) photos() else albums()
                    }
                }
            }
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                val barModifier = Modifier.testTag("gallery_bar").clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        if (barHeight != placeable.height) barHeight = placeable.height
                        val offset = barOffset.coerceIn(-placeable.height.toFloat(), 0f).roundToInt()
                        layout(placeable.width, placeable.height + offset) { placeable.placeRelative(0, offset) }
                    }
                Box(barModifier.fillMaxWidth()) {
                    GalleryTopBar(tab, pager, onTab, onSettings, onCiemnia,
                        if (selecting) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier,
                        sort, onSort.takeIf { tab == GalleryTab.PHOTOS },
                        onAlbumsDisplay.takeIf { tab == GalleryTab.ALBUMS }, onStats, onCleaner, ciemnia, ciemniaFlow)
                    KliszaOverlayBarTransition(selection, Modifier.matchParentSize(),
                        slideDirection = -0.35f, slideDistance = 10.dp) { summary ->
                        SelectionTopBar(summary, onClearSelection, Modifier.fillMaxSize())
                    }
                }
                Box(Modifier.fillMaxWidth().onSizeChanged { progressHeight = it.height }) { indexProgress() }
            }
            GallerySnackbar(notice, showNotice, bottomPadding, Modifier.align(Alignment.BottomCenter))
            KliszaOverlayBarTransition(selection, Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { selectionBarHeight = it.height }, slideDirection = 1f, slideDistance = 28.dp) {
                selectionActions()
            }
        }
    }
}

@Composable
private fun GallerySnackbar(notice: SnackbarHostState?, visible: () -> Boolean, bottomPadding: Dp, modifier: Modifier) {
    if (notice != null && visible()) AlbumSnackbarHost(notice, modifier.padding(bottom = bottomPadding))
}

@Composable
private fun PagerPage(pager: PagerState, page: Int, content: @Composable () -> Unit) {
    val visible by remember(pager, page) {
        derivedStateOf { pager.currentPage == page || pager.targetPage == page }
    }
    Box(if (visible) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics { hideFromAccessibility() }) {
        content()
    }
}

@Composable
internal fun SelectionTopBar(selection: SelectionSummary, onClear: () -> Unit, modifier: Modifier = Modifier,
    minHeight: Dp = 64.dp) {
    val size = PolishFormats.bytes(selection.sizeBytes)
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.heightIn(min = minHeight).padding(horizontal = KliszaSpacing.screen), verticalAlignment = Alignment.CenterVertically) {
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
private fun GalleryTopBar(tab: GalleryTab, pager: PagerState, onTab: (GalleryTab) -> Unit, onSettings: () -> Unit,
    onCiemnia: () -> Unit, modifier: Modifier, sort: MediaSort, onSort: ((MediaSort) -> Unit)?,
    onAlbumsDisplay: (() -> Unit)?, onStats: (() -> Unit)?, onCleaner: (() -> Unit)?, ciemnia: CiemniaIndicator,
    ciemniaFlow: StateFlow<CiemniaIndicator>?) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        if (largeText) Column(Modifier.padding(horizontal = KliszaSpacing.screen, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GalleryActions(onSettings, onCiemnia, sort, onSort, onAlbumsDisplay, onStats, onCleaner, ciemnia, ciemniaFlow)
            }
            GalleryTabs(tab, pager, onTab, Modifier.fillMaxWidth())
        } else Row(Modifier.heightIn(min = 64.dp).padding(horizontal = KliszaSpacing.screen),
            verticalAlignment = Alignment.CenterVertically) {
            GalleryTabs(tab, pager, onTab, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            GalleryActions(onSettings, onCiemnia, sort, onSort, onAlbumsDisplay, onStats, onCleaner, ciemnia, ciemniaFlow)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GalleryTabs(tab: GalleryTab, pager: PagerState, onTab: (GalleryTab) -> Unit, modifier: Modifier) {
    val photosInteraction = remember { MutableInteractionSource() }
    val albumsInteraction = remember { MutableInteractionSource() }
    val photosPressed by photosInteraction.collectIsPressedAsState()
    val albumsPressed by albumsInteraction.collectIsPressedAsState()
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val segmentHeight = with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() + 16.dp }.coerceAtLeast(40.dp)
    val pressAnim = remember { Animatable(0f) }
    val pressed = photosPressed || albumsPressed
    LaunchedEffect(pressed, animations) {
        val target = if (pressed) 1f else 0f
        if (!animations) pressAnim.snapTo(target)
        else pressAnim.animateTo(target, motion.fastSpatialSpec())
    }
    val indicatorColor = MaterialTheme.colorScheme.primaryContainer
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val unselectedColor = MaterialTheme.colorScheme.onSurface
    Box(modifier.height(segmentHeight + 8.dp).selectableGroup()) {
        Box(Modifier.fillMaxWidth().height(segmentHeight).align(Alignment.Center)
            .background(containerColor, KliszaShapes.button))
        Box(Modifier.fillMaxWidth(0.5f).height(segmentHeight).align(Alignment.CenterStart)
            .graphicsLayer {
                val position = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                translationX = position * size.width
            }
            .drawBehind {
                val r = (size.height / 2f) + (12.dp.toPx() - size.height / 2f) * pressAnim.value.coerceIn(0f, 1f)
                drawRoundRect(indicatorColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
            })
        Row(Modifier.fillMaxSize()) {
            GalleryTab.entries.forEach { entry ->
                Box(Modifier.weight(1f).fillMaxHeight().testTag("tab_${entry.name}").selectable(
                    selected = entry == tab, role = Role.Tab,
                    interactionSource = if (entry == GalleryTab.PHOTOS) photosInteraction else albumsInteraction,
                    indication = null, onClick = {
                        onTab(entry)
                        if (pager.currentPage != entry.ordinal) {
                            scope.launch {
                                if (animations) pager.animateScrollToPage(entry.ordinal, animationSpec = KliszaMotion.pagerSpec())
                                else pager.scrollToPage(entry.ordinal)
                            }
                        }
                    }), contentAlignment = Alignment.Center) {
                    GalleryTabLabel(entry, pager, selectedColor, unselectedColor)
                }
            }
        }
    }
}

@Composable
private fun GalleryTabLabel(entry: GalleryTab, pager: PagerState, selectedColor: Color, unselectedColor: Color) {
    val color by remember(pager, entry, selectedColor, unselectedColor) {
        derivedStateOf {
            val position = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
            lerp(unselectedColor, selectedColor, (1f - abs(position - entry.ordinal)).coerceIn(0f, 1f))
        }
    }
    Text(stringResource(if (entry == GalleryTab.PHOTOS) R.string.photos_title else R.string.albums_title),
        style = MaterialTheme.typography.labelLarge, color = color)
}

@Composable
private fun GalleryActions(onSettings: () -> Unit, onCiemnia: () -> Unit, sort: MediaSort, onSort: ((MediaSort) -> Unit)?,
    onAlbumsDisplay: (() -> Unit)?, onStats: (() -> Unit)?, onCleaner: (() -> Unit)?, ciemnia: CiemniaIndicator,
    ciemniaFlow: StateFlow<CiemniaIndicator>?) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var sortPicker by rememberSaveable { mutableStateOf(false) }
    KliszaModalSlot(sortPicker && onSort != null) { visible, onExited ->
        if (onSort != null) MediaSortDialog(sort, { sortPicker = false }, { onSort(it); sortPicker = false }, visible, onExited)
    }
    BackHandler(enabled = menu) { menu = false }
    CiemniaStatusIcon(ciemniaFlow, ciemnia, onCiemnia)
    Box {
        IconButton({ menu = true }, Modifier.size(KliszaSpacing.touchTarget)) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.gallery_menu), Modifier.size(KliszaIconSizes.action))
        }
        KliszaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (onSort != null) KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.sort_title), KliszaIcons.ArrowUpDown) { sortPicker = true }, { menu = false })
            if (onAlbumsDisplay != null) KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.albums_display), KliszaIcons.LayoutGrid, onClick = onAlbumsDisplay), { menu = false })
            if (onCleaner != null) KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.cleaner_title), KliszaIcons.Sparkles, onClick = onCleaner), { menu = false })
            if (onStats != null) KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.stats_title), KliszaIcons.ChartColumn, onClick = onStats), { menu = false })
            KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.settings_title), KliszaIcons.Settings, onClick = onSettings), { menu = false })
        }
    }
}
