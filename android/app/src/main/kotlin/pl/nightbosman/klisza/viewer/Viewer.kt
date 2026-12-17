package pl.nightbosman.klisza.viewer

import android.net.Uri

import android.graphics.Bitmap
import android.graphics.drawable.AnimatedImageDrawable
import android.view.View
import android.widget.ImageView
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.AlbumSnackbarHost
import pl.nightbosman.klisza.albums.LocalThumbnailPeek
import pl.nightbosman.klisza.albums.galleryUri
import pl.nightbosman.klisza.albums.inPrivateAlbum
import pl.nightbosman.klisza.core.data.IndexedViewerDetails
import pl.nightbosman.klisza.core.data.ViewerMetadata
import pl.nightbosman.klisza.core.designsystem.KliszaBottomSheetPresence
import pl.nightbosman.klisza.core.designsystem.KliszaMotion
import pl.nightbosman.klisza.core.designsystem.KliszaMotionScheme
import pl.nightbosman.klisza.core.designsystem.KliszaSectionTransition
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.kliszaViewerColors
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.media.MotionPhoto
import pl.nightbosman.klisza.core.media.ViewerImage
import pl.nightbosman.klisza.core.media.ViewerImageKey
import pl.nightbosman.klisza.core.media.loadMotionPhoto
import pl.nightbosman.klisza.core.media.loadViewerAnimation
import pl.nightbosman.klisza.core.media.loadViewerImage
import pl.nightbosman.klisza.core.model.GridDensity
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.navigation.ViewerState
import pl.nightbosman.klisza.photos.request

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Viewer(items: List<GridMediaItem>, state: ViewerState, opening: ViewerOpening?,
    tile: (String) -> ViewerTile?, onClose: () -> Unit, onPage: (String) -> Unit, onToggleChrome: () -> Unit,
    observeMetadata: ((String) -> Flow<ViewerMetadata?>)? = null,
    observeDetails: ((String) -> Flow<IndexedViewerDetails?>)? = null,
    videoMuted: Boolean = false, onVideoMuted: ((Boolean) -> Unit)? = null,
    loadVideoPosition: (suspend (GridMediaItem) -> Long)? = null,
    saveVideoPosition: ((GridMediaItem, Long) -> Unit)? = null,
    onToggleFavorite: ((String) -> Unit)? = null, notice: SnackbarHostState = remember { SnackbarHostState() },
    originalUri: Pair<String, Uri>? = null, onWatermark: ((GridMediaItem, Uri) -> Unit)? = null,
    onAddToAlbum: ((GridMediaItem) -> Unit)? = null, onSetCover: ((String) -> Unit)? = null,
    onRename: ((String) -> Unit)? = null, onTrash: ((String) -> Unit)? = null,
    localUris: Map<String, Uri> = emptyMap(), onOpen: ((String) -> Unit)? = null,
    onSend: ((GridMediaItem) -> Unit)? = null, followSystemBars: Boolean = false,
    initialIndex: Int = -1, syncPageKey: Any? = null,
    onCoverProgress: ((() -> Float) -> Unit)? = null) {
    val animations = LocalKliszaAnimationsEnabled.current
    val scheme = MaterialTheme.motionScheme
    val tileBackground = MaterialTheme.colorScheme.surfaceContainer
    val motion = remember { ViewerMotion(opening, animations) }
    val readCover = remember(motion) { { motion.opacity } }
    SideEffect { onCoverProgress?.invoke(readCover) }
    val scope = rememberCoroutineScope()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val context = LocalContext.current
    fun uriFor(item: GridMediaItem): Uri =
        originalUri?.takeIf { item.mediaId == it.first }?.second ?: localUris[item.mediaId] ?: item.galleryUri(context)
    val currentClose by rememberUpdatedState(onClose)
    LaunchedEffect(Unit) {
        motion.animate(animations, scheme)
    }
    var sharedPlayer by remember { mutableStateOf<SharedViewerPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose { sharedPlayer?.release(); sharedPlayer = null }
    }
    val metrics = context.resources.displayMetrics
    var viewportSize by remember {
        mutableStateOf(Size(metrics.widthPixels.coerceAtLeast(1), metrics.heightPixels.coerceAtLeast(1)))
    }
    val viewerBackground = kliszaViewerColors().background
    Box(Modifier.fillMaxSize()
        .onSizeChanged { if (it.width > 0 && it.height > 0) viewportSize = Size(it.width, it.height) }
        .onGloballyPositioned { motion.origin = it.positionInRoot() }
        .drawBehind {
            motion.activeTile?.visible?.translate(-motion.origin)?.let {
                drawRect(tileBackground, it.topLeft, it.size)
            }
            drawRect(viewerBackground, alpha = motion.opacity)
        }.testTag("viewer")) {
        if (items.isNotEmpty()) {
            val currentItems by rememberUpdatedState(items)
            // Recreate PagerState when the backing list switches from external fallback to the full album to avoid a frame on page 0.
            val pager = remember(syncPageKey) {
                val start = initialIndex.takeIf { it in currentItems.indices && currentItems[it].mediaId == state.mediaId }
                    ?: currentItems.indexOfFirst { it.mediaId == state.mediaId }.coerceAtLeast(0)
                PagerState(currentPage = start, pageCount = { currentItems.size })
            }
            val latestVideo = remember { mutableStateOf<ViewerVideoPlayback?>(null) }
            var closingFrame by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
            fun close() {
                if (!animations) onClose()
                else if (motion.exit == null) {
                    if (BenchmarkMediaSetup.isolated) markViewerFrame("ViewerCloseInput")
                    val mediaId = currentItems.getOrNull(pager.settledPage)?.mediaId
                    if (mediaId != null) latestVideo.value?.snapshot()?.let { closingFrame = mediaId to it }
                    val target = mediaId?.takeUnless { pager.isScrollInProgress }?.let(tile)
                    motion.startClose(ViewerExit(mediaId, target), scope, animations) { currentClose() }
                }
            }
            BackHandler { close() }
            val pageSpacingPx = with(LocalDensity.current) { viewerPageSpacing.toPx() }
            val pageWidth = viewportSize.width.toFloat() + pageSpacingPx
            val pageOffset = { pager.currentPage - pager.settledPage + pager.currentPageOffsetFraction }
            val lockedToPage = Modifier.graphicsLayer { translationX = -pageOffset() * pageWidth }
            val onPageChanged by rememberUpdatedState(onPage)
            LaunchedEffect(pager) {
                snapshotFlow { currentItems.getOrNull(pager.settledPage)?.mediaId }
                    .filterNotNull().collect { onPageChanged(it) }
            }
            val size = viewportSize
            val visible = state.chrome == ViewerChrome.VISIBLE
            val chromeProgress = viewerChromeProgress(visible, followSystemBars)
            val chromeShown by remember { derivedStateOf { chromeProgress.value > 0f } }
            val haptics = rememberKliszaHaptics()
            val copyFailed = stringResource(ViewerAction.COPY.failure)
            fun showNotice(message: String) {
                scope.launch {
                    notice.currentSnackbarData?.dismiss()
                    notice.showSnackbar(message)
                }
            }
            val editSoon = stringResource(R.string.viewer_edit_soon)
            val editVideoSoon = stringResource(R.string.viewer_edit_soon_video)
            val toggleLabel = stringResource(if (visible) R.string.viewer_hide_chrome else R.string.viewer_show_chrome)
            val settledItem = items.getOrNull(pager.settledPage)
            val currentPageItem = items.getOrNull(pager.currentPage) ?: settledItem
            val privateAlbum = items.first().inPrivateAlbum
            val metadataStore = remember(observeMetadata, privateAlbum) { ViewerMetadataStore(privateAlbum) }
            var sheetFor by if (privateAlbum) remember { mutableStateOf<String?>(null) }
                else rememberSaveable { mutableStateOf<String?>(null) }
            var showDetails by if (privateAlbum) remember { mutableStateOf(false) }
                else rememberSaveable { mutableStateOf(false) }
            var pendingDetailsFor by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(visible, pendingDetailsFor) {
                val target = pendingDetailsFor
                if (visible && target != null) {
                    showDetails = true
                    sheetFor = target
                    pendingDetailsFor = null
                }
            }
            val visitId = settledItem?.mediaId
            var countedId by if (privateAlbum) remember(visitId) { mutableStateOf<String?>(null) }
                else rememberSaveable(visitId) { mutableStateOf<String?>(null) }
            val active = !pager.isScrollInProgress && lifecycle == Lifecycle.State.RESUMED && motion.interactive
            val controlsReady = lifecycle == Lifecycle.State.RESUMED && motion.controlsReady
            // Keep ExoPlayer warm across brief ON_PAUSE dialogs so only ON_STOP tears down the codec.
            val videoReady = lifecycle.isAtLeast(Lifecycle.State.STARTED)
            val videoItem = settledItem?.takeIf { videoReady && it.mediaType == MediaType.VIDEO }
            val videoUri = videoItem?.let {
                remember(it.volumeName, it.mediaStoreId, it.path, originalUri, localUris[it.mediaId]) { uriFor(it) }
            }
            // Defer ExoPlayer construction off the opening frame until controls become ready.
            LaunchedEffect(videoItem != null, motion.controlsReady) {
                if (videoItem != null && motion.controlsReady && sharedPlayer == null) {
                    sharedPlayer = createSharedViewerPlayer(context)
                }
            }
            var videoPosterAspect by remember { mutableStateOf<Pair<String, Float>?>(null) }
            val reportVideoAspect = remember<(String, Float) -> Unit> {
                { id, ratio -> if (videoPosterAspect?.first != id || videoPosterAspect?.second != ratio) videoPosterAspect = id to ratio }
            }
            val player = sharedPlayer
            val video = if (videoItem != null && videoUri != null && player != null) {
                val videoKey: Any = if (originalUri != null && videoUri == originalUri.second) videoUri
                    else listOf(videoUri, videoItem.mediaId, videoItem.generationModified, videoItem.modifiedAtMs, videoItem.sizeBytes)
                key(videoKey) {
                    rememberViewerVideo(videoUri, videoMuted, { loadVideoPosition?.invoke(videoItem) ?: 0L },
                        { position -> saveVideoPosition?.invoke(videoItem, position) }, sharedPlayer = player)
                }
            } else null
            latestVideo.value = video
            // A swiped or closing video keeps playing until it leaves; only its sound fades out.
            LaunchedEffect(video) {
                val playback = video ?: return@LaunchedEffect
                snapshotFlow { (1f - 2f * abs(pageOffset())).coerceIn(0f, 1f) * motion.opacity }
                    .collect(playback::changeFade)
            }
            val zoom = remember(settledItem?.mediaId, settledItem?.generationModified, settledItem?.modifiedAtMs, size) {
                settledItem?.takeIf { it.mediaType == MediaType.IMAGE }?.let {
                    ViewerZoom(Rect(0f, 0f, size.width.toFloat(), size.height.toFloat()))
                }
            }
            val gesture = Modifier.viewerGesture(
                enabled = motion.controlsReady,
                zoom = zoom,
                onDrag = motion::dragTo,
                onRelease = { dismiss -> if (dismiss) close() else motion.restoreDrag(scope, animations, scheme) },
                onSwipeUp = {
                    val target = settledItem?.mediaId
                    if (target != null && motion.interactive) {
                        if (visible) {
                            showDetails = true
                            sheetFor = target
                        } else {
                            pendingDetailsFor = target
                            onToggleChrome()
                        }
                    }
                },
                onFling = { velocity -> zoom?.fling(scope, velocity) },
            )
            HorizontalPager(pager, Modifier.fillMaxSize().then(gesture), key = { items[it].mediaId },
                pageSpacing = viewerPageSpacing,
                beyondViewportPageCount = if (motion.interactive) 1 else 0,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = KliszaMotion.pagerSpec()),
                userScrollEnabled = motion.controlsReady && zoom?.zoomed != true) {
                val item = items[it]
                val settled = item.mediaId == settledItem?.mediaId
                val uri = remember(item.volumeName, item.mediaStoreId, item.path, item.mediaType, originalUri, localUris[item.mediaId]) {
                    uriFor(item)
                }
                val recordOpen = onOpen?.takeIf {
                    settled && active && sheetFor == null && countedId != item.mediaId && !BenchmarkMediaSetup.isolated
                }
                if (observeMetadata != null) CollectMetadata(item.mediaId, observeMetadata, metadataStore)
                // A clip outlives the Private lock, so private items are only shared on purpose.
                val copy: (((Boolean) -> Unit) -> Unit)? = if (item.mediaType == MediaType.IMAGE && !privateAlbum && item.mediaId !in localUris) {
                    { onResult ->
                        scope.launch {
                            val copied = launchViewerActionAsync(context, item, uri, ViewerAction.COPY)
                            if (copied) haptics.play(KliszaHaptic.CONFIRM)
                            else showNotice(copyFailed)
                            onResult(copied)
                        }
                    }
                } else null
                ViewerPage(item, uri, size, opening?.takeIf { it.mediaId == item.mediaId }?.bitmap, motion,
                    zoom.takeIf { settled }, toggleLabel, onToggleChrome,
                    settled = settled, active = settled && active, interactive = settled && motion.controlsReady,
                    priorityDecode = settled || it == pager.currentPage,
                    motionReady = settled && videoReady && motion.interactive,
                    privateAlbum = privateAlbum,
                    video = video.takeIf { settled },
                    videoFallbackAspect = videoPosterAspect?.takeIf { it.first == item.mediaId }?.second,
                    onVideoAspect = reportVideoAspect.takeIf { item.mediaType == MediaType.VIDEO },
                    external = originalUri?.first == item.mediaId,
                    onOpened = recordOpen?.let { open -> { countedId = item.mediaId; open(item.mediaId) } },
                    onCopy = copy.takeIf { settled && active },
                    closingFrame = closingFrame?.takeIf { it.first == item.mediaId }?.second)
            }
            var bottomHeight by remember { mutableIntStateOf(0) }
            val playableVideo = video?.takeUnless { it.failed }
            val videoFallbackAspect = videoPosterAspect?.takeIf { it.first == videoItem?.mediaId }?.second
            val videoChromeAlpha by animateFloatAsState(
                if (playableVideo != null && videoUri != null) 1f else 0f,
                if (animations) KliszaMotion.viewerEffects() else snap(),
                label = "videoChromeAlpha",
            )
            val filmstripLabelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
            if (visible || chromeShown) {
                val item = currentPageItem
                val videoFade = Modifier.graphicsLayer { alpha = motion.opacity * chromeProgress.value * videoChromeAlpha }
                fun Modifier.slide(direction: Float) = graphicsLayer {
                    alpha = motion.opacity * chromeProgress.value
                    translationY = direction * (1f - chromeProgress.value) * this.size.height
                }
                if (item != null) ViewerHeader(item, null, Modifier.align(Alignment.TopCenter).slide(-1f),
                    onOptions = {
                        showDetails = false
                        sheetFor = item.mediaId
                    }, optionsEnabled = controlsReady && visible,
                    metadataStore = metadataStore.takeIf { observeMetadata != null })
                if (playableVideo != null) {
                    ViewerVideoControls(playableVideo, onVideoMuted, with(LocalDensity.current) { bottomHeight.toDp() },
                        Modifier.fillMaxSize().then(videoFade).then(lockedToPage),
                        fallbackAspectRatio = videoFallbackAspect, onNotice = ::showNotice)
                }
                ViewerBottomBar(Modifier.align(Alignment.BottomCenter).slide(1f).onSizeChanged { bottomHeight = it.height },
                    enabled = controlsReady && visible, favoriteItem = item.takeIf { onToggleFavorite != null },
                    onToggleFavorite = { onToggleFavorite?.invoke(it) },
                    onSend = item?.let { target -> onSend?.let { send -> { send(target) } } },
                    onEdit = { showNotice(if (item?.mediaType == MediaType.VIDEO) editVideoSoon else editSoon) },
                    onTrash = item?.let { target -> onTrash?.let { move -> { move(target.mediaId) } } },
                    onDetails = item?.let { target -> {
                        showDetails = true
                        sheetFor = target.mediaId
                    } }) {
                    if (videoItem != null && video?.failed != true) {
                        Box(lockedToPage.defaultMinSize(minHeight = KliszaSpacing.touchTarget + filmstripLabelHeight)
                            .graphicsLayer { alpha = videoChromeAlpha }) {
                            if (playableVideo != null && videoUri != null) Filmstrip(playableVideo, videoUri, videoItem)
                        }
                    }
                }
            }
            // Outside the chrome, so a video can start with the interface hidden.
            if (playableVideo != null) ViewerVideoPlayButton(playableVideo, Modifier.fillMaxSize()
                .graphicsLayer { alpha = motion.opacity }.then(lockedToPage))
            val noticeBottom = if (visible) with(LocalDensity.current) { bottomHeight.toDp() }
                else viewerStableInsets.asPaddingValues().calculateBottomPadding()
            AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = noticeBottom))
            val sheetItem = currentPageItem?.takeIf { it.mediaId == sheetFor && visible && motion.controlsReady }
            LaunchedEffect(sheetItem?.mediaId) {
                if (sheetItem == null) sheetFor = null
            }
            // Single sheet host lets Options morph directly into Details without recreating a second Dialog window.
            KliszaBottomSheetPresence(sheetItem, onDismissRequest = { sheetFor = null }) { currentItem ->
                val failures = ViewerAction.entries.associateWith { stringResource(it.failure) }
                val currentUri = remember(currentItem.volumeName, currentItem.mediaStoreId, currentItem.path,
                    currentItem.mediaType, originalUri, localUris[currentItem.mediaId]) { uriFor(currentItem) }
                val detailsZone = ZoneId.systemDefault()
                val indexed by key(currentItem.mediaId, observeDetails) {
                    remember(observeDetails, currentItem.mediaId) {
                        observeDetails?.invoke(currentItem.mediaId) ?: flowOf(null)
                    }.collectAsStateWithLifecycle(initialValue = null)
                }
                LaunchedEffect(currentUri, currentItem.generationModified, currentItem.modifiedAtMs,
                    currentItem.sizeBytes, detailsZone) {
                    prefetchMediaDetails(context, currentItem, currentUri, detailsZone)
                }
                val sizeModifier = if (animations) Modifier.animateContentSize(KliszaMotionScheme.defaultSpatialSpec())
                    else Modifier
                Box(Modifier.fillMaxWidth().then(sizeModifier)) {
                    KliszaSectionTransition(showDetails, Modifier.fillMaxWidth()) { showingDetails ->
                        if (showingDetails) {
                            key(currentItem.mediaId, currentItem.generationModified, currentItem.modifiedAtMs,
                                currentItem.sizeBytes, currentItem.path) {
                                DetailsPanelContent(currentItem, currentUri, indexed)
                            }
                        } else {
                            ViewerOptionsContent(currentItem.mediaType,
                                fromPrivate = privateAlbum, systemActions = currentItem.mediaId !in localUris,
                                onAddToAlbum = onAddToAlbum?.let { open -> { sheetFor = null; open(currentItem) } },
                                onSetCover = onSetCover?.takeIf { currentItem.mediaStoreId != null }
                                    ?.let { save -> { sheetFor = null; save(currentItem.mediaId) } },
                                onRename = onRename?.takeIf { currentItem.mediaStoreId != null }
                                    ?.let { rename -> { sheetFor = null; rename(currentItem.mediaId) } },
                                onWatermark = onWatermark?.let { open -> { sheetFor = null; open(currentItem, currentUri) } }) { action ->
                                sheetFor = null
                                scope.launch {
                                    if (!launchViewerActionAsync(context, currentItem, currentUri, action)) {
                                        showNotice(failures.getValue(action))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else BackHandler(onBack = onClose)
    }
}

private val viewerPageSpacing = 16.dp

private data class PageImageState(val image: ViewerImage? = null, val decoded: Boolean = false, val failed: Boolean = false)

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun ViewerPage(item: GridMediaItem, uri: Uri, size: Size, openingPreview: Bitmap?, motion: ViewerMotion,
    zoom: ViewerZoom?, toggleLabel: String, onToggle: () -> Unit, settled: Boolean, active: Boolean, interactive: Boolean,
    priorityDecode: Boolean, motionReady: Boolean, privateAlbum: Boolean,
    video: ViewerVideoPlayback?, videoFallbackAspect: Float? = null,
    onVideoAspect: ((String, Float) -> Unit)? = null, external: Boolean, onOpened: (() -> Unit)?,
    onCopy: (((Boolean) -> Unit) -> Unit)? = null, closingFrame: Bitmap? = null) {
    val context = LocalContext.current
    val peek = LocalThumbnailPeek.current
    val viewerImages = (context.applicationContext as KliszaApplication).viewerImages
    val haptics = rememberKliszaHaptics()
    val imageKey = remember(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, size, item.mediaType) {
        ViewerImageKey(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, size.width, size.height, item.mediaType)
    }
    val decodeKey: Any = if (external) listOf(uri, item.mediaType, size)
        else listOf(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, item.mediaType, size)
    val initialPlaceholder = remember(item, uri, openingPreview, peek) {
        openingPreview ?: peek(item.request(context, GridDensity.COLS_4, uri))
    }
    var priorityUpgraded by remember(decodeKey) { mutableStateOf(priorityDecode) }
    SideEffect { if (priorityDecode && !priorityUpgraded) priorityUpgraded = true }
    val imageState = key(decodeKey, priorityUpgraded) {
        val start = remember {
            val cached = viewerImages.peek(imageKey, privateAlbum)
                ?: if (external) viewerImages.peekByUri(uri, size.width, size.height, item.mediaType, privateAlbum) else null
            cached?.let { PageImageState(it, decoded = true) }
                ?: PageImageState((initialPlaceholder ?: ThumbHashPreview.cached(item.thumbHash))?.let(::ViewerImage), decoded = false)
        }
        val result by produceState(start) {
            if (value.decoded) return@produceState
            if (value.image == null) item.thumbHash?.let { hash ->
                ThumbHashPreview.load(hash)?.let { value = PageImageState(ViewerImage(it), decoded = false) }
            }
            val decoded = loadViewerImage(context.contentResolver, uri, item.mediaType, size, priority = priorityUpgraded)
            if (decoded != null) viewerImages.put(imageKey, decoded, privateAlbum)
            value = PageImageState(decoded ?: value.image, decoded = decoded != null, failed = decoded == null)
        }
        result
    }
    val displayed = imageState.image
    val failed = imageState.failed
    val image = displayed?.bitmap
    val animated = displayed?.animated == true || item.isAnimated
    LaunchedEffect(onVideoAspect, item.mediaId, image, imageState.decoded, failed) {
        if (onVideoAspect != null && imageState.decoded && !failed && image != null &&
            image.width > 0 && image.height > 0) {
            onVideoAspect(item.mediaId, image.width.toFloat() / image.height)
        }
    }
    val currentOpen by rememberUpdatedState(onOpened)
    val visibleForOpen = onOpened != null && (image != null || video?.frameVisible == true)
    LaunchedEffect(visibleForOpen) {
        if (visibleForOpen) {
            delay(1_000)
            currentOpen?.invoke()
        }
    }
    SideEffect {
        if (!failed && image != null) zoom?.setImageSize(image.width, image.height)
    }
    val regionState = if (zoom != null && !animated) key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes) {
        viewerRegionState(context.contentResolver, uri, zoom,
            baseWidth = if (imageState.decoded) image?.width ?: 0 else 0,
            baseHeight = if (imageState.decoded) image?.height ?: 0 else 0)
    } else null
    // Keep the animated drawable mounted while swiping so cancelling a drag resumes on the current frame.
    val animation = if (settled && motion.interactive && animated) key(decodeKey) {
        val drawable by produceState<AnimatedImageDrawable?>(null) {
            value = loadViewerAnimation(context.contentResolver, uri, size)
        }
        drawable
    } else null
    val mayBeMotionPhoto = item.isMotionPhoto || (external && item.mediaStoreId == null && item.mediaType == MediaType.IMAGE)
    val photo = if (motionReady && mayBeMotionPhoto) key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes) {
        val clipKey = if (privateAlbum) null else Triple(uri, item.generationModified, item.sizeBytes)
        val clip by produceState<MotionPhoto?>(null) { value = loadMotionPhoto(context.contentResolver, uri, clipKey) }
        clip
    } else null
    var playing by remember(photo) { mutableStateOf(false) }
    LaunchedEffect(active) { if (!active) playing = false }
    var videoVisible by remember(photo, playing) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val animations = LocalKliszaAnimationsEnabled.current
    val scheme = MaterialTheme.motionScheme
    val toggle by rememberUpdatedState(onToggle)
    val currentVideo by rememberUpdatedState(video)
    val pauseLabel = stringResource(R.string.viewer_video_pause)
    val canZoom = zoom?.ready == true
    val canPlay = photo != null
    val zoomLabel = stringResource(if (zoom?.zoomed == true) R.string.viewer_zoom_out else R.string.viewer_zoom_in)
    val playLabel = stringResource(R.string.viewer_play_motion_photo)
    val startMotion by rememberUpdatedState {
        haptics.play(KliszaHaptic.SELECTION_START)
        playing = true
    }
    val canCopy = onCopy != null
    val currentCopy by rememberUpdatedState(onCopy)
    val copyLabel = stringResource(ViewerAction.COPY.label)
    val copyEffect = remember { ViewerCopyEffect() }
    val taps = Modifier.viewerSurfaceGestures(
        interactive = interactive,
        canZoom = zoom != null && canZoom,
        canPlayMotion = canPlay,
        canCopy = canCopy,
        suppressCopy = mayBeMotionPhoto,
        animations = animations,
        effect = copyEffect,
        scope = scope,
        // Reads the player at tap time, so a tap right after starting playback already pauses it.
        onTap = { currentVideo?.takeIf { it.playing }?.pause() ?: toggle() },
        onDoubleTap = { position ->
            zoom?.toggle(scope, position, if (animations) scheme.defaultSpatialSpec() else null)
        },
        onPlayMotion = { startMotion() },
        onCopy = { onResult -> currentCopy?.invoke(onResult) ?: onResult(false) },
    )
    Box(Modifier.fillMaxSize().clipToBounds().testTag("viewer_page_${item.mediaId}")
        .semantics {
            contentDescription = item.displayName
            if (interactive) {
                val playing = video?.takeIf { it.playing }
                if (playing != null) onClick(pauseLabel) { playing.pause(); true }
                else onClick(toggleLabel) { toggle(); true }
                if (canPlay) onLongClick(playLabel) { startMotion(); true }
                customActions = listOfNotNull(
                    CustomAccessibilityAction(zoomLabel) {
                        zoom?.toggle(scope, zoom.center, if (animations) scheme.defaultSpatialSpec() else null)
                        true
                    }.takeIf { zoom != null && canZoom },
                    CustomAccessibilityAction(copyLabel) { currentCopy?.invoke {}; true }.takeIf { canCopy })
            }
        }.then(taps).graphicsLayer {
            val scale = 1f - VIEWER_PRESS_SCALE * copyEffect.press.value
            scaleX = scale
            scaleY = scale
        },
        contentAlignment = Alignment.Center) {
        val shownBitmap = closingFrame ?: imageState.image?.takeIf { imageState.decoded }?.bitmap ?: openingPreview ?: image
        if (!videoVisible && animation != null) {
            key(animation) {
                AnimatedViewerImage(animation, playing = active && !videoVisible,
                    Modifier.fillMaxSize().viewerPlaybackLayer(zoom, motion))
            }
        } else if (shownBitmap != null) {
            // Keep the still bitmap mounted beneath MotionPhotoView so playback finishes without a blank frame.
            val bitmap = remember(shownBitmap) { shownBitmap.asImageBitmap() }
            Canvas(Modifier.fillMaxSize()) {
                val frame = zoom?.frame
                motion.drawImage(this, item.mediaId, bitmap, frame)
                val region = regionState?.value
                if (region != null && frame != null && motion.interactive) drawViewerRegion(region, frame)
            }
        } else if (!videoVisible && failed && video == null) {
            Text(stringResource(if (external) R.string.viewer_external_unavailable else R.string.viewer_media_unavailable),
                Modifier.graphicsLayer { alpha = motion.opacity }.padding(KliszaSpacing.screen),
                color = kliszaViewerColors().secondary,
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        }
        if (photo != null && playing) {
            AndroidView(factory = { viewContext ->
                MotionPhotoView(viewContext, uri, photo, { videoVisible = true }, { playing = false })
            }, onRelease = MotionPhotoView::release,
                modifier = Modifier.fillMaxSize().viewerPlaybackLayer(zoom, motion) { videoVisible })
        }
        if (video != null && !video.failed) {
            key(video) {
                // The surface cannot follow the tile animation, so the decoded poster or closing frame does.
                ViewerVideoFrame(video, Modifier.fillMaxSize().viewerPlaybackLayer(null, motion) {
                    video.frameVisible && motion.interactive
                }, fallbackAspectRatio = videoFallbackAspect)
            }
        } else if (video?.failed == true) {
            Text(stringResource(if (external) R.string.viewer_external_unavailable else R.string.viewer_video_unavailable),
                Modifier.graphicsLayer { alpha = motion.opacity }
                    .padding(KliszaSpacing.screen)
                    .background(KliszaSpecialColors.viewerScrimBottom, KliszaShapes.chip)
                    .padding(horizontal = KliszaSpacing.screen, vertical = KliszaSpacing.unit * 3),
                color = KliszaSpecialColors.viewerContent, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium)
        }
        if (canCopy) Canvas(Modifier.fillMaxSize()) {
            val flash = copyEffect.flash.value
            if (flash > 0f) {
                val area = zoom?.frame ?: image?.let { fittedViewerImage(Rect(Offset.Zero, this.size), it.width, it.height) }
                    ?: Rect(Offset.Zero, this.size)
                drawRect(Color.White, area.topLeft, area.size, alpha = VIEWER_FLASH_ALPHA * flash)
            }
        }
    }
}

/** Neighbouring pages load their metadata ahead, so the header changes with the page without a blank frame. */
@Composable
private fun CollectMetadata(mediaId: String, observe: (String) -> Flow<ViewerMetadata?>,
    store: ViewerMetadataStore) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(mediaId, observe, store) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { observe(mediaId).collect { store.put(mediaId, it) } }
    }
    DisposableEffect(mediaId, store) { onDispose { store.detach(mediaId) } }
}

@Composable
private fun AnimatedViewerImage(drawable: AnimatedImageDrawable, playing: Boolean, modifier: Modifier) {
    AndroidView(factory = { context ->
        ImageView(context).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(drawable)
            if (playing) drawable.start()
        }
    }, update = {
        if (playing && !drawable.isRunning) drawable.start()
        else if (!playing && drawable.isRunning) drawable.stop()
    }, onRelease = { view ->
        drawable.stop()
        view.setImageDrawable(null)
    }, modifier = modifier)
}

private fun Modifier.viewerPlaybackLayer(zoom: ViewerZoom?, motion: ViewerMotion, visible: () -> Boolean = { true }) =
    graphicsLayer {
        alpha = if (visible()) motion.imageAlpha else 0f
        scaleX = (zoom?.scale ?: 1f) * motion.imageScale
        scaleY = scaleX
        translationX = (zoom?.offset?.x ?: 0f) + motion.imageHorizontalOffset(size.width)
        translationY = (zoom?.offset?.y ?: 0f) + motion.imageVerticalOffset(size.height)
    }
