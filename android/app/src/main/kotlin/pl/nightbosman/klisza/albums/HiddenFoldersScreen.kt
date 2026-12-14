package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BackTitle
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.rememberDecodedIcon
import pl.nightbosman.klisza.core.data.AlbumCard
import pl.nightbosman.klisza.core.data.HiddenOwnerCard
import pl.nightbosman.klisza.core.data.SourceAppEntity
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.HideScope
import pl.nightbosman.klisza.core.model.ThumbnailRequest

internal data class HiddenFoldersState(val folders: List<AlbumCard> = emptyList(),
    val owners: List<HiddenOwnerCard> = emptyList(), val loading: Boolean = true, val failed: Boolean = false)

@Composable
internal fun HideAlbumSheet(albumId: String, model: AlbumsViewModel, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onResult: (Boolean) -> Unit) {
    var owner by remember(albumId) { mutableStateOf<SourceAppEntity?>(null) }
    var systemAvailable by remember(albumId) { mutableStateOf<Boolean?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(albumId, model) { owner = model.hideOptionOwner(albumId) }
    LaunchedEffect(albumId, model) { systemAvailable = model.canHideInSystem(albumId) }
    KliszaBottomSheet(visible = visible, onDismissRequest = { if (!saving) onDismiss() },
        sheetGesturesEnabled = !saving, dismissOnBackPress = !saving, onExited = onExited) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
            .padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            Text(stringResource(R.string.album_hide), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            KliszaButton({
                saving = true
                model.hideFolders(setOf(albumId), onResult)
            }, Modifier.fillMaxWidth(), enabled = !saving) { Text(stringResource(R.string.album_hide_in_app)) }
            KliszaTextButton({
                saving = true
                model.hideInSystem(albumId, onResult)
            }, Modifier.fillMaxWidth(), enabled = !saving && systemAvailable == true) {
                Text(stringResource(R.string.album_hide_in_system))
            }
            Text(stringResource(if (systemAvailable == false) R.string.album_hide_system_unavailable
                else R.string.album_hide_system_help), style = MaterialTheme.typography.bodyMedium)
            owner?.let { app ->
                KliszaTextButton({
                    saving = true
                    model.hideOwner(albumId, app.sourceApp, onResult)
                }, Modifier.fillMaxWidth(), enabled = !saving) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                        OwnerIcon(app.sourceApp, app.icon)
                        Column {
                            Text(stringResource(R.string.album_hide_owner))
                            Text(app.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HiddenFoldersScreen(model: AlbumsViewModel, onBack: () -> Unit,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?) {
    val state by model.hiddenFolders.collectAsStateWithLifecycle(HiddenFoldersState())
    val notice = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.hidden_folders_restore_failed)
    val onResult: (Boolean) -> Unit = { success ->
        if (!success) scope.launch { notice.showSnackbar(failed) }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            BackTitle(stringResource(R.string.hidden_folders), onBack, Modifier.padding(KliszaSpacing.screen))
            val grid = rememberLazyGridState()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyVerticalGrid(GridCells.Adaptive(140.dp), Modifier.fillMaxSize(), state = grid,
                    contentPadding = PaddingValues(KliszaSpacing.screen),
                    flingBehavior = rememberKliszaFlingBehavior(),
                    horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.albumGrid),
                    verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
                when {
                    state.loading -> item(span = { GridItemSpan(maxLineSpan) }) { KliszaLoadingIndicator(Modifier.size(48.dp)) }
                    state.failed -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Text(stringResource(R.string.hidden_folders_read_failed), color = MaterialTheme.colorScheme.error)
                            KliszaTextButton(model::retry) { Text(stringResource(R.string.onboarding_retry)) }
                        }
                    }
                    state.folders.isEmpty() && state.owners.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.hidden_folders_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(state.folders, key = { "folder:" + it.albumId }) { card ->
                    HiddenCard(if (card.isCamera()) stringResource(R.string.albums_camera) else card.albumName,
                        if (card.restorableScope == HideScope.SYSTEM) R.string.hidden_scope_system else R.string.hidden_scope_app,
                        card.cover, null, null, R.string.hidden_show_folder, loadThumbnail) {
                        model.showFolder(card.albumId, onResult)
                    }
                }
                items(state.owners, key = { "owner:" + it.ruleId }) { card ->
                    HiddenCard(card.ownerLabel, R.string.hidden_scope_owner, card.cover, card.ruleId, card.ownerIcon,
                        R.string.hidden_remove_rule, loadThumbnail) { model.removeOwnerRule(card.ruleId, onResult) }
                }
                }
                KliszaVerticalScrollbar(grid)
            }
        }
        AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun HiddenCard(name: String, mode: Int, cover: GridMediaItem?, ownerKey: String?, ownerIcon: ByteArray?,
    action: Int, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onAction: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CoverImage(cover, Modifier.fillMaxWidth().aspectRatio(1f), KliszaShapes.albumCover, KliszaIcons.EyeOff, loadThumbnail)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ownerIcon != null && ownerKey != null) OwnerIcon(ownerKey, ownerIcon)
            Text(name, style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(mode), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        KliszaTextButton(onAction) { Text(stringResource(action)) }
    }
}

@Composable
private fun OwnerIcon(key: String, bytes: ByteArray?) {
    val icon = rememberDecodedIcon(key, bytes)
    if (icon != null) Image(icon, null, Modifier.size(KliszaIconSizes.chip))
}
