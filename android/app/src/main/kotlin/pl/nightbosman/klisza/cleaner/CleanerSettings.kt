package pl.nightbosman.klisza.cleaner

import android.database.sqlite.SQLiteException
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaAlertDialog
import pl.nightbosman.klisza.core.designsystem.KliszaButton
import pl.nightbosman.klisza.core.designsystem.KliszaDialogPresence
import pl.nightbosman.klisza.core.designsystem.KliszaModalSlot
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.PolishFormats

internal enum class CleanerThreshold(val label: Int, val format: Int) {
    LARGE(R.string.cleaner_setting_large, R.string.cleaner_value_megabytes),
    UNOPENED(R.string.cleaner_setting_unopened, R.string.cleaner_value_days),
    SCREENSHOTS(R.string.cleaner_setting_screenshots, R.string.cleaner_value_days),
    TINY(R.string.cleaner_setting_tiny, R.string.cleaner_value_pixels);

    fun current(settings: AppSettings): Int = when (this) {
        LARGE -> (settings.cleanerLargeBytes / 1_000_000L).coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
        UNOPENED -> settings.cleanerUnopenedDays
        SCREENSHOTS -> settings.cleanerScreenshotDays
        TINY -> settings.cleanerTinyPx
    }

    fun apply(settings: AppSettings, value: Int): AppSettings = when (this) {
        LARGE -> settings.copy(cleanerLargeBytes = value * 1_000_000L)
        UNOPENED -> settings.copy(cleanerUnopenedDays = value)
        SCREENSHOTS -> settings.copy(cleanerScreenshotDays = value)
        TINY -> settings.copy(cleanerTinyPx = value)
    }
}

@Composable
internal fun CleanerSettings(settings: AppSettings, saving: Boolean, onThreshold: (CleanerThreshold, Int) -> Unit,
    onClear: (suspend () -> Unit)?) {
    var edited by rememberSaveable { mutableStateOf<CleanerThreshold?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var clearMessage by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    Text(stringResource(R.string.cleaner_title), style = MaterialTheme.typography.titleSmall)
    for (threshold in CleanerThreshold.entries) {
        KliszaTextButton({ edited = threshold }, Modifier.testTag("cleaner_setting_" + threshold.name), enabled = !saving) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(threshold.label), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(threshold.format, PolishFormats.number().format(threshold.current(settings))),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (onClear != null) KliszaTextButton({ confirming = true }, Modifier.testTag("cleaner_clear_ignored"), enabled = !clearing) {
        Text(stringResource(R.string.cleaner_clear_ignored))
    }
    clearMessage?.let {
        Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium)
    }
    KliszaDialogPresence(edited) { threshold, visible, onExited ->
        CleanerThresholdDialog(threshold, threshold.current(settings), saving, { edited = null },
            visible = visible, onExited = onExited) { value ->
            edited = null
            onThreshold(threshold, value)
        }
    }
    KliszaModalSlot(confirming && onClear != null) { visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { confirming = false }, onExited = onExited,
            shape = KliszaShapes.dialog,
            title = { Text(stringResource(R.string.cleaner_clear_ignored)) },
            text = { Text(stringResource(R.string.cleaner_clear_explanation)) },
            confirmButton = {
                KliszaButton({
                    confirming = false
                    clearing = true
                    scope.launch {
                        try {
                            onClear?.invoke()
                            clearMessage = R.string.cleaner_cleared
                        } catch (_: SQLiteException) {
                            clearMessage = R.string.cleaner_action_failed
                        } finally {
                            clearing = false
                        }
                    }
                }, Modifier.testTag("cleaner_confirm_clear")) { Text(stringResource(R.string.cleaner_clear_action)) }
            },
            dismissButton = { KliszaTextButton({ confirming = false }) { Text(stringResource(R.string.claim_folders_cancel)) } })
    }
}

@Composable
private fun CleanerThresholdDialog(threshold: CleanerThreshold, current: Int, saving: Boolean,
    dismiss: () -> Unit, visible: Boolean = true, onExited: () -> Unit = {}, save: (Int) -> Unit) {
    var input by rememberSaveable(threshold) { mutableStateOf(current.toString()) }
    val value = input.toIntOrNull()?.takeIf { it > 0 }
    KliszaAlertDialog(visible = visible, onDismissRequest = dismiss, shape = KliszaShapes.dialog,
        onExited = onExited, title = { Text(stringResource(threshold.label)) },
        text = {
            OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth().testTag("cleaner_threshold_input"), singleLine = true,
                label = { Text(stringResource(threshold.label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = value == null)
        },
        confirmButton = {
            KliszaButton({ value?.let(save) }, enabled = value != null && !saving) { Text(stringResource(R.string.album_hide_save)) }
        },
        dismissButton = { KliszaTextButton(dismiss) { Text(stringResource(R.string.claim_folders_cancel)) } })
}
