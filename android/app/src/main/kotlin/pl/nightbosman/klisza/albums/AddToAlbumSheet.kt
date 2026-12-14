package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumTargetCard
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.ThumbnailRequest

@Composable
internal fun AddToAlbumSheet(request: AddToAlbumRequest, targets: AddToAlbumTargets,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onDismiss: () -> Unit, onRetry: () -> Unit,
    onFolder: ((AlbumTargetCard, String) -> Unit)?, onNewAlbum: (() -> Unit)? = null,
    onPrivate: (() -> Unit)? = null, fromPrivate: Boolean = false,
    visible: Boolean = true, onExited: () -> Unit = {}, onFavorites: () -> Unit) {
    var showApps by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val favorites = stringResource(R.string.favorites)
    val camera = stringResource(R.string.albums_camera)
    val privateAlbum = stringResource(R.string.albums_private)
    val searchable = targets.folders.size > 20
    val filter = query.trim().takeIf { searchable }.orEmpty()
    val folders = remember(targets.folders, showApps) {
        targets.folders.filter { showApps || FolderPolicy.operations(it.folderClass).defaultTarget }
    }
    val matching = remember(folders, filter, camera) {
        if (filter.isEmpty()) folders
        else folders.filter { (if (it.isCamera()) camera else it.albumName).contains(filter, ignoreCase = true) }
    }
    val foldersById = remember(folders) { folders.associateBy { it.albumId } }
    val recent = remember(targets.recent, fromPrivate, foldersById) {
        targets.recent.filter { (!fromPrivate && it == FAVORITES_TARGET_ID) || it in foldersById }
    }
    val cameras = remember(matching) { matching.filter { it.isCamera() } }
    val ownFolders = remember(matching) { matching.filter { it.folderClass == FolderClass.OWN && !it.isCamera() } }
    val otherFolders = remember(matching) { matching.filter { it.folderClass != FolderClass.OWN && !it.isCamera() } }
    val hasAppFolders = remember(targets.folders) { targets.folders.any { it.folderClass == FolderClass.APP } }
    val showFavorites = !fromPrivate && favorites.contains(filter, ignoreCase = true)
    val showPrivate = !fromPrivate && privateAlbum.contains(filter, ignoreCase = true)
    val columns = GridCells.Adaptive(if (LocalDensity.current.fontScale >= 1.5f) 136.dp else 96.dp)
    KliszaBottomSheet(visible = visible, onDismissRequest = onDismiss, onExited = onExited) {
        val fling = rememberKliszaFlingBehavior()
        val grid = rememberLazyGridState()
        Box(Modifier.fillMaxWidth()) {
            LazyVerticalGrid(columns, Modifier.fillMaxWidth().testTag("add_album_sheet"), state = grid,
                flingBehavior = fling,
                contentPadding = PaddingValues(start = KliszaSpacing.screen, end = KliszaSpacing.screen,
                    bottom = KliszaSpacing.section),
                horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid),
                verticalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid)) {
            item(key = "add_album_header", span = { GridItemSpan(maxLineSpan) }) { AddToAlbumHeader(request, loadThumbnail) }
            if (onNewAlbum != null || (filter.isEmpty() && recent.isNotEmpty())) {
                item(key = "add_album_recent_section", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                        if (filter.isEmpty() && recent.isNotEmpty()) TargetHeading(stringResource(R.string.add_album_recent))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid),
                            flingBehavior = fling,
                            modifier = Modifier.testTag("add_album_recent")) {
                            if (onNewAlbum != null) item(key = "new_album") {
                                TargetTile(stringResource(R.string.new_album), null, KliszaIcons.FolderPlus, loadThumbnail,
                                    Modifier.width(72.dp).testTag("add_album_new"), onClick = onNewAlbum)
                            }
                            items(recent.takeIf { filter.isEmpty() }.orEmpty(), key = { it }) { id ->
                                if (id == FAVORITES_TARGET_ID) TargetTile(favorites, targets.favoritesCover,
                                    KliszaIcons.Heart, loadThumbnail, Modifier.width(72.dp), onClick = onFavorites)
                                else foldersById[id]?.let {
                                    FolderTarget(it, request, loadThumbnail, onFolder, modifier = Modifier.width(72.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (searchable) item(key = "add_album_search", span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("add_album_search"),
                    label = { Text(stringResource(R.string.add_album_search)) }, singleLine = true)
            }
            if (showFavorites || showPrivate || cameras.isNotEmpty()) {
                item(key = "add_album_collections_heading", span = { GridItemSpan(maxLineSpan) }) {
                    TargetHeading(stringResource(R.string.add_album_collections))
                }
                if (showFavorites) item(key = FAVORITES_TARGET_ID) {
                    TargetTile(favorites, targets.favoritesCover, KliszaIcons.Heart, loadThumbnail,
                        Modifier.fillMaxWidth().testTag("add_album_favorites"), onClick = onFavorites)
                }
                items(cameras, key = { it.albumId }) { FolderTarget(it, request, loadThumbnail, onFolder) }
                if (showPrivate) item(key = "private") {
                    TargetTile(privateAlbum, null, KliszaIcons.Lock, loadThumbnail,
                        Modifier.fillMaxWidth().testTag("add_album_private"), onClick = onPrivate)
                }
            }
            folderTargets(ownFolders, R.string.albums_own, request, loadThumbnail, onFolder)
            folderTargets(otherFolders, R.string.add_album_other, request, loadThumbnail, onFolder)
            if (targets.loading) item(span = { GridItemSpan(maxLineSpan) }) {
                KliszaLoadingIndicator(Modifier.fillMaxWidth().height(KliszaSpacing.touchTarget))
            }
            if (targets.failed) item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(stringResource(R.string.albums_read_failed), color = MaterialTheme.colorScheme.error)
                    KliszaTextButton(onRetry) { Text(stringResource(R.string.onboarding_retry)) }
                }
            }
            if (!showApps && hasAppFolders) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    KliszaTextButton({ showApps = true }) { Text(stringResource(R.string.add_album_show_folders)) }
                }
            }
            if (filter.isNotEmpty() && matching.isEmpty() && !showFavorites && !showPrivate) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text(stringResource(R.string.add_album_no_results)) }
            }
            }
            KliszaVerticalScrollbar(grid, Modifier.matchParentSize())
        }
    }
}

private fun LazyGridScope.folderTargets(cards: List<AlbumTargetCard>, title: Int, request: AddToAlbumRequest,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onFolder: ((AlbumTargetCard, String) -> Unit)?) {
    if (cards.isEmpty()) return
    item(span = { GridItemSpan(maxLineSpan) }) { TargetHeading(stringResource(title)) }
    items(cards, key = { it.albumId }) { FolderTarget(it, request, loadThumbnail, onFolder) }
}

@Composable
private fun TargetHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun AddToAlbumHeader(request: AddToAlbumRequest, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?) {
    val count = PolishFormats.number().format(request.summary.count)
    val size = PolishFormats.bytes(request.summary.sizeBytes)
    val previewEdgePx = with(LocalDensity.current) { 48.dp.roundToPx() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.sizeIn(minWidth = 68.dp, minHeight = 68.dp).testTag("add_album_preview")) {
            request.previews.asReversed().forEachIndexed { index, item ->
                val shift = (request.previews.lastIndex - index) * 6
                CoverImage(item, Modifier.offset(shift.dp, shift.dp).size(48.dp), KliszaShapes.chip,
                    KliszaIcons.Image, loadThumbnail, knownEdgePx = previewEdgePx)
            }
            Surface(Modifier.align(Alignment.BottomEnd), KliszaShapes.button, color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary) {
                Text(count, Modifier.clearAndSetSemantics { hideFromAccessibility() }
                    .padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.add_to_album), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge)
            val summary = PolishFormats.text(pluralStringResource(R.plurals.add_album_count, request.summary.count, count, size))
            Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun AlbumTargetCard.isCamera() = FolderPolicy.isCamera(albumPath)

@Composable
private fun FolderTarget(card: AlbumTargetCard, request: AddToAlbumRequest,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onFolder: ((AlbumTargetCard, String) -> Unit)?,
    modifier: Modifier = Modifier.fillMaxWidth()) {
    val name = if (card.isCamera()) stringResource(R.string.albums_camera) else card.albumName
    val current = request.isCurrent(card)
    TargetTile(name, card.cover, KliszaIcons.FolderInput, loadThumbnail,
        modifier.testTag("add_album_folder_${card.albumId}"), current = current,
        onClick = onFolder?.takeUnless { current }?.let { open -> { open(card, name) } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TargetTile(name: String, cover: GridMediaItem?, icon: ImageVector,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, modifier: Modifier, current: Boolean = false,
    onClick: (() -> Unit)? = null) {
    TooltipBox(positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(name) } }, state = rememberTooltipState()) {
        val action = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
            else Modifier.semantics(mergeDescendants = true) { disabled() }
        Column(modifier.clip(KliszaShapes.albumCover).then(action),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            CoverImage(cover, Modifier.fillMaxWidth().aspectRatio(1f).alpha(if (current) .55f else 1f),
                KliszaShapes.albumCover, icon, loadThumbnail)
            Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge,
                color = if (current) MaterialTheme.colorScheme.onSurfaceVariant else LocalContentColor.current)
            if (current) Text(stringResource(R.string.add_album_current), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
