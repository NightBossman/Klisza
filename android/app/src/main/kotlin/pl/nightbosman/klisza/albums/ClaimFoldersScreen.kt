package pl.nightbosman.klisza.albums

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.BackButtonInset
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.ClaimFolder
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton as TextButton
import pl.nightbosman.klisza.core.designsystem.KliszaButton as Button
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.onboarding.InitialIndexProgress
import pl.nightbosman.klisza.onboarding.OnboardingButton
import pl.nightbosman.klisza.onboarding.OnboardingProgress

@Composable
fun ClaimFoldersScreen(state: ClaimFoldersState, index: InitialIndexState, onToggle: (String) -> Unit,
    onClaim: () -> Unit, onUnclaim: (String) -> Unit, onNext: () -> Unit, onSkip: () -> Unit,
    onBack: () -> Unit, onRetry: () -> Unit, onboarding: Boolean = false, steps: Int = 8,
    onVisibleItems: (List<String>) -> Unit = {}) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val available = remember(state.folders, onboarding) {
        state.folders.filter { it.album.folderClass == FolderClass.UNKNOWN ||
            (!onboarding && it.album.folderClass == FolderClass.OWN) }
    }
    val coverByAlbumId = remember(available) {
        HashMap<String, String?>(available.size * 2).apply {
            for (folder in available) this[folder.album.albumId] = folder.visibleCoverId
        }
    }
    val ready = !state.loading && !state.failed && index is InitialIndexState.Ready
    val grid = rememberLazyGridState()
    val visibleCallback by rememberUpdatedState(onVisibleItems)
    DisposableEffect(Unit) { onDispose { visibleCallback(emptyList()) } }
    LaunchedEffect(grid, coverByAlbumId) {
        snapshotFlow {
            val ids = grid.layoutInfo.visibleItemsInfo.mapNotNull { tile ->
                coverByAlbumId[tile.key]
            }.distinct()
            ids to grid.isScrollInProgress
        }.distinctUntilChanged().collectLatest { (ids, scrolling) ->
            if (scrolling) delay(120)
            visibleCallback(ids)
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
        BackButton(onBack, Modifier.offset(x = -BackButtonInset), enabled = !state.saving)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(columns = GridCells.Adaptive(if (LocalDensity.current.fontScale >= 1.5f) 152.dp else 108.dp), state = grid,
                flingBehavior = rememberKliszaFlingBehavior(),
                modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 24.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center) {
                        Icon(KliszaIcons.FolderInput, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(R.string.claim_folders_title), style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.claim_folders_description), style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center)
                    if (!ready) InitialIndexProgress(index)
                    if (ready && available.isEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Text(stringResource(R.string.claim_folders_empty), textAlign = TextAlign.Center)
                    }
                    if (state.failed || index is InitialIndexState.Failed) {
                        Text(stringResource(R.string.claim_folders_failed), color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.onboarding_retry)) }
                    }
                }
            }
            items(available, key = { it.album.albumId }) { folder ->
                ClaimFolderTile(folder, folder.album.albumId in state.selected, !state.saving,
                    { onToggle(folder.album.albumId) }, { onUnclaim(folder.album.albumId) })
            }
            }
            KliszaVerticalScrollbar(grid)
        }
        if (onboarding) Box(Modifier.align(Alignment.CenterHorizontally)) { OnboardingProgress(steps - 2, steps) }
        if (onboarding) TextButton(onClick = onSkip, enabled = !state.saving,
            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.onboarding_skip))
        }
        OnboardingButton(onClick = { if (state.selected.isEmpty()) onNext() else confirming = true },
            enabled = ready && !state.saving) {
            Text(if (state.selected.isEmpty()) stringResource(if (onboarding) R.string.onboarding_next else R.string.claim_folders_done)
                else stringResource(R.string.claim_folders_apply, PolishFormats.number().format(state.selected.size)))
        }
        Spacer(Modifier.height(16.dp))
    }
    KliszaModalSlot(confirming) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { if (!state.saving) confirming = false },
            onExited = onExited,
            title = { Text(stringResource(R.string.claim_folder_action)) },
            text = { Text(stringResource(R.string.claim_folders_warning)) },
            confirmButton = {
                Button(onClick = { confirming = false; onClaim() }, enabled = !state.saving) {
                    Text(stringResource(R.string.claim_folders_confirm))
                }
            }, dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.claim_folders_cancel)) } })
    }
}

@Composable
private fun ClaimFolderTile(folder: ClaimFolder, selected: Boolean, enabled: Boolean,
    onToggle: () -> Unit, onUnclaim: () -> Unit) {
    val own = folder.album.folderClass == FolderClass.OWN
    var menu by remember { mutableStateOf(false) }
    val count = stringResource(R.string.claim_folders_count, PolishFormats.number().format(folder.itemCount))
    val name = folder.album.name.ifEmpty { folder.album.path.ifEmpty { stringResource(R.string.claim_folders_root) } }
    Column(if (own) Modifier else Modifier.toggleable(selected, enabled = enabled, role = Role.Checkbox,
        onValueChange = { onToggle() })) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(KliszaShapes.albumCover)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            FolderCover(folder, Modifier.fillMaxSize())
            if (!own) {
                Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                    Icon(if (selected) KliszaIcons.CircleCheck else KliszaIcons.Circle, null,
                        Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp))
        Text(folder.album.path, style = MaterialTheme.typography.bodySmall, maxLines = 2,
            overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(count, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (own) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.claim_folders_own), style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }, enabled = enabled) {
                        Icon(KliszaIcons.Ellipsis, stringResource(R.string.claim_folder_menu, name))
                    }
                    KliszaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.claim_folder_undo), KliszaIcons.Undo2,
                            onClick = onUnclaim), { menu = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCover(folder: ClaimFolder, modifier: Modifier) {
    val context = LocalContext.current
    val media = folder.cover
    val thumbnail by produceState<android.graphics.Bitmap?>(null, media?.mediaId, media?.generationModified) {
        value = media?.let { loadFolderCover(context, it) }
    }
    val image = remember(thumbnail) { thumbnail?.asImageBitmap() }
    if (image != null) Image(image, null, modifier, contentScale = ContentScale.Crop)
    else Icon(KliszaIcons.Image, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
