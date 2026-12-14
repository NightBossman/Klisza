package pl.nightbosman.klisza

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.albums.AlbumsDisplayDialog
import pl.nightbosman.klisza.albums.albumColumnsLabel
import pl.nightbosman.klisza.cleaner.CleanerSettings
import pl.nightbosman.klisza.cleaner.CleanerThreshold
import pl.nightbosman.klisza.ciemnia.TransferNotificationSettings
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*

@Composable
internal fun SettingsScreen(settings: AppSettings, saving: Boolean, writeFailed: Boolean,
    onBack: () -> Unit, onTheme: (ThemeMode) -> Unit, onDynamicColors: (Boolean) -> Unit,
    onClaimFolders: () -> Unit, onReviewAccess: () -> Unit, dynamicColorsAvailable: Boolean = wallpaperColorsAvailable(),
    onGridDensity: (GridDensity) -> Unit = {}, onSparseBadges: (Boolean) -> Unit = {},
    onSort: (MediaSort) -> Unit = {}, onViewerChrome: (ViewerChrome) -> Unit = {},
    onAlbumsDisplay: (Int, Boolean, AlbumSort) -> Unit = { _, _, _ -> },
    onAddToAlbumAction: (AddToAlbumAction) -> Unit = {},
    onSmallImageFilter: (Boolean) -> Unit = {}, onSmallImageThreshold: (Int) -> Unit = {},
    onShowHidden: (Boolean) -> Unit = {}, onHiddenFolders: (() -> Unit)? = null,
    onTrashRetention: (suspend (Int?, Int) -> Int)? = null,
    onDeleteWarningLevel: (DeleteWarningLevel) -> Unit = {},
    onIncludeHiddenInStats: (Boolean) -> Unit = {}, onCleanerThreshold: ((CleanerThreshold, Int) -> Unit)? = null,
    onClearCleanerIgnores: (suspend () -> Unit)? = null, ciemniaSettings: @Composable () -> Unit = {}) {
    var themePicker by rememberSaveable { mutableStateOf(false) }
    var densityPicker by rememberSaveable { mutableStateOf(false) }
    var viewerPicker by rememberSaveable { mutableStateOf(false) }
    var sortPicker by rememberSaveable { mutableStateOf(false) }
    var albumsPicker by rememberSaveable { mutableStateOf(false) }
    var addToAlbumPicker by rememberSaveable { mutableStateOf(false) }
    var smallImagePicker by rememberSaveable { mutableStateOf(false) }
    var deleteWarningPicker by rememberSaveable { mutableStateOf(false) }
    val fling = rememberKliszaFlingBehavior()
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll, flingBehavior = fling)
            .padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
        BackTitle(stringResource(R.string.settings_title), onBack)
        Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleSmall)
        KliszaTextButton({ themePicker = true }, enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(themeLabel(settings.themeMode)), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaTextButton({ densityPicker = true }, enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.settings_grid_density), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(densityLabel(settings.gridDensity)), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaTextButton({ sortPicker = true }, enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.settings_default_sort), style = MaterialTheme.typography.bodyLarge)
                Text(sortSummary(MediaSort(settings.sortField, settings.sortDirection)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaTextButton({ albumsPicker = true }, enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.albums_display), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(if (settings.albumList) R.string.albums_list else albumColumnsLabel(settings.albumColumns)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaTextButton({ viewerPicker = true }, enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.settings_viewer_chrome), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(viewerChromeLabel(settings.viewerChrome)), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
            .toggleable(settings.sparseBadges, enabled = !saving, role = Role.Switch, onValueChange = onSparseBadges),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_sparse_badges), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.settings_sparse_badges_description), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(16.dp))
            Switch(checked = settings.sparseBadges, onCheckedChange = null, enabled = !saving)
        }
        if (dynamicColorsAvailable) Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
            .toggleable(settings.dynamicColors, enabled = !saving, role = Role.Switch, onValueChange = onDynamicColors),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings_dynamic_colors), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.width(16.dp))
            Switch(checked = settings.dynamicColors, onCheckedChange = null, enabled = !saving)
        }
        if (writeFailed) Text(stringResource(R.string.onboarding_write_failed), color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(stringResource(R.string.settings_visibility), style = MaterialTheme.typography.titleSmall)
        VisibilitySwitch(settings.showHidden, saving, R.string.settings_show_hidden, onShowHidden)
        VisibilitySwitch(settings.includeHiddenInStats, saving, R.string.settings_stats_include_hidden, onIncludeHiddenInStats)
        if (onHiddenFolders != null) KliszaTextButton(onHiddenFolders) { Text(stringResource(R.string.hidden_folders)) }
        KliszaTextButton(onClaimFolders) { Text(stringResource(R.string.claim_folders_title)) }
        VisibilitySwitch(settings.smallImageFilter, saving, R.string.settings_small_image_filter, onSmallImageFilter)
        if (settings.smallImageFilter) KliszaTextButton({ smallImagePicker = true }, enabled = !saving) {
            Text(stringResource(R.string.settings_small_image_threshold_value,
                PolishFormats.number().format(settings.smallImageThresholdPx)))
        }
        Text(stringResource(R.string.settings_files), style = MaterialTheme.typography.titleSmall)
        if (onTrashRetention != null) TrashRetentionSetting(settings.trashRetention, !saving, onTrashRetention)
        KliszaTextButton({ deleteWarningPicker = true }, Modifier.testTag("settings_delete_warning"), enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.settings_delete_warning), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(deleteWarningLabel(settings.deleteWarningLevel)), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        KliszaTextButton({ addToAlbumPicker = true }, Modifier.testTag("settings_add_album_action"), enabled = !saving) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(stringResource(R.string.settings_add_album_action), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(addToAlbumActionLabel(settings.addToAlbumAction)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onCleanerThreshold != null) CleanerSettings(settings, saving, onCleanerThreshold, onClearCleanerIgnores)
        ciemniaSettings()
        if (onTrashRetention != null) {
            Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.titleSmall)
            TransferNotificationSettings()
            TrashNotificationSettingsButton()
        }
        Text(stringResource(R.string.settings_system), style = MaterialTheme.typography.titleSmall)
        KliszaTextButton(onReviewAccess) { Text(stringResource(R.string.settings_check_access)) }
        }
        KliszaVerticalScrollbar(scroll)
    }
    KliszaModalSlot(sortPicker) { visible, onExited ->
        MediaSortDialog(MediaSort(settings.sortField, settings.sortDirection),
            { sortPicker = false }, { onSort(it); sortPicker = false }, visible, onExited)
    }
    KliszaModalSlot(deleteWarningPicker) { visible, onExited ->
        SettingChoiceDialog(R.string.settings_delete_warning, DeleteWarningLevel.entries,
            settings.deleteWarningLevel, saving, ::deleteWarningLabel, { deleteWarningPicker = false },
            detail = R.string.settings_delete_warning_detail, visible = visible, onExited = onExited) {
            onDeleteWarningLevel(it)
            deleteWarningPicker = false
        }
    }
    KliszaModalSlot(smallImagePicker) { visible, onExited ->
        SmallImageThresholdDialog(settings.smallImageThresholdPx, saving, { smallImagePicker = false }, visible, onExited) {
            smallImagePicker = false
            onSmallImageThreshold(it)
        }
    }
    KliszaModalSlot(albumsPicker) { visible, onExited ->
        AlbumsDisplayDialog(settings, { albumsPicker = false }, visible, onExited) { columns, list, sort ->
            albumsPicker = false
            onAlbumsDisplay(columns, list, sort)
        }
    }
    KliszaModalSlot(addToAlbumPicker) { visible, onExited ->
        SettingChoiceDialog(R.string.settings_add_album_action, AddToAlbumAction.entries,
            settings.addToAlbumAction, saving, ::addToAlbumActionLabel, { addToAlbumPicker = false },
            visible = visible, onExited = onExited) {
            onAddToAlbumAction(it)
            addToAlbumPicker = false
        }
    }
    KliszaModalSlot(viewerPicker) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { viewerPicker = false }, shape = KliszaShapes.dialog,
            onExited = onExited, title = { Text(stringResource(R.string.settings_viewer_chrome)) }, text = {
                Column(Modifier.selectableGroup().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())) {
                    ViewerChrome.entries.forEach { chrome ->
                        val selected = chrome == settings.viewerChrome
                        Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                            .selectable(selected, enabled = !saving, role = Role.RadioButton,
                                onClick = { onViewerChrome(chrome); viewerPicker = false }).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected, onClick = null, enabled = !saving)
                            Spacer(Modifier.width(16.dp))
                            Text(stringResource(viewerChromeLabel(chrome)), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }, confirmButton = {
                KliszaTextButton({ viewerPicker = false }) { Text(stringResource(R.string.claim_folders_cancel)) }
            })
    }
    KliszaModalSlot(themePicker) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { themePicker = false }, shape = KliszaShapes.dialog,
            onExited = onExited, title = { Text(stringResource(R.string.settings_theme)) }, text = {
                Column(Modifier.selectableGroup().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())) {
                    ThemeMode.entries.forEach { mode ->
                        Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                            .selectable(selected = mode == settings.themeMode, enabled = !saving, role = Role.RadioButton,
                                onClick = { onTheme(mode); themePicker = false }).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = mode == settings.themeMode, onClick = null, enabled = !saving)
                            Spacer(Modifier.width(16.dp))
                            Text(stringResource(themeLabel(mode)), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }, confirmButton = {
                KliszaTextButton({ themePicker = false }) { Text(stringResource(R.string.claim_folders_cancel)) }
            })
    }
    KliszaModalSlot(densityPicker) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { densityPicker = false }, shape = KliszaShapes.dialog,
            onExited = onExited, title = { Text(stringResource(R.string.settings_grid_density)) }, text = {
                Column(Modifier.selectableGroup().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())) {
                    GridDensity.entries.forEach { density ->
                        Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                            .selectable(selected = density == settings.gridDensity, enabled = !saving, role = Role.RadioButton,
                                onClick = { onGridDensity(density); densityPicker = false }).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = density == settings.gridDensity, onClick = null, enabled = !saving)
                            Spacer(Modifier.width(16.dp))
                            Text(stringResource(densityLabel(density)), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }, confirmButton = {
                KliszaTextButton({ densityPicker = false }) { Text(stringResource(R.string.claim_folders_cancel)) }
            })
    }
}

@Composable
internal fun VisibilitySwitch(checked: Boolean, saving: Boolean, label: Int, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
        .toggleable(checked, enabled = !saving, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(16.dp))
        Switch(checked, onCheckedChange = null, enabled = !saving)
    }
}

@Composable
private fun SmallImageThresholdDialog(current: Int, saving: Boolean, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onSave: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(current.toString()) }
    val pixels = input.toIntOrNull()?.takeIf { it > 0 }
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.settings_small_image_filter)) },
        text = {
            OutlinedTextField(input, { input = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.settings_small_image_threshold)) },
                supportingText = { Text(stringResource(R.string.settings_small_image_threshold_help)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = pixels == null)
        },
        confirmButton = {
            KliszaButton({ pixels?.let(onSave) }, enabled = pixels != null && !saving) {
                Text(stringResource(R.string.album_hide_save))
            }
        },
        dismissButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.claim_folders_cancel)) } })
}

@Composable
private fun <T> SettingChoiceDialog(title: Int, options: List<T>, current: T, saving: Boolean, label: (T) -> Int,
    onDismiss: () -> Unit, detail: Int? = null, visible: Boolean = true, onExited: () -> Unit = {},
    onAction: (T) -> Unit) {
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())) {
                if (detail != null) Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium)
                for (action in options) {
                    val selected = action == current
                    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
                        .selectable(selected, enabled = !saving, role = Role.RadioButton, onClick = { onAction(action) }),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected, onClick = null, enabled = !saving)
                        Spacer(Modifier.width(KliszaSpacing.screen))
                        Text(stringResource(label(action)), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.add_album_cancel)) } })
}

private fun addToAlbumActionLabel(action: AddToAlbumAction): Int = when (action) {
    AddToAlbumAction.ASK -> R.string.settings_add_album_ask
    AddToAlbumAction.MOVE -> R.string.settings_add_album_move
    AddToAlbumAction.COPY -> R.string.settings_add_album_copy
}

private fun deleteWarningLabel(level: DeleteWarningLevel): Int = when (level) {
    DeleteWarningLevel.OFF -> R.string.settings_delete_warning_off
    DeleteWarningLevel.ARCHIVED_ONLY -> R.string.settings_delete_warning_archived
    DeleteWarningLevel.ALL -> R.string.settings_delete_warning_all
}

private fun viewerChromeLabel(chrome: ViewerChrome): Int = when (chrome) {
    ViewerChrome.VISIBLE -> R.string.settings_viewer_chrome_visible
    ViewerChrome.HIDDEN -> R.string.settings_viewer_chrome_hidden
}

private fun densityLabel(density: GridDensity): Int = when (density) {
    GridDensity.COLS_4 -> R.string.grid_density_4
    GridDensity.COLS_8 -> R.string.grid_density_8
    GridDensity.COLS_12 -> R.string.grid_density_12
}

private fun themeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.SYSTEM -> R.string.settings_theme_system
}
