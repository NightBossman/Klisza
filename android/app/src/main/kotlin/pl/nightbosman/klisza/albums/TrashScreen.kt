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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.TrashExpiryWindow
import pl.nightbosman.klisza.TrashRetention
import pl.nightbosman.klisza.UserMutationBus
import pl.nightbosman.klisza.throttleLatest
import pl.nightbosman.klisza.trashDayMs
import pl.nightbosman.klisza.core.data.TrashExpiryItem
import pl.nightbosman.klisza.core.data.TrashTile
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.DeleteCoordinator
import pl.nightbosman.klisza.core.files.TrashDeleteResult
import pl.nightbosman.klisza.core.files.TrashUndoResult
import pl.nightbosman.klisza.core.media.ThumbnailLoader
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.SelectionSummary
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.navigation.SelectionTopBar
import pl.nightbosman.klisza.photos.PhotosEmptyState

private data class PreparedTrash(
    val visible: List<TrashTile>,
    val candidates: List<TrashExpiryItem>,
    val privateCount: Int,
)

@Composable
internal fun TrashRoute(coordinator: DeleteCoordinator?, privateAccess: PrivateAlbumAccess?, showPrivate: Boolean,
    allFiles: Boolean, onBack: () -> Unit, openPrivate: () -> Unit, grantFiles: () -> Unit,
    retentionDays: Int?, restoreRequested: Boolean, consumeRestore: () -> Unit) {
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
    val retention = remember { TrashRetention() }
    val flow = remember(coordinator, showPrivate, retentionDays) {
        coordinator?.observeTrash()?.throttleLatest(INDEX_UPDATE_PERIOD_MS)?.map { entries ->
            val visible = entries.filter { it.isPrivate == showPrivate }.map {
                it.copy(expiresAtMs = retention.deadline(it.trashedPath, it.retentionStartedAtMs ?: it.trashedAtMs, retentionDays))
            }.sortedWith(compareBy({ it.isExpiryHeld }, { it.expiresAtMs ?: Long.MAX_VALUE }, { it.trashedAtMs }, { it.mediaId }))
            val candidates = entries.map {
                TrashExpiryItem(it.mediaId, it.trashedPath, it.trashedAtMs, it.isExpiryHeld, it.isPrivate, it.sizeBytes,
                    it.retentionStartedAtMs)
            }
            val privateCount = if (showPrivate) 0 else entries.count { it.isPrivate }
            PreparedTrash(visible, candidates, privateCount)
        }?.distinctUntilChanged()?.flowOn(Dispatchers.Default)
    }
    val prepared = if (allFiles && (!showPrivate || session != null))
        flow?.collectAsStateWithLifecycle(initialValue = null)?.value else null
    val unlockError = if (showPrivate) privateAccess?.error?.collectAsState()?.value else null
    val loader = if (showPrivate) session else publicLoader
    key(session, allFiles) {
        TrashScreen(prepared, showPrivate, onBack, retentionDays, restoreRequested, consumeRestore,
            openPrivate = privateAccess?.let { { openPrivate(); it.unlock() } },
            load = { entry -> coordinator?.thumbnail(entry, unlocked)?.let { loader?.load(it) } },
            restore = { ids -> (coordinator?.restore(ids, unlocked) ?: TrashUndoResult(0, ids.size)).also { if (it.restored > 0) UserMutationBus.mark() } },
            deleteConfirmed = { tiles -> (coordinator?.deletePermanently(tiles, unlocked) ?: TrashDeleteResult(0, tiles.size)).also { if (it.deleted > 0) UserMutationBus.mark() } }) {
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
private fun TrashScreen(prepared: PreparedTrash?, showPrivate: Boolean, onBack: () -> Unit,
    retentionDays: Int?, restoreRequested: Boolean, consumeRestore: () -> Unit,
    openPrivate: (() -> Unit)?, load: suspend (TrashTile) -> Bitmap?, restore: suspend (Set<String>) -> TrashUndoResult,
    deleteConfirmed: suspend (List<TrashTile>) -> TrashDeleteResult, unavailable: @Composable () -> Unit) {
    val retention = remember { TrashRetention() }
    val visible = prepared?.visible.orEmpty()
    val candidates = prepared?.candidates.orEmpty()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay((trashDayMs / 48).coerceAtMost(60_000))
            now = System.currentTimeMillis()
        }
    }
    val window = remember(candidates, retentionDays, now) { retention.window(candidates, retentionDays, now) }
    val privateCount = prepared?.privateCount ?: 0
    var selection by remember { mutableStateOf(emptySet<String>()) }
    val visibleById = remember(visible) { visible.associateBy { it.mediaId } }
    val chosen = remember(selection, visible, visibleById) {
        if (selection.isEmpty()) emptyList()
        else if (selection.size * 4 < visible.size) selection.mapNotNull(visibleById::get)
        else visible.filter { it.mediaId in selection }
    }
    var writing by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf<List<TrashTile>?>(null) }
    val notice = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberKliszaHaptics()
    val restored = stringResource(R.string.trash_restored)
    val partial = stringResource(R.string.trash_restore_partial)
    val failed = stringResource(R.string.trash_restore_failed)
    val deleted = stringResource(R.string.trash_deleted)
    val deletePartial = stringResource(R.string.trash_delete_partial)
    val deleteFailed = stringResource(R.string.trash_delete_failed)
    suspend fun restoreItems(ids: Set<String>) {
        writing = true
        val result = try { restore(ids) } finally { writing = false }
        if (result.restored > 0) selection = emptySet()
        haptics.play(if (result.restored == 0) KliszaHaptic.REJECT else KliszaHaptic.CONFIRM)
        notice.currentSnackbarData?.dismiss()
        scope.launch {
            notice.showSnackbar(when {
                result.restored == 0 -> failed
                result.failed > 0 -> partial
                else -> restored
            })
        }
    }
    LaunchedEffect(restoreRequested, prepared != null) {
        if (restoreRequested && prepared != null) {
            val upcoming = retention.window(candidates, retentionDays, System.currentTimeMillis()).upcoming
            val ids = upcoming.filter { it.isPrivate == showPrivate }.mapTo(linkedSetOf()) { it.mediaId }
            if (ids.isNotEmpty()) restoreItems(ids)
            if (!showPrivate && upcoming.any { it.isPrivate } && openPrivate != null) openPrivate()
            else consumeRestore()
        }
    }
    val back = {
        if (!writing) {
            if (chosen.isEmpty()) {
                consumeRestore()
                onBack()
            } else selection = emptySet()
        }
    }
    BackHandler(enabled = LocalOverlayActive.current, onBack = back)
    KliszaDialogPresence(confirmation) { targets, visible, onExited ->
        ConfirmTrashDeletion(targets, privateCount > 0, onDismiss = { confirmation = null },
            visible = visible, onExited = onExited) {
            confirmation = null
            writing = true
            scope.launch {
                val result = try { deleteConfirmed(targets) } finally { writing = false }
                if (result.deleted > 0) selection = emptySet()
                haptics.play(if (result.deleted == 0) KliszaHaptic.REJECT else KliszaHaptic.CONFIRM)
                notice.currentSnackbarData?.dismiss()
                notice.showSnackbar(when {
                    result.deleted == 0 -> deleteFailed
                    result.failed > 0 -> deletePartial
                    else -> deleted
                })
            }
        }
    }
    val trashSelection = remember(chosen) {
        if (chosen.isEmpty()) null else SelectionSummary(chosen.size, chosen.fold(0L) { bytes, item ->
            bytes + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - bytes)
        }, chosen.count { it.transferState == TransferState.RECEIVED })
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).testTag("trash_screen")) {
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 8.dp)
                .then(if (trashSelection != null) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier),
                verticalAlignment = Alignment.CenterVertically) {
                BackButton(back, enabled = !writing)
                Text(stringResource(if (showPrivate) R.string.albums_private else R.string.albums_trash),
                    Modifier.padding(start = 4.dp, end = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            }
            KliszaOverlayBarTransition(trashSelection, Modifier.matchParentSize(),
                slideDirection = -0.35f, slideDistance = 10.dp) { summary ->
                SelectionTopBar(summary, back, Modifier.fillMaxSize())
            }
        }
        if (writing) LinearProgressIndicator(Modifier.fillMaxWidth())
        val density = LocalDensity.current
        var bottomBarHeight by remember { mutableIntStateOf(with(density) { 56.dp.roundToPx() }) }
        val bottomInset = with(density) { if (chosen.isNotEmpty() || visible.isNotEmpty()) bottomBarHeight.toDp() else 0.dp }
        val currentSelection by rememberUpdatedState(selection)
        val onToggleTile: (String) -> Unit = remember(haptics) {
            { id ->
                val cur = currentSelection
                haptics.play(if (cur.isEmpty()) KliszaHaptic.SELECTION_START else KliszaHaptic.SELECTION_TICK)
                selection = if (id in cur) cur - id else cur + id
            }
        }
        Box(Modifier.weight(1f)) {
            when {
                prepared == null -> unavailable()
                visible.isEmpty() && privateCount == 0 ->
                    PhotosEmptyState(KliszaIcons.Trash2, stringResource(R.string.trash_empty))
                else -> TrashGrid(visible, privateCount, selection, writing, openPrivate, load, now,
                    window.takeIf { !showPrivate && chosen.isEmpty() && it.upcoming.isNotEmpty() }, bottomInset, onToggleTile)
            }
            AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset))
            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomBarHeight = it.height },
                color = MaterialTheme.colorScheme.surface) {
                KliszaSectionTransition(chosen.isNotEmpty() to visible.isNotEmpty(), Modifier.fillMaxWidth()) { (hasChosen, hasVisible) ->
                    if (hasChosen) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen)) {
                            KliszaButton(onClick = {
                                val ids = chosen.mapTo(linkedSetOf()) { it.mediaId }
                                writing = true
                                scope.launch { restoreItems(ids) }
                            }, modifier = Modifier.fillMaxWidth().testTag("trash_restore"), enabled = !writing) {
                                Text(stringResource(R.string.trash_restore))
                            }
                            KliszaTextButton({ confirmation = chosen }, Modifier.fillMaxWidth().testTag("trash_delete"), enabled = !writing) {
                                Text(stringResource(R.string.trash_delete), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    } else if (hasVisible) {
                        KliszaTextButton({ confirmation = visible }, Modifier.fillMaxWidth().testTag("trash_empty_action"), enabled = !writing) {
                            Text(stringResource(R.string.trash_empty_action), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmTrashDeletion(targets: List<TrashTile>, privateRemain: Boolean, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onConfirm: () -> Unit) {
    val unreceived = targets.count { it.transferState != TransferState.RECEIVED }
    val directed = targets.count { it.needsTransferWarning }
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog,
        modifier = Modifier.testTag("trash_delete_dialog"), onExited = onExited,
        title = { Text(stringResource(R.string.trash_delete)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(PolishFormats.text(pluralStringResource(R.plurals.trash_delete_summary, targets.size,
                    PolishFormats.number().format(targets.size))))
                if (unreceived > directed) Text(PolishFormats.text(pluralStringResource(R.plurals.trash_delete_no_receipt,
                    unreceived, PolishFormats.number().format(unreceived))))
                if (directed > 0) Text(PolishFormats.text(pluralStringResource(R.plurals.trash_delete_unreceived,
                    directed, PolishFormats.number().format(directed))), color = MaterialTheme.colorScheme.error)
                if (privateRemain) Text(stringResource(R.string.trash_delete_private_remain))
            }
        },
        confirmButton = {
            KliszaTextButton(onConfirm, Modifier.testTag("trash_delete_confirm")) {
                Text(stringResource(R.string.trash_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) } })
}

@Composable
private fun TrashGrid(entries: List<TrashTile>, privateCount: Int, selection: Set<String>, writing: Boolean,
    openPrivate: (() -> Unit)?, load: suspend (TrashTile) -> Bitmap?, now: Long,
    window: TrashExpiryWindow?, bottomPadding: androidx.compose.ui.unit.Dp, onSelect: (String) -> Unit) {
    val minimum = if (LocalDensity.current.fontScale > 1.3f) 190.dp else 148.dp
    val grid = rememberLazyGridState()
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(GridCells.Adaptive(minimum), Modifier.fillMaxSize().testTag("trash_grid"),
            state = grid, flingBehavior = rememberKliszaFlingBehavior(),
            contentPadding = PaddingValues(start = KliszaSpacing.screen, end = KliszaSpacing.screen,
                top = KliszaSpacing.screen, bottom = KliszaSpacing.screen + bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        if (window != null) item(key = "expiry", span = { GridItemSpan(maxLineSpan) }) {
            Surface(shape = KliszaShapes.collection, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.testTag("trash_expiry_banner")) {
                Column(Modifier.padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val count = window.upcoming.size
                    Text(PolishFormats.text(pluralStringResource(R.plurals.trash_expiry_banner, count,
                        PolishFormats.number().format(count))), style = MaterialTheme.typography.bodyLarge)
                    if (window.held > 0) Text(stringResource(R.string.trash_expiry_held_count,
                        PolishFormats.number().format(window.held)), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        items(entries, key = { "media_${it.mediaId}" }, contentType = { "trash_tile" }) { entry ->
            TrashTileCard(entry, now, entry.mediaId in selection, !writing, load, onSelect)
        }
        }
        KliszaVerticalScrollbar(grid)
    }
}

@Composable
private fun TrashTileCard(entry: TrashTile, now: Long, selected: Boolean, enabled: Boolean,
    load: suspend (TrashTile) -> Bitmap?, onSelect: (String) -> Unit) {
    val bitmap by produceState<Bitmap?>(null, entry.trashedPath) { value = load(entry) }
    val hash = entry.thumbHash
    var preview by remember(entry.mediaId, entry.trashedPath, hash != null) { mutableStateOf(ThumbHashPreview.cached(hash)) }
    LaunchedEffect(entry.mediaId, entry.trashedPath, hash != null, bitmap == null) {
        if (hash != null && bitmap == null && preview == null) preview = ThumbHashPreview.load(hash)
    }
    val remaining = entry.expiresAtMs?.let { if (it <= now) 0 else it - now }
    val expiry = when {
        entry.isExpiryHeld -> stringResource(R.string.trash_expiry_held)
        remaining == null -> stringResource(R.string.trash_expiry_never)
        remaining == 0L -> stringResource(R.string.trash_expiry_due)
        remaining <= trashDayMs -> stringResource(R.string.trash_expiry_one_day)
        else -> stringResource(R.string.trash_expiry_days, PolishFormats.number().format(1 + (remaining - 1) / trashDayMs))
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
            .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onSelect(entry.mediaId) })) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center) {
                val image = bitmap ?: preview
                val imageBitmap = remember(image) { image?.asImageBitmap() }
                if (imageBitmap != null) Image(imageBitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
