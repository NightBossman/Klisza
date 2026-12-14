package pl.nightbosman.klisza.albums

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.UserMutationBus
import pl.nightbosman.klisza.ciemnia.CiemniaViewModel
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.files.AlbumNames
import pl.nightbosman.klisza.core.files.RenameResult
import pl.nightbosman.klisza.core.files.RenameSubject
import pl.nightbosman.klisza.core.model.FileNameParts
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.folderNameError
import pl.nightbosman.klisza.core.model.visibleFolderName

internal data class AlbumRenameActions(val folder: (String) -> Unit, val file: (String) -> Unit)

@Composable
internal fun rememberAlbumRename(names: AlbumNames?, notice: SnackbarHostState,
    ciemnia: CiemniaViewModel? = null): AlbumRenameActions? {
    if (names == null) return null
    val scope = rememberCoroutineScope()
    val haptics = rememberKliszaHaptics()
    val unavailable = stringResource(R.string.rename_unavailable)
    val renamed = stringResource(R.string.rename_done)
    val queued = stringResource(R.string.rename_pc_queued)
    var subject by remember { mutableStateOf<RenameSubject?>(null) }
    var pcRename by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }

    fun open(load: suspend () -> RenameSubject?) {
        scope.launch {
            subject = load()
            if (subject == null) notice.showSnackbar(unavailable)
        }
    }

    KliszaDialogPresence(subject) { target, visible, onExited ->
        RenameDialog(names, target, { subject = null }, visible = visible, onExited = onExited) { newName ->
            subject = null
            haptics.play(KliszaHaptic.CONFIRM)
            if (target is RenameSubject.Folder && target.archiveToCiemnia) {
                ciemnia?.archiveRenameReceiver()?.let { pcRename = arrayListOf(it, target.albumId, newName) }
            }
            scope.launch { notice.showSnackbar(renamed) }
        }
    }
    KliszaDialogPresence(pcRename) { (receiver, albumId, name), visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { pcRename = null }, shape = KliszaShapes.dialog,
            onExited = onExited,
            title = { Text(stringResource(R.string.rename_pc_question)) },
            confirmButton = {
                KliszaButton({
                    pcRename = null
                    scope.launch {
                        val scheduled = try {
                            ciemnia?.renameAlbumOnPc(receiver, albumId, name) == true
                        } catch (_: IllegalStateException) {
                            false
                        }
                        notice.currentSnackbarData?.dismiss()
                        notice.showSnackbar(if (scheduled) queued else unavailable)
                    }
                }) { Text(stringResource(R.string.rename_pc_yes)) }
            },
            dismissButton = {
                KliszaTextButton({ pcRename = null }) { Text(stringResource(R.string.rename_pc_no)) }
            })
    }
    return AlbumRenameActions({ id -> open { names.folder(id) } }, { id -> open { names.file(id) } })
}

@Composable
private fun RenameDialog(names: AlbumNames, subject: RenameSubject, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onRenamed: (String) -> Unit) {
    val parts = (subject as? RenameSubject.File)?.let { FileNameParts.from(it.name) }
    var input by rememberSaveable { mutableStateOf(parts?.base ?: subject.name) }
    var validatedInput by remember { mutableStateOf<String?>(null) }
    var validation by remember { mutableStateOf<RenameResult?>(null) }
    var failure by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val candidate = parts?.renamed(input) ?: visibleFolderName(input)
    val invalid = if (parts == null) folderNameError(candidate) else parts.error(input)
    val remoteError = validation.takeIf { validatedInput == input }?.label(parts != null)
    val error = failure ?: invalid?.label(file = parts != null) ?: remoteError
    val cancel = { if (!saving) onDismiss() }

    LaunchedEffect(input) {
        if (invalid == null && candidate != subject.name) {
            val checked = input
            delay(280)
            validation = names.check(subject, checked)
            validatedInput = checked
        }
    }

    fun save(launchConsent: ((IntentSenderRequest) -> Unit)?) {
        saving = true
        scope.launch {
            val result = try { names.rename(subject, input) } finally { saving = false }
            when {
                result == RenameResult.Renamed -> {
                    UserMutationBus.mark()
                    onRenamed(candidate)
                }
                result is RenameResult.NeedsWriteAccess && launchConsent != null -> {
                    saving = true
                    try {
                        launchConsent(IntentSenderRequest.Builder(result.request).build())
                    } catch (_: IllegalStateException) {
                        saving = false
                        failure = R.string.rename_write_denied
                    }
                }
                else -> failure = result.label(parts != null)
            }
        }
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) save(null) else {
            saving = false
            failure = R.string.rename_write_denied
        }
    }
    KliszaAlertDialog(visible = visible, onDismissRequest = cancel, shape = KliszaShapes.dialog,
        modifier = Modifier.testTag("rename_dialog"), onExited = onExited,
        title = { Text(stringResource(if (parts == null) R.string.rename_album_title else R.string.rename_file_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
                verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                OutlinedTextField(input, {
                    input = it
                    validatedInput = null
                    failure = null
                }, Modifier.fillMaxWidth().testTag("rename_input"), enabled = !saving, singleLine = true,
                    label = { Text(stringResource(if (parts == null) R.string.new_album_name else R.string.rename_file_name)) },
                    isError = error != null, supportingText = {
                        when {
                            error != null -> Text(stringResource(error))
                            input.startsWith('.') -> Text(stringResource(
                                if (parts == null) R.string.new_album_dot_name else R.string.rename_file_dot, candidate))
                        }
                    })
                if (parts != null && parts.extension.isNotEmpty()) {
                    Text(stringResource(R.string.rename_file_extension, parts.extension))
                }
                if (subject is RenameSubject.File && subject.folderClass == FolderClass.APP) {
                    Text(stringResource(R.string.rename_app_file_warning))
                }
            }
        },
        confirmButton = {
            KliszaButton({ save { consent.launch(it) } }, enabled = !saving && candidate != subject.name &&
                invalid == null && remoteError == null) { Text(stringResource(R.string.rename_action)) }
        },
        dismissButton = { KliszaTextButton(cancel, enabled = !saving) { Text(stringResource(R.string.add_album_cancel)) } })
}

private fun RenameResult.label(file: Boolean): Int = when (this) {
    RenameResult.Renamed -> R.string.rename_done
    RenameResult.NameTaken -> if (file) R.string.rename_file_taken else R.string.new_album_name_taken
    RenameResult.NeedsAllFiles -> R.string.rename_requires_all_files
    RenameResult.Unavailable -> R.string.rename_unavailable
    is RenameResult.NeedsWriteAccess -> R.string.rename_write_denied
}
