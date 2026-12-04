package pl.nightbosman.klisza.albums

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.MediaSortDialog
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.ScreenshotSource
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.navigation.SelectionTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlbumScreen(album: AlbumEntity?, collection: Collection?, selection: SelectionSummary?,
    onBack: () -> Unit, onClearSelection: () -> Unit, sort: MediaSort, onSort: (MediaSort) -> Unit,
    onClaim: (Boolean) -> Unit, sources: List<ScreenshotSource>, source: String?, onSource: (String?) -> Unit,
    notice: SnackbarHostState?, onPickCover: (() -> Unit)?, onRename: (() -> Unit)?, selectionActions: @Composable () -> Unit,
    onHide: (() -> Unit)? = null, onDeleteAlbum: (() -> Unit)? = null, showAlbumMenu: Boolean = true,
    onCleaner: (() -> Unit)? = null, ciemniaAction: (@Composable () -> Unit)? = null,
    onArchiveSettings: (() -> Unit)? = null, onSendMissing: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null,
    grid: @Composable () -> Unit) {
    val title = when {
        collection != null -> stringResource(collection.label)
        album != null -> albumTitle(album)
        else -> stringResource(R.string.albums_title)
    }
    val insets = WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
    Column(Modifier.fillMaxSize().windowInsetsPadding(insets).testTag("album_detail")) {
        if (selection == null) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                KliszaTextButton(onBack) { Text(stringResource(R.string.onboarding_back)) }
                Text(title, Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
                    maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                ciemniaAction?.invoke()
                if (album != null && showAlbumMenu)
                    AlbumMenu(album, title, sort, onSort, onClaim, onPickCover, onRename, onHide, onDeleteAlbum,
                        onCleaner, onArchiveSettings, onSendMissing, onArchive)
            }
            if (collection == Collection.SCREENSHOTS && (sources.isNotEmpty() || source != null))
                SourceFilters(sources, source, onSource)
        } else SelectionTopBar(selection, onClearSelection)
        Box(Modifier.weight(1f)) {
            grid()
            if (notice != null) AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter))
        }
        if (selection != null) selectionActions()
    }
}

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
        IconButton({ expanded = true }, Modifier.size(KliszaSpacing.touchTarget)) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.claim_folder_menu, name))
        }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.sort_title)) },
                onClick = { expanded = false; sorting = true })
            DropdownMenuItem(text = { Text(stringResource(R.string.album_set_cover)) }, enabled = onPickCover != null,
                onClick = { expanded = false; onPickCover?.invoke() })
            if (onRename != null && FolderPolicy.operations(album.folderClass).canRename) {
                DropdownMenuItem(text = { Text(stringResource(R.string.rename_action)) },
                    onClick = { expanded = false; onRename() })
            }
            when (album.folderClass) {
                FolderClass.UNKNOWN -> DropdownMenuItem(text = { Text(stringResource(R.string.claim_folder_action)) },
                    onClick = { expanded = false; confirming = true })
                FolderClass.OWN -> DropdownMenuItem(text = { Text(stringResource(R.string.claim_folder_undo)) },
                    onClick = { expanded = false; onClaim(false) })
                else -> Unit
            }
            if (onHide != null && album.hideScope == null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.album_hide)) },
                    leadingIcon = { Icon(KliszaIcons.EyeOff, null) },
                    onClick = { expanded = false; onHide() })
            }
            if (onArchiveSettings != null) {
                DropdownMenuItem(text = { Text(stringResource(if (album.archiveToCiemnia)
                    R.string.album_archive_settings else R.string.album_archive_enable)) },
                    leadingIcon = { Icon(KliszaIcons.Archive, null) },
                    onClick = { expanded = false; onArchiveSettings() })
            }
            if (onSendMissing != null && album.archiveToCiemnia) {
                DropdownMenuItem(text = { Text(stringResource(R.string.album_archive_send_missing)) },
                    onClick = { expanded = false; onSendMissing() })
            }
            if (onArchive != null && album.archiveToCiemnia) {
                DropdownMenuItem(text = { Text(stringResource(R.string.album_archive_flow)) },
                    onClick = { expanded = false; onArchive() })
            }
            if (onCleaner != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.cleaner_album_action)) },
                    onClick = { expanded = false; onCleaner() })
            }
            if (onDeleteAlbum != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.album_delete_action), color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(KliszaIcons.Trash2, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { expanded = false; onDeleteAlbum() }, modifier = Modifier.testTag("album_delete"))
            }
        }
    }
    if (sorting) MediaSortDialog(sort, { sorting = false }) { sorting = false; onSort(it) }
    if (confirming) AlertDialog({ confirming = false }, title = { Text(stringResource(R.string.claim_folder_action)) },
        text = { Text(stringResource(R.string.claim_folders_warning)) },
        shape = KliszaShapes.dialog, confirmButton = {
            KliszaButton({ confirming = false; onClaim(true) }) { Text(stringResource(R.string.claim_folders_confirm)) }
        }, dismissButton = {
            KliszaTextButton({ confirming = false }) { Text(stringResource(R.string.claim_folders_cancel)) }
        })
}

@Composable
private fun SourceFilters(sources: List<ScreenshotSource>, source: String?, onSource: (String?) -> Unit) {
    LazyRow(Modifier.fillMaxWidth().testTag("screenshot_sources"),
        contentPadding = PaddingValues(horizontal = KliszaSpacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(source == null, { onSource(null) },
                { Text(stringResource(R.string.albums_sources_all)) }, Modifier.heightIn(min = KliszaSpacing.touchTarget))
        }
        items(sources, key = { it.packageName }) { app ->
            FilterChip(source == app.packageName, { onSource(if (source == app.packageName) null else app.packageName) },
                { Text(app.label) }, Modifier.widthIn(max = 220.dp).heightIn(min = KliszaSpacing.touchTarget),
                leadingIcon = {
                    val icon = remember(app.icon) { app.icon?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
                    if (icon != null) Image(icon.asImageBitmap(), null, Modifier.size(KliszaIconSizes.chip))
                    else Icon(KliszaIcons.Smartphone, null, Modifier.size(KliszaIconSizes.chip))
                })
        }
    }
}
