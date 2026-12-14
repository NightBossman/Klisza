package pl.nightbosman.klisza.watermark

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaAlertDialog
import pl.nightbosman.klisza.core.designsystem.KliszaBottomSheet
import pl.nightbosman.klisza.core.designsystem.KliszaButton
import pl.nightbosman.klisza.core.designsystem.KliszaModalSlot
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.designsystem.rememberKliszaFlingBehavior
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.Watermark
import pl.nightbosman.klisza.core.model.WatermarkPreset

@Composable
internal fun WatermarkEditor(
    draft: Watermark, onEdit: (Watermark) -> Unit, preview: Preview, presets: List<WatermarkPreset>,
    presetsBusy: Boolean, presetsFailed: Boolean, skippedVideos: Int, photoCount: Int, progress: Int?,
    stopping: Boolean, onDismiss: () -> Unit, onSaveCopies: () -> Unit, onStop: () -> Unit,
    onSavePreset: (String) -> Unit, onSelectPreset: (WatermarkPreset) -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    var namingPreset by remember { mutableStateOf(false) }
    KliszaBottomSheet(
        visible = visible,
        onDismissRequest = if (progress == null) onDismiss else onStop,
        sheetGesturesEnabled = progress == null,
        onExited = onExited,
    ) {
        if (progress != null) {
            WatermarkProgress(progress, photoCount, stopping, onStop)
        } else BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen)) {
            val compact = maxHeight < 400.dp
            val previewHeight = (maxHeight * .32f).coerceIn(88.dp, 260.dp)
            val scroll = Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
            Column(Modifier.fillMaxWidth().then(if (compact) scroll else Modifier)
                .padding(bottom = KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                WatermarkTitle()
                val draftState = rememberUpdatedState(draft)
                val readDraft = remember { { draftState.value } }
                PresetRow(presets, draft, presetsBusy, presetsFailed, onSelectPreset) { namingPreset = true }
                WatermarkPreview(preview, readDraft, draft.mode, previewHeight, !presetsBusy, onEdit)
                Column(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.weight(1f).then(scroll)),
                    verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    if (skippedVideos > 0) {
                        Text(PolishFormats.text(pluralStringResource(R.plurals.watermark_skipped_videos,
                            skippedVideos, skippedVideos)), style = MaterialTheme.typography.bodyMedium)
                    }
                    WatermarkControls(draft, onEdit, !presetsBusy)
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(
                    KliszaSpacing.unit, androidx.compose.ui.Alignment.End)) {
                    KliszaTextButton(onDismiss) { Text(stringResource(R.string.claim_folders_cancel)) }
                    KliszaButton({
                        focus.clearFocus()
                        onSaveCopies()
                    }, enabled = !presetsBusy && preview.bitmap != null && draft.text.isNotBlank()) {
                        Text(stringResource(if (photoCount == 1) R.string.watermark_save_copy else R.string.watermark_save_copies))
                    }
                }
            }
        }
    }
    KliszaModalSlot(namingPreset) { dialogVisible, dialogExited ->
        PresetDialog(presets, { namingPreset = false }, dialogVisible, dialogExited) { name ->
            namingPreset = false
            onSavePreset(name)
        }
    }
}

@Composable
private fun WatermarkTitle() {
    Text(stringResource(R.string.watermark), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun PresetRow(presets: List<WatermarkPreset>, draft: Watermark, busy: Boolean, failed: Boolean,
    onSelect: (WatermarkPreset) -> Unit, onSave: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = presets.firstOrNull { it.watermark == draft }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = !busy && presets.isNotEmpty(),
                modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget)) {
                Text(selected?.name ?: stringResource(R.string.watermark_presets), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                presets.forEach { preset ->
                    DropdownMenuItem(text = { Text(preset.name) }, onClick = { expanded = false; onSelect(preset) })
                }
            }
        }
        KliszaTextButton(onSave, enabled = !busy && draft.text.isNotBlank()) {
            Text(stringResource(R.string.watermark_save_preset))
        }
    }
    if (failed) Text(stringResource(R.string.watermark_preset_failed), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun PresetDialog(presets: List<WatermarkPreset>, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val trimmed = name.trim()
    val replace = presets.any { it.name == trimmed }
    KliszaAlertDialog(visible = visible, onDismissRequest = onDismiss, shape = KliszaShapes.dialog, onExited = onExited,
        title = { Text(stringResource(R.string.watermark_save_preset)) },
        text = {
            OutlinedTextField(name, { name = it.take(WatermarkPreset.MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.watermark_preset_name)) }, singleLine = true,
                supportingText = if (replace) {
                    { Text(stringResource(R.string.watermark_preset_replace)) }
                } else null)
        },
        dismissButton = { KliszaTextButton(onDismiss) { Text(stringResource(R.string.claim_folders_cancel)) } },
        confirmButton = {
            KliszaButton({ onSave(trimmed) }, enabled = trimmed.isNotEmpty()) {
                Text(stringResource(R.string.watermark_save))
            }
        })
}

@Composable
private fun WatermarkProgress(completed: Int, total: Int, stopping: Boolean, onStop: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
        .padding(KliszaSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
        WatermarkTitle()
        Text(when {
            stopping -> stringResource(R.string.watermark_stopping)
            total == 1 -> stringResource(R.string.watermark_progress_single)
            else -> stringResource(R.string.watermark_progress, completed, total)
        },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        LinearProgressIndicator(progress = { completed.toFloat() / total }, modifier = Modifier.fillMaxWidth())
        KliszaTextButton(onStop, enabled = !stopping) { Text(stringResource(R.string.watermark_stop)) }
    }
}
