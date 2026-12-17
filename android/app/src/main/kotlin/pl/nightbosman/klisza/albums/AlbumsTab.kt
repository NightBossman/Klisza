package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumCard
import pl.nightbosman.klisza.core.data.CollectionCover
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.navigation.LocalGalleryRevealTopBar
import pl.nightbosman.klisza.navigation.LocalGalleryTopPadding
import pl.nightbosman.klisza.navigation.LocalGalleryVisibleTopInset
import pl.nightbosman.klisza.photos.request
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun AlbumsTab(state: AlbumsState = AlbumsState(loading = false), columns: Int = 3, list: Boolean = false,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = { null }, onRetry: () -> Unit = {},
    onAlbum: (String) -> Unit = {}, onCollection: (Collection) -> Unit = {},
    suggestion: (@Composable () -> Unit)? = null, onNewAlbum: (() -> Unit)? = null) {
    val sections = remember(state.cards) { state.cards.groupBy { card ->
        when {
            card.isCamera() -> R.string.albums_capture
            card.folderClass == FolderClass.OWN -> R.string.albums_own
            else -> R.string.albums_other
        }
    } }
    val grid = rememberLazyGridState()
    val topPadding = LocalGalleryTopPadding.current
    val revealTopBar = LocalGalleryRevealTopBar.current
    LaunchedEffect(grid) {
        snapshotFlow { !grid.canScrollBackward }.distinctUntilChanged().collect { atTop ->
            if (atTop) revealTopBar()
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(GridCells.Fixed(if (list) 1 else columns), Modifier.fillMaxSize().testTag("albums_content"),
            state = grid, flingBehavior = rememberKliszaFlingBehavior(),
            contentPadding = PaddingValues(start = KliszaSpacing.screen, end = KliszaSpacing.screen,
                top = topPadding + KliszaSpacing.albumGrid, bottom = KliszaSpacing.albumGrid),
            horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid)) {
        item(key = "shortcuts", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(bottom = CaptureGapAbove).testTag("album_collections")) {
                for (collection in PinnedCollections) {
                    if (collection == Collection.TRASH && onNewAlbum != null) ShortcutTile(stringResource(R.string.albums_add),
                        KliszaIcons.FolderPlus, Modifier.weight(1f).testTag("albums_new"), onClick = onNewAlbum) { CountLine() }
                    CollectionTile(collection, state.covers[collection], loadThumbnail, Modifier.weight(1f)) { onCollection(collection) }
                }
            }
        }
        if (suggestion != null) item(key = "cache_suggestion", span = { GridItemSpan(maxLineSpan) }) { suggestion() }
        items(sections[R.string.albums_capture].orEmpty(), key = { it.albumId }, contentType = { "album" }) { card ->
            AlbumTile(card, list, loadThumbnail) { onAlbum(card.albumId) }
        }
        items(CaptureCollections, key = { "collection_${it.name}" }, contentType = { "album" }) { collection ->
            CollectionAlbumTile(collection, state.covers[collection], list, loadThumbnail) { onCollection(collection) }
        }
        item(key = "capture_end", span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(CaptureGapBelow)) }
        when {
            state.loading -> item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(KliszaSpacing.section), contentAlignment = Alignment.Center) {
                    KliszaLoadingIndicator(Modifier.size(48.dp))
                }
            }
            state.failed || state.cards.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(KliszaSpacing.screen)) {
                    Text(stringResource(if (state.failed) R.string.albums_read_failed else R.string.albums_empty),
                        color = if (state.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (state.failed) KliszaTextButton(onRetry) { Text(stringResource(R.string.onboarding_retry)) }
                }
            }
        }
        for (section in listOf(R.string.albums_own, R.string.albums_other)) {
            val cards = sections[section] ?: continue
            item(key = "heading_$section", span = { GridItemSpan(maxLineSpan) }) { SectionHeading(section) }
            items(cards, key = { it.albumId }, contentType = { "album" }) { card ->
                AlbumTile(card, list, loadThumbnail) { onAlbum(card.albumId) }
            }
        }
        }
        KliszaVerticalScrollbar(grid, topInsetPx = LocalGalleryVisibleTopInset.current)
    }
}

private val CaptureCollections = listOf(Collection.VIDEOS, Collection.SCREENSHOTS)

/** Aparat, Filmy and Zrzuty stand about 40 dp from their neighbours, counting the empty count line and grid spacing;
 *  at 1080 x 2400 and 480 dpi the third row of Moje albumy then starts just below the fold. */
private val CaptureGapAbove = 8.dp
private val CaptureGapBelow = 16.dp
private val PinnedCollections = listOf(Collection.FAVORITES, Collection.PRIVATE, Collection.TRASH)

/** Small bottom corners keep the ripple clip away from the first glyph of the count. */
private val AlbumTileShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 4.dp)
private val ShortcutTileShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 4.dp, bottomStart = 4.dp)

@Composable
private fun SectionHeading(label: Int) {
    Text(stringResource(label), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun CollectionTile(collection: Collection, cover: CollectionCover?,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, modifier: Modifier, onClick: () -> Unit) {
    val edgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.roundToPx() }
    ShortcutTile(stringResource(collection.label), collection.icon, modifier.testTag("collection_${collection.name}"),
        cover = { shape ->
            CoverImage(cover?.cover, Modifier.size(72.dp), shape, collection.icon, loadThumbnail, knownEdgePx = edgePx) {
                if (cover != null) CollectionBadge(collection, Modifier.align(Alignment.BottomCenter))
            }
        }, onClick = onClick) {
        if (cover != null) AlbumCount(cover.itemCount) else CountLine()
    }
}

/** Keeps the shortcut row one height whether or not a collection shows its count. */
@Composable
private fun CountLine() {
    Text("", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium)
}

/** One of the evenly spaced shortcuts above the album sections. */
@Composable
private fun ShortcutTile(label: String, icon: ImageVector, modifier: Modifier,
    cover: (@Composable (Shape) -> Unit)? = null, onClick: () -> Unit, extra: @Composable () -> Unit = {}) {
    Column(modifier.clip(ShortcutTileShape).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (cover != null) cover(KliszaShapes.collection)
        else Box(Modifier.size(72.dp).clip(KliszaShapes.collection).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        extra()
    }
}

@Composable
private fun CollectionBadge(collection: Collection, modifier: Modifier) {
    Surface(modifier.padding(4.dp), KliszaShapes.button, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Icon(collection.icon, null, Modifier.padding(horizontal = 8.dp, vertical = 3.dp).size(16.dp))
    }
}

@Composable
private fun CollectionAlbumTile(collection: Collection, cover: CollectionCover?, list: Boolean,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onClick: () -> Unit) {
    val listEdgePx = if (list) with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.roundToPx() } else 0
    AlbumTileLayout(Modifier.testTag("collection_${collection.name}"), list, onClick, cover = { modifier ->
        CoverImage(cover?.cover, modifier, KliszaShapes.albumCover, collection.icon, loadThumbnail, knownEdgePx = listEdgePx)
    }) {
        AlbumName(stringResource(collection.label))
        if (cover != null) AlbumTileCount(cover.itemCount, cover.addedToday)
    }
}

@Composable
private fun AlbumTileLayout(modifier: Modifier, list: Boolean, onClick: () -> Unit,
    cover: @Composable (Modifier) -> Unit, labels: @Composable () -> Unit) {
    val tile = modifier.fillMaxWidth().clip(AlbumTileShape).clickable(role = Role.Button, onClick = onClick)
    if (list) Row(tile, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        cover(Modifier.size(72.dp))
        Column { labels() }
    } else Column(tile, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cover(Modifier.fillMaxWidth().aspectRatio(1f))
        labels()
    }
}

@Composable
private fun AlbumTile(card: AlbumCard, list: Boolean, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onClick: () -> Unit) {
    val name = if (card.isCamera()) stringResource(R.string.albums_camera) else card.albumName
    val archived = card.archiveToCiemnia && card.itemCount > 0
    val listEdgePx = if (list) with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.roundToPx() } else 0
    AlbumTileLayout(Modifier.testTag("album_card_${card.albumId}"), list, onClick, cover = { modifier ->
        CoverImage(card.cover, modifier, KliszaShapes.albumCover, KliszaIcons.Image, loadThumbnail, knownEdgePx = listEdgePx) {
            if (card.hiddenScope != null) HiddenBadge(Modifier.align(Alignment.TopEnd))
            if (archived && !list) Box(Modifier.align(Alignment.BottomStart).padding(4.dp)) { ArchiveProgress(card) }
        }
    }) {
        AlbumName(name)
        AlbumTileCount(card.itemCount, card.addedToday)
        if (archived && list) ArchiveProgress(card)
    }
}

@Composable
private fun HiddenBadge(modifier: Modifier) {
    Surface(modifier.padding(4.dp), shape = KliszaShapes.button, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Icon(KliszaIcons.EyeOff, stringResource(R.string.album_hidden), Modifier.padding(4.dp).size(16.dp))
    }
}

@Composable
private fun AlbumTileCount(count: Int, addedToday: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (count == 0) Text(stringResource(R.string.album_empty_card), style = MaterialTheme.typography.labelMedium,
            color = albumCountColor())
        else AlbumCount(count)
        AddedToday(addedToday)
    }
}

/** Items that reached the folder since local midnight; at midnight the label fades out over two seconds. */
@Composable
private fun AddedToday(count: Int) {
    val shown = remember { object { var value = count } }
    if (count > 0) shown.value = count
    val animations = LocalKliszaAnimationsEnabled.current
    val enter = if (animations) fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) else EnterTransition.None
    AnimatedVisibility(count > 0, enter = enter,
        exit = if (animations) fadeOut(tween(ADDED_TODAY_FADE_MS, easing = LinearEasing)) else ExitTransition.None) {
        val formatted = PolishFormats.number().format(shown.value)
        val description = stringResource(R.string.albums_added_today, formatted)
        Text(stringResource(R.string.albums_added_today_badge, formatted), Modifier.padding(start = 6.dp)
            .testTag("added_today").semantics { contentDescription = description },
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = KliszaSpecialColors.addedToday(MaterialTheme.colorScheme.surface.luminance() < .5f))
    }
}

internal const val ADDED_TODAY_FADE_MS = 2_000

@Composable
private fun AlbumName(name: String) {
    Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun AlbumCount(count: Int) {
    val formatted = PolishFormats.number().format(count)
    val description = stringResource(R.string.claim_folders_count, formatted)
    Text(formatted, style = MaterialTheme.typography.labelMedium, color = albumCountColor(),
        modifier = Modifier.semantics { contentDescription = description })
}

/** Lighter than onSurfaceVariant so the count reads as grey, still above 4.5:1 on surface in both themes. */
@Composable
private fun albumCountColor() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .78f)

@Composable
private fun ArchiveProgress(card: AlbumCard) {
    val formatter = PolishFormats.number()
    val reminder = card.reminderCount > 0 && card.hiddenScope == null && card.newItemsPolicy == NewItemsPolicy.REMIND
    Surface(shape = KliszaShapes.button, color = if (reminder) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!reminder) CircularProgressIndicator({ card.onPcCount.toFloat() / card.itemCount },
                Modifier.size(14.dp), strokeWidth = 2.dp)
            val label = if (reminder) stringResource(R.string.albums_unsent, formatter.format(card.reminderCount))
                else stringResource(R.string.albums_archive_count, formatter.format(card.onPcCount), formatter.format(card.itemCount))
            Text(label,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

internal val LocalThumbnailPeek = compositionLocalOf<(ThumbnailRequest) -> Bitmap?> { { null } }

@Composable
internal fun CoverImage(cover: GridMediaItem?, modifier: Modifier, shape: Shape, fallback: ImageVector,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, uri: android.net.Uri? = null, knownEdgePx: Int = 0,
    overlay: @Composable BoxScope.() -> Unit = {}) {
    val context = LocalContext.current
    val peek = LocalThumbnailPeek.current
    var sizePx by remember(knownEdgePx) { mutableIntStateOf(knownEdgePx) }
    val request = remember(context, cover, uri, sizePx) {
        cover?.takeIf { sizePx > 0 }?.request(context, GridDensity.COLS_4, uri, coverEdgePx(sizePx))
    }
    val initialPeek = remember(context, cover, uri, request, peek) {
        (request ?: cover?.request(context, GridDensity.COLS_4, uri))?.let(peek)
    }
    val hash = cover?.thumbHash
    var preview by remember(cover?.mediaId, cover?.generationModified, cover?.sizeBytes, hash != null) {
        mutableStateOf(hash?.let(ThumbHashPreview::cached))
    }
    // Key on media version rather than sizePx so column/layout switches never flash blank while resizing.
    var image by remember(cover?.mediaId, cover?.generationModified, cover?.modifiedAtMs, cover?.sizeBytes, uri) {
        mutableStateOf(initialPeek)
    }
    val shownImage = image ?: initialPeek
    val exactRamHit = request != null && shownImage != null &&
        shownImage.width == request.edgePx && shownImage.height == request.edgePx
    var loadFailed by remember(cover?.mediaId, cover?.generationModified, cover?.modifiedAtMs, cover?.sizeBytes, uri) {
        mutableStateOf(false)
    }
    LaunchedEffect(cover?.mediaId, cover?.generationModified, hash != null, shownImage == null) {
        if (shownImage == null && preview == null && hash != null) preview = ThumbHashPreview.load(hash)
    }
    LaunchedEffect(request, exactRamHit) {
        if (request != null && !exactRamHit) {
            val loaded = loadThumbnail(request)
            if (loaded != null) {
                image = loaded
                loadFailed = false
            } else if (shownImage == null) {
                loadFailed = true
            }
        }
    }
    val bitmap = shownImage ?: preview
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    val sizeModifier = if (knownEdgePx > 0) modifier else modifier.onSizeChanged { sizePx = maxOf(it.width, it.height) }
    Box(sizeModifier.clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        if (imageBitmap != null) Image(imageBitmap, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        else if (cover == null || loadFailed) Icon(fallback, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        overlay()
    }
}

internal val Collection.label: Int get() = when (this) {
    Collection.FAVORITES -> R.string.albums_favorites
    Collection.VIDEOS -> R.string.albums_videos
    Collection.SCREENSHOTS -> R.string.albums_screenshots
    Collection.TRASH -> R.string.albums_trash
    Collection.PRIVATE -> R.string.albums_private
}

internal val Collection.icon: ImageVector get() = when (this) {
    Collection.FAVORITES -> KliszaIcons.Heart
    Collection.VIDEOS -> KliszaIcons.Clapperboard
    Collection.SCREENSHOTS -> KliszaIcons.Smartphone
    Collection.TRASH -> KliszaIcons.Trash2
    Collection.PRIVATE -> KliszaIcons.Lock
}
