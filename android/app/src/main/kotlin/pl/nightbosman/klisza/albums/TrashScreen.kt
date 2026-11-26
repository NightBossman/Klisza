package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.TrashTile
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.files.TrashUndoResult
import pl.nightbosman.klisza.core.media.ThumbnailLoader
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.navigation.SelectionTopBar
import pl.nightbosman.klisza.photos.PhotosEmptyState

@Composable
internal fun TrashRoute(coordinator: DeleteCoordinator?, privateAccess: PrivateAlbumAccess?, showPrivate: Boolean,
    allFiles: Boolean, onBack: () -> Unit, openPrivate: () -> Unit, grantFiles: () -> Unit) {
    val context = LocalContext.current
    val session = if (showPrivate) privateAccess?.session?.collectAsState()?.value else null
    val unlocked = { showPrivate && privateAccess?.unlocked == true }
    val publicLoader = if (showPrivate) null else remember(context) { ThumbnailLoader(context.applicationContext, disk = null) }
    DisposableEffect(showPrivate, privateAccess, publicLoader) {
        onDispose {
            if (showPrivate) privateAccess?.lock()
            publicLoader?.clearMemory()
        }
    }
    LaunchedEffect(allFiles) { if (!allFiles && showPrivate) privateAccess?.lock() }
    val flow = remember(coordinator) { coordinator?.observeTrash() }
    val entries = if (allFiles && (!showPrivate || session != null))
        flow?.collectAsStateWithLifecycle(initialValue = null)?.value else null
    val unlockError = if (showPrivate) privateAccess?.error?.collectAsState()?.value else null
    val loader = if (showPrivate) session else publicLoader
    key(session, allFiles) {
        TrashScreen(entries, showPrivate, onBack,
            openPrivate = privateAccess?.let { { openPrivate(); it.unlock() } },
            load = { entry -> coordinator?.thumbnail(entry, unlocked)?.let { loader?.load(it) } },
            restore = { ids -> coordinator?.restore(ids, unlocked) ?: TrashUndoResult(0, ids.size) }) {
            when {
                !allFiles -> PhotosEmptyState(KliszaIcons.Trash2, stringResource(R.string.trash_read_access),
                    stringResource(R.string.onboarding_grant), grantFiles)
                showPrivate && session == null -> PhotosEmptyState(KliszaIcons.Lock,
                    stringResource(unlockError ?: R.string.private_locked),
                    stringResource(R.string.private_unlock).takeIf { privateAccess != null },
                    onAction = { privateAccess?.unlock() })
                coordinator == null -> PhotosEmptyState(KliszaIcons.Trash2, stringResource(R.string.trash_empty))
                else -> KliszaLoadingIndicator(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun TrashScreen(entries: List<TrashTile>?, showPrivate: Boolean, onBack: () -> Unit,
    openPrivate: (() -> Unit)?, load: suspend (TrashTile) -> Bitmap?, restore: suspend (Set<String>) -> TrashUndoResult,
    unavailable: @Composable () -> Unit) {
    val visible = remember(entries, showPrivate) { entries.orEmpty().filter { it.isPrivate == showPrivate } }
    val privateCount = if (showPrivate) 0 else remember(entries) { entries.orEmpty().count { it.isPrivate } }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    val chosen = remember(selection, visible) { visible.filter { it.mediaId in selection } }
    var writing by remember { mutableStateOf(false) }
    val notice = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberKliszaHaptics()
    val restored = stringResource(R.string.trash_restored)
    val partial = stringResource(R.string.trash_restore_partial)
    val failed = stringResource(R.string.trash_restore_failed)
    val back = {
        if (!writing) {
            if (chosen.isEmpty()) onBack() else selection = emptySet()
        }
    }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).testTag("trash_screen")) {
        if (chosen.isEmpty()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                KliszaTextButton(back, enabled = !writing) { Text(stringResource(R.string.onboarding_back)) }
                Text(stringResource(if (showPrivate) R.string.albums_private else R.string.albums_trash),
                    Modifier.padding(horizontal = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            }
        } else SelectionTopBar(SelectionSummary(chosen.size, chosen.fold(0L) { bytes, item ->
            bytes + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - bytes)
        }, chosen.count { it.transferState == TransferState.RECEIVED }), back)
        Box(Modifier.weight(1f)) {
            when {
                entries == null -> unavailable()
                visible.isEmpty() && privateCount == 0 ->
                    PhotosEmptyState(KliszaIcons.Trash2, stringResource(R.string.trash_empty))
                else -> TrashGrid(visible, privateCount, selection, writing, openPrivate, load) { id ->
                    haptics.play(if (chosen.isEmpty()) KliszaHaptic.SELECTION_START else KliszaHaptic.SELECTION_TICK)
                    selection = if (id in selection) selection - id else selection + id
                }
            }
            AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter))
        }
        if (chosen.isNotEmpty()) {
            KliszaButton(onClick = {
                writing = true
                scope.launch {
                    val result = try { restore(chosen.mapTo(linkedSetOf()) { it.mediaId }) } finally { writing = false }
                    if (result.restored > 0) selection = emptySet()
                    haptics.play(if (result.restored == 0) KliszaHaptic.REJECT else KliszaHaptic.CONFIRM)
                    notice.currentSnackbarData?.dismiss()
                    notice.showSnackbar(when {
                        result.restored == 0 -> failed
                        result.failed > 0 -> partial
                        else -> restored
                    })
                }
            }, modifier = Modifier.fillMaxWidth().padding(KliszaSpacing.screen).testTag("trash_restore"), enabled = !writing) {
                Text(stringResource(R.string.trash_restore))
            }
        }
    }
}

@Composable
private fun TrashGrid(entries: List<TrashTile>, privateCount: Int, selection: Set<String>, writing: Boolean,
    openPrivate: (() -> Unit)?, load: suspend (TrashTile) -> Bitmap?, onSelect: (String) -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    val minimum = if (LocalDensity.current.fontScale > 1.3f) 190.dp else 148.dp
    LazyVerticalGrid(GridCells.Adaptive(minimum), Modifier.fillMaxSize().testTag("trash_grid"),
        contentPadding = PaddingValues(KliszaSpacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (privateCount > 0) item(key = "private", span = { GridItemSpan(maxLineSpan) }) {
            Surface(onClick = { openPrivate?.invoke() }, enabled = !writing && selection.isEmpty() && openPrivate != null,
                modifier = Modifier.testTag("trash_private"), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = KliszaShapes.collection) {
                Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(KliszaIcons.Lock, null)
                    Text(stringResource(R.string.trash_private_count, PolishFormats.number().format(privateCount)))
                }
            }
        }
        items(entries, key = { "media_${it.mediaId}" }) { entry ->
            TrashTileCard(entry, now, entry.mediaId in selection, !writing, load) { onSelect(entry.mediaId) }
        }
    }
}

@Composable
private fun TrashTileCard(entry: TrashTile, now: Long, selected: Boolean, enabled: Boolean,
    load: suspend (TrashTile) -> Bitmap?, onSelect: () -> Unit) {
    val bitmap by produceState<Bitmap?>(null, entry.trashedPath) { value = load(entry) }
    val hash = entry.thumbHash
    var preview by remember(hash) { mutableStateOf(ThumbHashPreview.cached(hash)) }
    LaunchedEffect(hash, bitmap == null) {
        if (hash != null && bitmap == null && preview == null) preview = ThumbHashPreview.load(hash)
    }
    val remaining = entry.expiresAtMs?.let { if (it <= now) 0 else it - now }
    val expiry = when {
        entry.isExpiryHeld -> stringResource(R.string.trash_expiry_held)
        remaining == null -> stringResource(R.string.trash_expiry_never)
        remaining == 0L -> stringResource(R.string.trash_expiry_due)
        remaining <= TimeUnit.DAYS.toMillis(1) -> stringResource(R.string.trash_expiry_one_day)
        else -> stringResource(R.string.trash_expiry_days, PolishFormats.number().format(1 + TimeUnit.MILLISECONDS.toDays(remaining - 1)))
    }
    val status = stringResource(when (entry.transferState) {
        TransferState.RECEIVED -> R.string.trash_transfer_received
        TransferState.QUEUED -> R.string.trash_transfer_queued
        TransferState.FAILED -> R.string.trash_transfer_failed
        else -> R.string.trash_transfer_unknown
    })
    Surface(shape = KliszaShapes.albumCover,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.testTag("trash_tile_${entry.mediaId}")
            .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onSelect() })) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center) {
                val image = bitmap ?: preview
                if (image != null) Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(if (entry.mediaType == MediaType.VIDEO) KliszaIcons.Clapperboard else KliszaIcons.Image, null)
                if (selected) Surface(Modifier.align(Alignment.TopEnd).padding(8.dp), shape = KliszaShapes.button,
                    color = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(KliszaIcons.CircleCheck, null, Modifier.padding(4.dp).size(24.dp))
                }
            }
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.originalDisplayName, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge)
                Surface(shape = KliszaShapes.chip, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Text(expiry, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                }
                Text(status, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
