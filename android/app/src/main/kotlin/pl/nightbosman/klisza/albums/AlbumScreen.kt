package pl.nightbosman.klisza.albums

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.MediaSortDialog
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.rememberDecodedIcon
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.ScreenshotSource
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.navigation.LocalGalleryBottomPadding
import pl.nightbosman.klisza.navigation.SelectionTopBar

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AlbumScreen(album: AlbumEntity?, collection: Collection?, selection: SelectionSummary?,
    onBack: () -> Unit, onClearSelection: () -> Unit, sort: MediaSort, onSort: (MediaSort) -> Unit,
    onClaim: (Boolean) -> Unit, sources: List<ScreenshotSource>, source: String?, onSource: (String?) -> Unit,
    notice: SnackbarHostState?, onPickCover: (() -> Unit)?, onRename: (() -> Unit)?, selectionActions: @Composable () -> Unit,
    onHide: (() -> Unit)? = null, onDeleteAlbum: (() -> Unit)? = null, showAlbumMenu: Boolean = true,
    onCleaner: (() -> Unit)? = null, ciemniaAction: (@Composable () -> Unit)? = null,
    onArchiveSettings: (() -> Unit)? = null, onSendMissing: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null, fallbackTitle: String? = null,
    sourcesShown: Boolean = true, onSourcesShown: ((Boolean) -> Unit)? = null,
    grid: @Composable () -> Unit) {
    val title = when {
        collection != null -> stringResource(collection.label)
        album != null -> albumTitle(album)
        fallbackTitle != null -> fallbackTitle
        else -> stringResource(R.string.albums_title)
    }
    val selecting = selection != null
    val density = LocalDensity.current
    var selectionBarHeight by remember { mutableIntStateOf(with(density) { 64.dp.roundToPx() }) }
    val bottomPadding = with(density) { if (selecting) selectionBarHeight.toDp() else 0.dp }
    val insets = WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
    Column(Modifier.fillMaxSize().windowInsetsPadding(insets).testTag("album_detail")) {
        Box(Modifier.fillMaxWidth()) {
            Column(if (selecting) Modifier.fillMaxWidth().clearAndSetSemantics { hideFromAccessibility() } else Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().heightIn(min = AlbumTopBarHeight).padding(start = 4.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onBack)
                    Text(title, Modifier.weight(1f).padding(start = 4.dp, end = 8.dp).semantics { heading() },
                        maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    ciemniaAction?.invoke()
                    if (album != null && showAlbumMenu)
                        AlbumMenu(album, title, sort, onSort, onClaim, onPickCover, onRename, onHide, onDeleteAlbum,
                            onCleaner, onArchiveSettings, onSendMissing, onArchive)
                    else SortMenu(title, sort, onSort, sourcesShown.takeIf { collection == Collection.SCREENSHOTS }
                        ?.let { shown -> onSourcesShown?.let { change -> shown to { visible: Boolean ->
                            // A hidden row must not keep filtering the grid out of sight.
                            if (!visible && source != null) onSource(null)
                            change(visible)
                        } } })
                }
                val showSources = collection == Collection.SCREENSHOTS && sourcesShown && (sources.isNotEmpty() || source != null)
                val animations = LocalKliszaAnimationsEnabled.current
                AnimatedVisibility(
                    visible = showSources,
                    enter = if (animations) expandVertically(KliszaMotionScheme.fastSpatialSpec()) + fadeIn(KliszaMotion.barEnter())
                        else EnterTransition.None,
                    exit = if (animations) shrinkVertically(KliszaMotionScheme.fastSpatialSpec()) + fadeOut(KliszaMotion.barExit())
                        else ExitTransition.None,
                ) {
                    SourceFilters(sources, source, onSource)
                }
            }
            KliszaOverlayBarTransition(selection, Modifier.matchParentSize(),
                slideDirection = -0.35f, slideDistance = 10.dp) { summary ->
                SelectionTopBar(summary, onClearSelection, Modifier.fillMaxSize(), minHeight = AlbumTopBarHeight)
            }
        }
        // Overlay selection actions over the grid so entering/exiting selection mode never triggers a full grid resize.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalGalleryBottomPadding provides bottomPadding) { grid() }
            if (notice != null) AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding))
            KliszaOverlayBarTransition(selection, Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { selectionBarHeight = it.height }, slideDirection = 1f, slideDistance = 28.dp) {
                selectionActions()
            }
        }
    }
}

/** One touch target tall, so a 4-column album shows its fourth row whole on the reference phone. */
private val AlbumTopBarHeight = 48.dp

@Composable
internal fun albumTitle(album: AlbumEntity): String =
    if (FolderPolicy.isCamera(album.path)) stringResource(R.string.albums_camera) else album.name

@Composable
private fun AlbumMenu(album: AlbumEntity, name: String, sort: MediaSort, onSort: (MediaSort) -> Unit,
    onClaim: (Boolean) -> Unit, onPickCover: (() -> Unit)?, onRename: (() -> Unit)?, onHide: (() -> Unit)?,
    onDeleteAlbum: (() -> Unit)?, onCleaner: (() -> Unit)?, onArchiveSettings: (() -> Unit)?,
    onSendMissing: (() -> Unit)?, onArchive: (() -> Unit)?) {
    var expanded by remember { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }, Modifier.size(KliszaSpacing.touchTarget).testTag("album_menu")) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.claim_folder_menu, name))
        }
        KliszaDropdownMenu(expanded, { expanded = false }) {
            val entries = buildList {
                add(KliszaMenuEntry(stringResource(R.string.sort_title), KliszaIcons.ArrowUpDown) { sorting = true })
                add(KliszaMenuEntry(stringResource(R.string.album_set_cover), KliszaIcons.Image, enabled = onPickCover != null) {
                    onPickCover?.invoke()
                })
                if (onRename != null && FolderPolicy.operations(album.folderClass).canRename)
                    add(KliszaMenuEntry(stringResource(R.string.rename_action), KliszaIcons.Pencil, onClick = onRename))
                when (album.folderClass) {
                    FolderClass.UNKNOWN -> add(KliszaMenuEntry(stringResource(R.string.claim_folder_action), KliszaIcons.FolderCheck) {
                        confirming = true
                    })
                    FolderClass.OWN -> add(KliszaMenuEntry(stringResource(R.string.claim_folder_undo), KliszaIcons.Undo2) { onClaim(false) })
                    else -> Unit
                }
                if (onHide != null && album.hideScope == null)
                    add(KliszaMenuEntry(stringResource(R.string.album_hide), KliszaIcons.EyeOff, onClick = onHide))
                if (onArchiveSettings != null) add(KliszaMenuEntry(stringResource(if (album.archiveToCiemnia)
                    R.string.album_archive_settings else R.string.album_archive_enable), KliszaIcons.Archive, onClick = onArchiveSettings))
                if (onSendMissing != null && album.archiveToCiemnia)
                    add(KliszaMenuEntry(stringResource(R.string.album_archive_send_missing), KliszaIcons.Ciemnia, onClick = onSendMissing))
                if (onArchive != null && album.archiveToCiemnia)
                    add(KliszaMenuEntry(stringResource(R.string.album_archive_flow), KliszaIcons.Package, onClick = onArchive))
                if (onCleaner != null) add(KliszaMenuEntry(stringResource(R.string.cleaner_album_action), KliszaIcons.Sparkles, onClick = onCleaner))
            }
            val delete = onDeleteAlbum?.let { KliszaMenuEntry(stringResource(R.string.album_delete_action), KliszaIcons.Trash2, tag = "album_delete", onClick = it) }
            KliszaSortedMenuItems(entries, { expanded = false }, delete)
        }
    }
    KliszaModalSlot(sorting) { visible, onExited ->
        MediaSortDialog(sort, { sorting = false }, { sorting = false; onSort(it) }, visible, onExited)
    }
    KliszaModalSlot(confirming) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { confirming = false }, onExited = onExited,
            title = { Text(stringResource(R.string.claim_folder_action)) },
            text = { Text(stringResource(R.string.claim_folders_warning)) },
            shape = KliszaShapes.dialog, confirmButton = {
                KliszaButton({ confirming = false; onClaim(true) }) { Text(stringResource(R.string.claim_folders_confirm)) }
            }, dismissButton = {
                KliszaTextButton({ confirming = false }) { Text(stringResource(R.string.claim_folders_cancel)) }
            })
    }
}

/** Collections and read-only albums keep the menu next to the indicator; Screenshots add the source row switch. */
@Composable
private fun SortMenu(name: String, sort: MediaSort, onSort: (MediaSort) -> Unit,
    sources: Pair<Boolean, (Boolean) -> Unit>? = null) {
    var expanded by remember { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }, Modifier.size(KliszaSpacing.touchTarget).testTag("album_menu")) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.claim_folder_menu, name))
        }
        KliszaDropdownMenu(expanded, { expanded = false }) {
            KliszaSortedMenuItems(listOfNotNull(KliszaMenuEntry(stringResource(R.string.sort_title), KliszaIcons.ArrowUpDown) {
                sorting = true
            }, sources?.let { (shown, change) ->
                KliszaMenuEntry(stringResource(R.string.albums_sources_toggle), KliszaIcons.Eye, tag = "screenshot_sources_toggle",
                    checked = shown) { change(!shown) }
            }), { expanded = false })
        }
    }
    KliszaModalSlot(sorting) { visible, onExited ->
        MediaSortDialog(sort, { sorting = false }, { sorting = false; onSort(it) }, visible, onExited)
    }
}

@Composable
private fun SourceFilters(sources: List<ScreenshotSource>, source: String?, onSource: (String?) -> Unit) {
    LazyRow(Modifier.fillMaxWidth().testTag("screenshot_sources"),
        flingBehavior = rememberKliszaFlingBehavior(),
        contentPadding = PaddingValues(horizontal = KliszaSpacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(source == null, { onSource(null) },
                { Text(stringResource(R.string.albums_sources_all)) }, Modifier.heightIn(min = KliszaSpacing.touchTarget))
        }
        items(sources, key = { it.packageName }) { app ->
            FilterChip(source == app.packageName, { onSource(if (source == app.packageName) null else app.packageName) },
                { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }, Modifier.widthIn(max = 220.dp).heightIn(min = KliszaSpacing.touchTarget),
                leadingIcon = {
                    val icon = rememberDecodedIcon(app.packageName, app.icon)
                    if (icon != null) Image(icon, null, Modifier.size(KliszaIconSizes.chip))
                    else Icon(KliszaIcons.Smartphone, null, Modifier.size(KliszaIconSizes.chip))
                })
        }
    }
}
