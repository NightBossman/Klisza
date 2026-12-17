package pl.nightbosman.klisza.cleaner

import android.graphics.Bitmap
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.CoverImage
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.MediaGrid

/** One tone darker than before, so the cards read as containers on the light surface. */
private val CleanerCardColor @Composable get() = MaterialTheme.colorScheme.surfaceContainer

internal val CleanerCategory.cleanerLabel: Int get() = when (this) {
    CleanerCategory.EXACT_DUPLICATES -> R.string.cleaner_duplicates
    CleanerCategory.SIMILAR -> R.string.cleaner_similar
    CleanerCategory.UNOPENED_LARGE -> R.string.cleaner_unopened
    CleanerCategory.OLD_SCREENSHOTS -> R.string.cleaner_screenshots
    CleanerCategory.DARK -> R.string.cleaner_dark
    CleanerCategory.BLURRY -> R.string.cleaner_blurry
    CleanerCategory.TINY -> R.string.cleaner_tiny
    CleanerCategory.LARGE_VIDEOS -> R.string.cleaner_videos
}

@Composable
internal fun CleanerOverview(snapshot: CleanerSnapshot, scroll: LazyListState,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, open: (CleanerCategory) -> Unit) {
    val orderedCategories = remember(snapshot) { snapshot.categories.sortedBy { it.count == 0 } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().testTag("cleaner_overview"), state = scroll,
            flingBehavior = rememberKliszaFlingBehavior(),
            contentPadding = PaddingValues(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "summary") {
            Surface(Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("cleaner_summary"), shape = KliszaShapes.darkroom,
                color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.padding(horizontal = KliszaSpacing.screen, vertical = KliszaSpacing.section),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(PolishFormats.bytes(snapshot.bytes), style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center)
                    Text(stringResource(R.string.cleaner_recover), style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center)
                }
            }
        }
        items(orderedCategories, key = { it.category.name }) { result ->
            val tag = Modifier.fillMaxWidth().testTag("cleaner_category_" + result.category.name)
            if (result.count > 0) Surface({ open(result.category) }, tag,
                shape = MaterialTheme.shapes.large, color = CleanerCardColor) {
                CleanerSummary(result, loadThumbnail)
            } else Surface(tag, shape = MaterialTheme.shapes.large, color = CleanerCardColor) {
                CleanerSummary(result, loadThumbnail)
            }
        }
        }
        KliszaVerticalScrollbar(scroll)
    }
}

@Composable
private fun CleanerSummary(result: CleanerCategoryResult, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?) {
    val summaryEdgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.roundToPx() }
    Row(Modifier.padding(KliszaSpacing.screen).heightIn(min = KliszaSpacing.touchTarget),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (result.previews.isNotEmpty()) Box(Modifier.width(64.dp + 8.dp * (result.previews.size - 1)).height(80.dp)) {
            result.previews.asReversed().forEachIndexed { index, item ->
                val offset = 8.dp * (result.previews.lastIndex - index)
                CoverImage(item, Modifier.offset(offset, offset).size(64.dp), MaterialTheme.shapes.medium,
                    item.cleanerIcon, loadThumbnail, knownEdgePx = summaryEdgePx)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(result.category.cleanerLabel), style = MaterialTheme.typography.titleMedium)
            val description = when {
                result.count == 0 -> stringResource(R.string.cleaner_empty)
                else -> stringResource(R.string.cleaner_category_summary, PolishFormats.number().format(result.count),
                    PolishFormats.bytes(result.bytes))
            }
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            result.countedSinceMs?.let { since ->
                val pattern = stringResource(R.string.cleaner_unopened_since_pattern)
                val date = remember(since, pattern) {
                    PolishFormats.date(pattern).format(Instant.ofEpochMilli(since).atZone(ZoneId.systemDefault()))
                }
                Text(stringResource(R.string.cleaner_unopened_since, date), Modifier.testTag("cleaner_counted_since"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CleanerCategoryContent(result: CleanerCategoryResult, selected: Set<String>,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, select: (Set<String>) -> Unit,
    open: (GridMediaItem, CleanerGroup) -> Unit, ignore: (Set<String>) -> Unit, reveal: (String) -> Unit,
    move: ((Set<String>) -> Unit)?, allFiles: Boolean, onGrantFiles: () -> Unit,
    settings: AppSettings, onDensity: (GridDensity) -> Unit, active: Boolean) {
    val category = result.category
    var confirming by rememberSaveable(category) { mutableStateOf(false) }
    val itemsById = remember(result) {
        HashMap<String, GridMediaItem>().apply {
            for (group in result.groups) for (item in group.items) put(item.mediaId, item)
        }
    }
    val chosen = remember(itemsById, selected) {
        if (selected.isEmpty()) emptyList() else selected.mapNotNull(itemsById::get)
    }
    val summary = remember(chosen) { SelectionSummary.from(chosen, selected) }
    val grouped = category == CleanerCategory.EXACT_DUPLICATES || category == CleanerCategory.SIMILAR ||
        category == CleanerCategory.OLD_SCREENSHOTS
    val selectionState = remember { CleanerSelectionState(selected) }
    SideEffect { selectionState.selected = selected }
    Column(Modifier.fillMaxSize()) {
        if (result.count == 0) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(KliszaSpacing.screen), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.cleaner_empty), style = MaterialTheme.typography.bodyLarge)
            }
        } else key(category) {
            if (grouped) Box(Modifier.weight(1f).fillMaxWidth()) {
                val resultsScroll = rememberLazyListState()
                LazyColumn(Modifier.fillMaxSize().testTag("cleaner_results"), state = resultsScroll,
                    flingBehavior = rememberKliszaFlingBehavior(),
                    contentPadding = PaddingValues(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(result.groups, key = { it.items.first().mediaId }) { group ->
                        CleanerGroupCard(group, category, selectionState, loadThumbnail, select, open, ignore, reveal)
                    }
                }
                KliszaVerticalScrollbar(resultsScroll)
            } else Box(Modifier.weight(1f).testTag("cleaner_results")) {
                val groups = remember(result) { result.groups.associateBy { it.items.single().mediaId } }
                val items = remember(result) { result.groups.map { it.items.single() } }
                val peek = pl.nightbosman.klisza.albums.LocalThumbnailPeek.current
                MediaGrid(items, active, loadThumbnail, {}, density = settings.gridDensity, onDensityChange = onDensity,
                    sparseBadges = settings.sparseBadges, selected = selected, onSelection = select,
                    onOpen = { item, _ -> open(item, groups.getValue(item.mediaId)) },
                    peekThumbnail = peek, peekBestThumbnail = peek)
            }
            HorizontalDivider()
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen),
                horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                KliszaTextButton({ select(selected + result.suggested.map { it.mediaId }) }, Modifier.testTag("cleaner_select_suggested")) {
                    Text(stringResource(R.string.cleaner_select_suggested))
                }
                if (!grouped && chosen.size == 1) KliszaTextButton({ reveal(chosen.single().mediaId) }) {
                    Text(stringResource(R.string.show_in_grid))
                }
                if (!grouped && chosen.isNotEmpty()) KliszaTextButton({ ignore(chosen.mapTo(linkedSetOf()) { it.mediaId }) }) {
                    Text(stringResource(R.string.cleaner_ignore))
                }
                if (move != null && summary.count > 0) KliszaButton({ if (allFiles) confirming = true else onGrantFiles() },
                    Modifier.testTag("cleaner_move")) {
                    Text(stringResource(R.string.cleaner_delete_selected, PolishFormats.number().format(summary.count)))
                }
            }
        }
    }
    KliszaModalSlot(confirming && summary.count > 0 && move != null) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { confirming = false }, onExited = onExited,
            shape = KliszaShapes.dialog, title = { Text(stringResource(R.string.cleaner_move_title)) },
            text = { Text(stringResource(R.string.cleaner_move_message, PolishFormats.number().format(summary.count),
                PolishFormats.bytes(summary.sizeBytes))) },
            confirmButton = {
                KliszaDestructiveButton({
                    confirming = false
                    move?.invoke(chosen.mapTo(linkedSetOf()) { it.mediaId })
                }, Modifier.testTag("cleaner_confirm_move")) { Text(stringResource(R.string.trash_action)) }
            },
            dismissButton = { KliszaTextButton({ confirming = false }) { Text(stringResource(R.string.claim_folders_cancel)) } })
    }
    LaunchedEffect(summary.count) { if (summary.count == 0) confirming = false }
}

@Stable
private class CleanerSelectionState(selected: Set<String>) {
    var selected by mutableStateOf(selected)
}

@Composable
private fun CleanerGroupCard(group: CleanerGroup, category: CleanerCategory, selectionState: CleanerSelectionState,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, select: (Set<String>) -> Unit,
    open: (GridMediaItem, CleanerGroup) -> Unit, ignore: (Set<String>) -> Unit, reveal: (String) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = CleanerCardColor) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("cleaner_group"),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (category == CleanerCategory.OLD_SCREENSHOTS)
                Text(group.source ?: stringResource(R.string.cleaner_unknown_source),
                    Modifier.padding(horizontal = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                flingBehavior = rememberKliszaFlingBehavior()) {
                items(group.items, key = { it.mediaId }) { item ->
                    CleanerTile(item, group, selectionState, loadThumbnail, select, open, ignore, reveal, Modifier.width(144.dp))
                }
            }
            KliszaTextButton({ ignore(group.items.mapTo(linkedSetOf()) { it.mediaId }) },
                Modifier.padding(horizontal = 4.dp).testTag("cleaner_ignore_group")) {
                Text(stringResource(R.string.cleaner_ignore_group))
            }
        }
    }
}

@Composable
private fun CleanerTile(item: GridMediaItem, group: CleanerGroup, selectionState: CleanerSelectionState,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, select: (Set<String>) -> Unit,
    open: (GridMediaItem, CleanerGroup) -> Unit, ignore: (Set<String>) -> Unit, reveal: (String) -> Unit,
    modifier: Modifier = Modifier) {
    val id = item.mediaId
    val checked by remember(selectionState, id) { derivedStateOf { id in selectionState.selected } }
    val photoLabel = stringResource(R.string.cleaner_open_item, item.displayName)
    val selectLabel = stringResource(R.string.cleaner_select_item, item.displayName)
    val haptics = rememberKliszaHaptics()
    val toggle = {
        val current = selectionState.selected
        select(if (id in current) current - id else current + id)
        haptics.play(if (current.isEmpty()) KliszaHaptic.SELECTION_START else KliszaHaptic.SELECTION_TICK)
    }
    var menu by remember { mutableStateOf(false) }
    val tileEdgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 144.dp.roundToPx() }
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(KliszaSpacing.unit)) {
            CoverImage(item, Modifier.fillMaxWidth().aspectRatio(1f)
                .combinedClickable(role = Role.Button, onLongClickLabel = selectLabel, onLongClick = toggle) { open(item, group) }
                .semantics { contentDescription = photoLabel }.testTag("cleaner_open_" + id),
                MaterialTheme.shapes.medium, item.cleanerIcon, loadThumbnail, knownEdgePx = tileEdgePx) {
                if (id == group.keeper?.mediaId) Surface(Modifier.align(Alignment.TopStart).padding(4.dp),
                    shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
                    Text(stringResource(R.string.cleaner_keep), Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(item.displayName, Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(PolishFormats.bytes(item.sizeBytes.coerceAtLeast(0)), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(KliszaSpacing.touchTarget).toggleable(checked, role = Role.Checkbox) {
                    toggle()
                }.semantics { contentDescription = selectLabel }.testTag("cleaner_select_" + id),
                    contentAlignment = Alignment.Center) { Checkbox(checked, onCheckedChange = null) }
                Box {
                    IconButton({ menu = true }, Modifier.size(KliszaSpacing.touchTarget).testTag("cleaner_options_" + id)) {
                        Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.cleaner_item_options, item.displayName))
                    }
                    if (menu) KliszaDropdownMenu(menu, { menu = false }) {
                        KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.show_in_grid), KliszaIcons.Grid3x3) { reveal(id) },
                            { menu = false })
                        KliszaMenuItem(KliszaMenuEntry(stringResource(R.string.cleaner_ignore), KliszaIcons.Ban) { ignore(setOf(id)) },
                            { menu = false })
                    }
                }
            }
        }
    }
}

private val GridMediaItem.cleanerIcon get() =
    if (mediaType == MediaType.VIDEO) KliszaIcons.Clapperboard else KliszaIcons.Image
