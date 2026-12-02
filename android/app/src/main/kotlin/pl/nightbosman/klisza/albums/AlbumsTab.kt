package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import pl.nightbosman.klisza.photos.request

@Composable
internal fun AlbumsTab(state: AlbumsState = AlbumsState(loading = false), columns: Int = 3, list: Boolean = false,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = { null }, onRetry: () -> Unit = {},
    onAlbum: (String) -> Unit = {}, onCollection: (Collection) -> Unit = {}, onNewAlbum: (() -> Unit)? = null,
    suggestion: (@Composable () -> Unit)? = null) {
    val sections = remember(state.cards) { state.cards.groupBy { card ->
        when {
            card.isCamera() -> R.string.albums_camera
            card.folderClass == FolderClass.OWN -> R.string.albums_own
            else -> R.string.albums_other
        }
    } }
    LazyVerticalGrid(GridCells.Fixed(if (list) 1 else columns), Modifier.fillMaxSize().testTag("albums_content"),
        contentPadding = PaddingValues(horizontal = KliszaSpacing.screen, vertical = KliszaSpacing.albumGrid),
        horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid),
        verticalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(Modifier.testTag("album_collections"), horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid)) {
                items(Collection.entries, key = { it.name }) { collection ->
                    CollectionTile(collection, state.covers[collection], loadThumbnail) { onCollection(collection) }
                }
            }
        }
        if (suggestion != null) item(key = "cache_suggestion", span = { GridItemSpan(maxLineSpan) }) { suggestion() }
        if (onNewAlbum != null) item(span = { GridItemSpan(maxLineSpan) }) {
            KliszaTextButton(onNewAlbum, Modifier.testTag("albums_new")) {
                Icon(KliszaIcons.FolderPlus, null)
                Spacer(Modifier.width(KliszaSpacing.unit))
                Text(stringResource(R.string.new_album))
            }
        }
        when {
            state.loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(KliszaSpacing.section), contentAlignment = Alignment.Center) {
                    KliszaLoadingIndicator(Modifier.size(48.dp))
                }
            }
            state.failed || state.cards.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(KliszaSpacing.screen)) {
                    Text(stringResource(if (state.failed) R.string.albums_read_failed else R.string.albums_empty),
                        color = if (state.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (state.failed) KliszaTextButton(onRetry) { Text(stringResource(R.string.onboarding_retry)) }
                }
            }
        }
        for (section in listOf(R.string.albums_camera, R.string.albums_own, R.string.albums_other)) {
            val cards = sections[section] ?: continue
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(section), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium)
            }
            items(cards, key = { it.albumId }, contentType = { "album" }) { card ->
                AlbumTile(card, list, loadThumbnail) { onAlbum(card.albumId) }
            }
        }
    }
}

@Composable
private fun CollectionTile(collection: Collection, cover: CollectionCover?,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onClick: () -> Unit) {
    Column(Modifier.width(92.dp).clip(KliszaShapes.collection).testTag("collection_${collection.name}")
        .clickable(role = Role.Button, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CoverImage(cover?.cover, Modifier.size(72.dp), KliszaShapes.collection, collection.icon, loadThumbnail) {
            if (cover != null) Surface(Modifier.align(Alignment.BottomCenter).padding(4.dp), KliszaShapes.button,
                color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Icon(collection.icon, null, Modifier.padding(horizontal = 8.dp, vertical = 3.dp).size(16.dp))
            }
        }
        Text(stringResource(collection.label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        if (cover != null) AlbumCount(cover.itemCount)
    }
}

@Composable
private fun AlbumTile(card: AlbumCard, list: Boolean, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onClick: () -> Unit) {
    val tile = Modifier.fillMaxWidth().clip(KliszaShapes.albumCover).testTag("album_card_${card.albumId}")
        .clickable(role = Role.Button, onClick = onClick)
    val name = if (card.isCamera()) stringResource(R.string.albums_camera) else card.albumName
    if (list) Row(tile, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CoverImage(card.cover, Modifier.size(72.dp), KliszaShapes.albumCover, KliszaIcons.Image, loadThumbnail) {
            if (card.hiddenScope != null) HiddenBadge(Modifier.align(Alignment.TopEnd))
        }
        Column {
            AlbumName(name)
            AlbumTileCount(card.itemCount)
            if (card.archiveToCiemnia && card.itemCount > 0) ArchiveProgress(card)
        }
    } else Column(tile, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CoverImage(card.cover, Modifier.fillMaxWidth().aspectRatio(1f), KliszaShapes.albumCover, KliszaIcons.Image, loadThumbnail) {
            if (card.hiddenScope != null) HiddenBadge(Modifier.align(Alignment.TopEnd))
            if (card.archiveToCiemnia && card.itemCount > 0) {
                Box(Modifier.align(Alignment.BottomStart).padding(4.dp)) { ArchiveProgress(card) }
            }
        }
        AlbumName(name)
        AlbumTileCount(card.itemCount)
    }
}

@Composable
private fun HiddenBadge(modifier: Modifier) {
    Surface(modifier.padding(4.dp), shape = KliszaShapes.button, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Icon(KliszaIcons.EyeOff, stringResource(R.string.album_hidden), Modifier.padding(4.dp).size(16.dp))
    }
}

@Composable
private fun AlbumTileCount(count: Int) {
    if (count == 0) Text(stringResource(R.string.album_empty_card), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    else AlbumCount(count)
}

@Composable
private fun AlbumName(name: String) {
    Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun AlbumCount(count: Int) {
    val formatted = PolishFormats.number().format(count)
    val description = stringResource(R.string.claim_folders_count, formatted)
    Text(formatted, style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { contentDescription = description })
}

@Composable
private fun ArchiveProgress(card: AlbumCard) {
    val formatter = PolishFormats.number()
    val pending = card.itemCount - card.onPcCount
    val reminder = pending > 0 && card.hiddenScope == null && card.newItemsPolicy == NewItemsPolicy.REMIND
    Surface(shape = KliszaShapes.button, color = if (reminder) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!reminder) CircularProgressIndicator({ card.onPcCount.toFloat() / card.itemCount },
                Modifier.size(14.dp), strokeWidth = 2.dp)
            val label = if (reminder) stringResource(R.string.albums_unsent, formatter.format(pending))
                else stringResource(R.string.albums_archive_count, formatter.format(card.onPcCount), formatter.format(card.itemCount))
            Text(label,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun CoverImage(cover: GridMediaItem?, modifier: Modifier, shape: Shape, fallback: ImageVector,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, uri: android.net.Uri? = null,
    overlay: @Composable BoxScope.() -> Unit = {}) {
    val context = LocalContext.current
    val request = remember(context, cover, uri) { cover?.request(context, GridDensity.COLS_4, uri) }
    val hash = cover?.thumbHash
    var preview by remember(hash) { mutableStateOf(hash?.let(ThumbHashPreview::cached)) }
    var image by remember(request) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(hash, image == null) {
        if (image == null && preview == null && hash != null) preview = ThumbHashPreview.load(hash)
    }
    LaunchedEffect(request) { image = request?.let { loadThumbnail(it) } }
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val bitmap = image ?: preview
        if (bitmap == null) Icon(fallback, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        else Image(bitmap.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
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
