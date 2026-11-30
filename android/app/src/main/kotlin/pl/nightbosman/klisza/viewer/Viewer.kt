package pl.nightbosman.klisza.viewer

import android.net.Uri

import android.graphics.Bitmap
import android.graphics.drawable.AnimatedImageDrawable
import android.view.View
import android.widget.ImageView
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.AlbumSnackbarHost
import pl.nightbosman.klisza.albums.galleryUri
import pl.nightbosman.klisza.albums.inPrivateAlbum
import pl.nightbosman.klisza.core.data.IndexedViewerDetails
import pl.nightbosman.klisza.core.data.ViewerMetadata
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaButton
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.kliszaColorScheme
import pl.nightbosman.klisza.core.designsystem.icons.Ciemnia
import pl.nightbosman.klisza.core.designsystem.icons.EyeOff
import pl.nightbosman.klisza.core.designsystem.icons.Ellipsis
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Trash2
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.media.MotionPhoto
import pl.nightbosman.klisza.core.media.ViewerImage
import pl.nightbosman.klisza.core.media.loadMotionPhoto
import pl.nightbosman.klisza.core.media.loadViewerAnimation
import pl.nightbosman.klisza.core.media.loadViewerImage
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.navigation.ViewerState
import pl.nightbosman.klisza.photos.FavoriteIcon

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
    onSend: ((GridMediaItem) -> Unit)? = null) {
    val animations = LocalKliszaAnimationsEnabled.current
    val scheme = MaterialTheme.motionScheme
    val tileBackground = MaterialTheme.colorScheme.surfaceContainer
    val motion = remember { ViewerMotion(opening, animations) }
    val scope = rememberCoroutineScope()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val context = LocalContext.current
    fun uriFor(item: GridMediaItem): Uri =
        originalUri?.takeIf { item.mediaId == it.first }?.second ?: localUris[item.mediaId] ?: item.galleryUri(context)
    val currentClose by rememberUpdatedState(onClose)
    LaunchedEffect(motion.exit, animations) {
        motion.animate(animations, scheme)
        if (motion.exit != null) currentClose()
    }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { motion.origin = it.positionInRoot() }
        .drawBehind {
            motion.activeTile?.visible?.translate(-motion.origin)?.let {
                drawRect(tileBackground, it.topLeft, it.size)
            }
            drawRect(KliszaSpecialColors.viewerBackground, alpha = motion.opacity)
        }.testTag("viewer")) {
        if (items.isNotEmpty()) {
            val currentItems by rememberUpdatedState(items)
            val pager = remember {
                PagerState(currentPage = items.indexOfFirst { it.mediaId == state.mediaId }.coerceAtLeast(0),
                    pageCount = { currentItems.size })
            }
            fun close() {
                if (!animations) onClose()
                else if (motion.exit == null) {
                    if (BenchmarkMediaSetup.isolated) markViewerFrame("ViewerCloseInput")
                    val mediaId = pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == pager.settledPage }
                        ?.key as? String
                    val target = mediaId?.takeUnless { pager.isScrollInProgress }?.let(tile)
                    motion.exit = ViewerExit(mediaId, target)
                }
            }
            BackHandler { close() }
            val onPageChanged by rememberUpdatedState(onPage)
            LaunchedEffect(pager) {
                snapshotFlow { pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == pager.settledPage }?.key as? String }
                    .filterNotNull().collect { onPageChanged(it) }
            }
            val size = Size(constraints.maxWidth.coerceAtLeast(1), constraints.maxHeight.coerceAtLeast(1))
            val visible = state.chrome == ViewerChrome.VISIBLE
            val toggleLabel = stringResource(if (visible) R.string.viewer_hide_chrome else R.string.viewer_show_chrome)
            val settledItem = items.getOrNull(pager.settledPage)
            val privateAlbum = items.first().inPrivateAlbum
            var sheetFor by if (privateAlbum) remember { mutableStateOf<String?>(null) }
                else rememberSaveable { mutableStateOf<String?>(null) }
            var showDetails by if (privateAlbum) remember { mutableStateOf(false) }
                else rememberSaveable { mutableStateOf(false) }
            val visitId = settledItem?.mediaId
            var countedId by if (privateAlbum) remember(visitId) { mutableStateOf<String?>(null) }
                else rememberSaveable(visitId) { mutableStateOf<String?>(null) }
            val active = !pager.isScrollInProgress && lifecycle == Lifecycle.State.RESUMED && motion.interactive
            val videoItem = settledItem?.takeIf { active && it.mediaType == MediaType.VIDEO }
            val videoUri = videoItem?.let {
                remember(it.volumeName, it.mediaStoreId, it.path, originalUri, localUris[it.mediaId]) { uriFor(it) }
            }
            val video = if (videoItem != null && videoUri != null) {
                key(videoUri, videoItem.mediaId, videoItem.generationModified, videoItem.modifiedAtMs, videoItem.sizeBytes) {
                    rememberViewerVideo(videoUri, videoMuted, { loadVideoPosition?.invoke(videoItem) ?: 0L },
                        { position -> saveVideoPosition?.invoke(videoItem, position) })
                }
            } else null
            val zoom = remember(settledItem?.mediaId, settledItem?.generationModified, settledItem?.modifiedAtMs, size) {
                settledItem?.takeIf { it.mediaType == MediaType.IMAGE }?.let {
                    ViewerZoom(Rect(0f, 0f, size.width.toFloat(), size.height.toFloat()))
                }
            }
            val gesture = Modifier.viewerGesture(motion.interactive, zoom, motion::dragTo) { dismiss ->
                if (dismiss) close() else motion.restoreDrag(scope, animations, scheme)
            }
            HorizontalPager(pager, Modifier.fillMaxSize().then(gesture), key = { items[it].mediaId }, beyondViewportPageCount = 1,
                userScrollEnabled = motion.interactive && zoom?.zoomed != true) {
                val item = items[it]
                val settled = item.mediaId == settledItem?.mediaId
                val uri = remember(item.volumeName, item.mediaStoreId, item.path, item.mediaType, originalUri, localUris[item.mediaId]) {
                    uriFor(item)
                }
                val recordOpen = onOpen?.takeIf {
                    settled && active && sheetFor == null && countedId != item.mediaId && !BenchmarkMediaSetup.isolated
                }
                ViewerPage(item, uri, size, opening?.takeIf { it.mediaId == item.mediaId }?.bitmap, motion,
                    zoom.takeIf { settled }, toggleLabel, onToggleChrome,
                    active = settled && active, video = video.takeIf { settled }, external = originalUri?.first == item.mediaId,
                    onOpened = recordOpen?.let { open -> { countedId = item.mediaId; open(item.mediaId) } })
            }
            if (visible) {
                val item = items.getOrNull(pager.currentPage)
                val chrome = Modifier.graphicsLayer { alpha = motion.opacity }
                if (item != null) key(item.mediaId) {
                    val metadata by remember(observeMetadata) { observeMetadata?.invoke(item.mediaId) ?: flowOf(null) }
                        .collectAsStateWithLifecycle(initialValue = null)
                    ViewerHeader(item, metadata, Modifier.align(Alignment.TopCenter).then(chrome))
                }
                val scrim = KliszaSpecialColors.viewerScrimBottom
                Spacer(Modifier.align(Alignment.BottomCenter).then(chrome).fillMaxWidth()
                    .height(KliszaSpacing.viewerScrimBottom).background(
                        Brush.verticalGradient(0f to Color.Transparent, .6f to scrim, 1f to scrim)))
                var bottomHeight by remember { mutableIntStateOf(0) }
                val playableVideo = video?.takeUnless { it.failed }
                if (playableVideo != null) {
                    ViewerVideoControls(playableVideo, onVideoMuted, with(LocalDensity.current) { bottomHeight.toDp() },
                        Modifier.fillMaxSize().then(chrome))
                }
                ViewerBottomBar(toggleLabel, onToggleChrome, {
                    showDetails = false
                    sheetFor = settledItem?.mediaId
                },
                    Modifier.align(Alignment.BottomCenter).then(chrome).onSizeChanged { bottomHeight = it.height },
                    enabled = motion.interactive, optionsEnabled = active,
                    favoriteItem = settledItem.takeIf { onToggleFavorite != null },
                    onToggleFavorite = { onToggleFavorite?.invoke(it) },
                    onSend = settledItem?.let { item -> onSend?.let { send -> { send(item) } } },
                    onTrash = settledItem?.let { item -> onTrash?.let { move -> { move(item.mediaId) } } }) {
                    if (playableVideo != null && videoItem != null && videoUri != null) {
                        Filmstrip(playableVideo, videoUri, videoItem)
                    }
                }
                AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = with(LocalDensity.current) { bottomHeight.toDp() }))
            }
            val sheetItem = settledItem?.takeIf { it.mediaId == sheetFor && visible && motion.interactive }
            LaunchedEffect(sheetItem?.mediaId) {
                if (sheetItem == null) sheetFor = null
            }
            if (sheetItem != null && showDetails) {
                key(sheetItem.mediaId, sheetItem.generationModified, sheetItem.modifiedAtMs, sheetItem.sizeBytes, sheetItem.path) {
                    val indexed by remember(observeDetails) { observeDetails?.invoke(sheetItem.mediaId) ?: flowOf(null) }
                        .collectAsStateWithLifecycle(initialValue = null)
                    DetailsPanel(sheetItem, uriFor(sheetItem), indexed, onDismiss = { sheetFor = null })
                }
            } else if (sheetItem != null) {
                val failures = ViewerAction.entries.associateWith { stringResource(it.failure) }
                ViewerOptionsSheet(sheetItem.mediaType, onDismiss = { sheetFor = null }, onDetails = { showDetails = true },
                    fromPrivate = privateAlbum, systemActions = sheetItem.mediaId !in localUris,
                    onAddToAlbum = onAddToAlbum?.let { open -> { sheetFor = null; open(sheetItem) } },
                    onSetCover = onSetCover?.takeIf { sheetItem.mediaStoreId != null }
                        ?.let { save -> { sheetFor = null; save(sheetItem.mediaId) } },
                    onRename = onRename?.takeIf { sheetItem.mediaStoreId != null }
                        ?.let { rename -> { sheetFor = null; rename(sheetItem.mediaId) } },
                    onWatermark = onWatermark?.let { open -> { sheetFor = null; open(sheetItem, uriFor(sheetItem)) } }) { action ->
                    sheetFor = null
                    if (!launchViewerAction(context, sheetItem, uriFor(sheetItem), action)) {
                        scope.launch { notice.showSnackbar(failures.getValue(action)) }
                    }
                }
            }
        } else BackHandler(onBack = onClose)
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun ViewerPage(item: GridMediaItem, uri: Uri, size: Size, openingPreview: Bitmap?, motion: ViewerMotion,
    zoom: ViewerZoom?, toggleLabel: String, onToggle: () -> Unit, active: Boolean,
    video: ViewerVideoPlayback?, external: Boolean, onOpened: (() -> Unit)?) {
    val context = LocalContext.current
    val (displayed, failed) = key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, size) {
        val result by produceState(openingPreview?.let { ViewerImage(it) } to false) {
            if (openingPreview == null) item.thumbHash?.let { hash ->
                value = ThumbHashPreview.load(hash)?.let { ViewerImage(it) } to false
            }
            val decoded = loadViewerImage(context.contentResolver, uri, item.mediaType, size)
            value = (decoded ?: value.first) to (decoded == null)
        }
        result
    }
    val image = displayed?.bitmap
    val animated = displayed?.animated == true
    val currentOpen by rememberUpdatedState(onOpened)
    val visibleForOpen = onOpened != null && (image != null || video?.frameVisible == true)
    LaunchedEffect(visibleForOpen) {
        if (visibleForOpen) {
            delay(1_000)
            currentOpen?.invoke()
        }
    }
    LaunchedEffect(zoom, image) {
        if (!failed && image != null) zoom?.setImageSize(image.width, image.height)
    }
    val region = if (zoom != null && !animated) key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes) {
        viewerRegion(context.contentResolver, uri, zoom)
    } else null
    val animation = if (active && animated) key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, size) {
        val drawable by produceState<AnimatedImageDrawable?>(null) {
            value = loadViewerAnimation(context.contentResolver, uri, size)
        }
        drawable
    } else null
    val mayBeMotionPhoto = item.isMotionPhoto || (external && item.mediaStoreId == null && item.mediaType == MediaType.IMAGE)
    val photo = if (active && mayBeMotionPhoto) key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes) {
        val clip by produceState<MotionPhoto?>(null) { value = loadMotionPhoto(context.contentResolver, uri) }
        clip
    } else null
    var playing by remember(photo) { mutableStateOf(false) }
    var videoVisible by remember(photo, playing) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val animations = LocalKliszaAnimationsEnabled.current
    val scheme = MaterialTheme.motionScheme
    val toggle by rememberUpdatedState(onToggle)
    val canZoom = zoom?.ready == true
    val canPlay = photo != null
    val zoomLabel = stringResource(if (zoom?.zoomed == true) R.string.viewer_zoom_out else R.string.viewer_zoom_in)
    val playLabel = stringResource(R.string.viewer_play_motion_photo)
    val startMotion by rememberUpdatedState { playing = true }
    val taps = if (motion.interactive) Modifier.pointerInput(zoom, canZoom, canPlay, animations, scheme) {
        detectTapGestures(
            onDoubleTap = if (zoom != null && canZoom) { position ->
                zoom.toggle(scope, position, if (animations) scheme.defaultSpatialSpec() else null)
            } else null,
            onLongPress = if (canPlay) { _ -> startMotion() } else null,
            onTap = { toggle() })
    } else Modifier
    Box(Modifier.fillMaxSize().clipToBounds().testTag("viewer_page_${item.mediaId}")
        .semantics {
            contentDescription = item.displayName
            if (motion.interactive) {
                onClick(toggleLabel) { toggle(); true }
                if (canPlay) onLongClick(playLabel) { startMotion(); true }
                if (zoom != null && canZoom) customActions = listOf(CustomAccessibilityAction(zoomLabel) {
                    zoom.toggle(scope, zoom.center, if (animations) scheme.defaultSpatialSpec() else null)
                    true
                })
            }
        }.then(taps),
        contentAlignment = Alignment.Center) {
        if (!videoVisible && animation != null) {
            key(animation) { AnimatedViewerImage(animation, Modifier.fillMaxSize().viewerPlaybackLayer(zoom, motion)) }
        } else if (!videoVisible && (image != null || openingPreview != null)) {
            val bitmap = remember(image) { image?.asImageBitmap() }
            val preview = remember(openingPreview) { openingPreview?.asImageBitmap() }
            Canvas(Modifier.fillMaxSize()) {
                val displayed = if (motion.showsPreview(item.mediaId)) preview ?: bitmap else bitmap
                val frame = zoom?.frame
                displayed?.let { motion.drawImage(this, item.mediaId, it, frame) }
                if (region != null && frame != null && motion.interactive) drawViewerRegion(region, frame)
            }
        } else if (!videoVisible && failed && video == null) {
            Text(stringResource(if (external) R.string.viewer_external_unavailable else R.string.viewer_media_unavailable),
                Modifier.graphicsLayer { alpha = motion.opacity }.padding(KliszaSpacing.screen),
                color = KliszaSpecialColors.viewerSecondary,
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
                ViewerVideoFrame(video, Modifier.fillMaxSize().viewerPlaybackLayer(null, motion) { video.frameVisible })
            }
        } else if (video?.failed == true) {
            Text(stringResource(if (external) R.string.viewer_external_unavailable else R.string.viewer_video_unavailable),
                Modifier.background(KliszaSpecialColors.viewerScrimBottom).padding(KliszaSpacing.screen),
                color = KliszaSpecialColors.viewerContent, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AnimatedViewerImage(drawable: AnimatedImageDrawable, modifier: Modifier) {
    AndroidView(factory = { context ->
        ImageView(context).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(drawable)
            drawable.start()
        }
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
        translationX = zoom?.offset?.x ?: 0f
        translationY = (zoom?.offset?.y ?: 0f) + motion.imageVerticalOffset(size.height)
    }

@Composable
private fun ViewerBottomBar(label: String, onHide: () -> Unit, onOptions: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean, optionsEnabled: Boolean, favoriteItem: GridMediaItem?, onToggleFavorite: (String) -> Unit,
    onTrash: (() -> Unit)?, onSend: (() -> Unit)?, aboveActions: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        .padding(horizontal = KliszaSpacing.screen)) {
        aboveActions()
        FlowRow(Modifier.fillMaxWidth().testTag("viewer_bottom_bar"),
            horizontalArrangement = if (onSend == null) Arrangement.End else Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            if (onSend != null) MaterialTheme(colorScheme = kliszaColorScheme(darkTheme = true)) {
                KliszaButton(onSend, Modifier.testTag("viewer_send"), enabled = optionsEnabled) {
                    Icon(KliszaIcons.Ciemnia, null, Modifier.size(KliszaIconSizes.action))
                    Spacer(Modifier.width(KliszaSpacing.unit))
                    Text(stringResource(R.string.ciemnia_send_to))
                }
            }
            Row {
                IconButton(onHide, enabled = enabled, modifier = Modifier.size(KliszaSpacing.touchTarget)) {
                    Icon(KliszaIcons.EyeOff, label, Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
                }
                if (favoriteItem != null) key(favoriteItem.mediaId) {
                    val favorite = favoriteItem.isFavorite
                    val state = stringResource(if (favorite) R.string.favorite_on else R.string.favorite_off)
                    IconToggleButton(checked = favorite, onCheckedChange = { onToggleFavorite(favoriteItem.mediaId) },
                        enabled = optionsEnabled, modifier = Modifier.size(KliszaSpacing.touchTarget)
                            .testTag("viewer_favorite").semantics { stateDescription = state }) {
                        FavoriteIcon(favorite, stringResource(R.string.favorites), Modifier.size(KliszaIconSizes.action),
                            KliszaSpecialColors.viewerContent)
                    }
                }
                if (onTrash != null) {
                    IconButton(onTrash, enabled = optionsEnabled, modifier = Modifier.size(KliszaSpacing.touchTarget)
                        .testTag("viewer_trash")) {
                        Icon(KliszaIcons.Trash2, stringResource(R.string.trash_action), Modifier.size(KliszaIconSizes.action),
                            tint = KliszaSpecialColors.viewerContent)
                    }
                }
                IconButton(onOptions, enabled = optionsEnabled, modifier = Modifier.size(KliszaSpacing.touchTarget)) {
                    Icon(KliszaIcons.Ellipsis, stringResource(R.string.viewer_options), Modifier.size(KliszaIconSizes.action),
                        tint = KliszaSpecialColors.viewerContent)
                }
            }
        }
    }
}
