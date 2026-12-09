package pl.nightbosman.klisza.albums

import android.database.sqlite.SQLiteException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlin.math.ceil
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BackTitle
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.ciemnia.CiemniaViewModel
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.ArchiveMissing
import pl.nightbosman.klisza.core.data.EnqueueResult
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.ArchiveStep
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
internal fun ArchiveFlow(albumId: String, album: AlbumEntity?, gridLoading: Boolean, model: AlbumsViewModel,
    ciemnia: CiemniaViewModel, notice: SnackbarHostState, canFreeSpace: Boolean, onFreeSpace: () -> Unit,
    onTransferQueued: (() -> Unit)?, onCleaner: (() -> Unit)?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var confirmFreeSpace by rememberSaveable { mutableStateOf(false) }
    var readFailed by remember { mutableStateOf(false) }
    var writeFailed by remember { mutableStateOf(false) }
    val stepFlow = remember(model, albumId) {
        model.archiveStep(albumId).catch {
            if (it !is IOException) throw it
            readFailed = true
        }
    }
    val step by stepFlow.collectAsStateWithLifecycle(null)
    val goBack = { if (!saving) onBack() }
    BackHandler(enabled = LocalOverlayActive.current, onBack = goBack)

    fun advance(target: ArchiveStep, action: () -> Unit = {}) {
        if (saving) return
        saving = true
        writeFailed = false
        scope.launch {
            try {
                model.saveArchiveStep(albumId, target)
                action()
            } catch (_: IOException) {
                writeFailed = true
            } finally { saving = false }
        }
    }

    fun send() {
        if (saving) return
        saving = true
        writeFailed = false
        scope.launch {
            try {
                val result = ciemnia.enqueueMissingArchive(albumId)
                if (result is EnqueueResult.Added) onTransferQueued?.invoke()
                model.saveArchiveStep(albumId, ArchiveStep.FREE_SPACE)
            } catch (_: SQLiteException) {
                writeFailed = true
            } catch (_: IOException) {
                writeFailed = true
            } finally { saving = false }
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
            .padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
            BackTitle(stringResource(R.string.album_archive_flow), goBack, enabled = !saving,
                style = MaterialTheme.typography.headlineSmall)
            if (album != null) Text(albumTitle(album), style = MaterialTheme.typography.titleMedium)
            when {
                readFailed -> Text(stringResource(R.string.album_archive_read_failed), color = MaterialTheme.colorScheme.error)
                gridLoading || step == null -> CircularProgressIndicator()
                album?.archiveToCiemnia != true -> Text(stringResource(R.string.album_unavailable))
                else -> KliszaSectionTransition(step, Modifier.fillMaxWidth()) { activeStep ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
                        when (activeStep) {
                            ArchiveStep.CLEAN -> {
                                Text(stringResource(R.string.album_archive_clean), style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(R.string.album_archive_clean_help))
                                if (onCleaner != null) KliszaButton({ advance(ArchiveStep.SEND, onCleaner) },
                                    Modifier.fillMaxWidth(), enabled = !saving) { Text(stringResource(R.string.cleaner_album_action)) }
                                ArchiveSkip(saving) { advance(ArchiveStep.SEND) }
                            }
                            ArchiveStep.SEND -> {
                                val missingFlow = remember(model, albumId) {
                                    model.missingArchive(albumId).catch {
                                        if (it !is SQLiteException) throw it
                                        readFailed = true
                                    }
                                }
                                val missing by missingFlow.collectAsStateWithLifecycle(null)
                                Text(stringResource(R.string.album_archive_send_missing), style = MaterialTheme.typography.titleLarge)
                                missing?.let { ArchiveSendSummary(it, ciemnia.lastMeasuredThroughput()) }
                                KliszaButton(::send, Modifier.fillMaxWidth(), enabled = !saving && (missing?.count ?: 0) > 0) {
                                    Text(stringResource(R.string.album_archive_send_missing))
                                }
                                ArchiveSkip(saving) { advance(ArchiveStep.FREE_SPACE) }
                            }
                            ArchiveStep.FREE_SPACE -> {
                                Text(stringResource(R.string.album_archive_free_space), style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(R.string.album_archive_free_space_help))
                                KliszaButton({ confirmFreeSpace = true }, Modifier.fillMaxWidth(), enabled = !saving && canFreeSpace) {
                                    Text(stringResource(R.string.album_archive_send_and_free))
                                }
                                KliszaTextButton({ advance(ArchiveStep.CLEAN, onBack) }, Modifier.fillMaxWidth(), enabled = !saving) {
                                    Text(stringResource(if (canFreeSpace) R.string.album_archive_skip else R.string.album_archive_done))
                                }
                            }
                            null -> Unit
                        }
                    }
                }
            }
            if (writeFailed) Text(stringResource(R.string.album_archive_write_failed), color = MaterialTheme.colorScheme.error)
        }
        AlbumSnackbarHost(notice, Modifier.align(Alignment.BottomCenter))
    }

    KliszaAlertDialog(
        visible = confirmFreeSpace,
        onDismissRequest = { confirmFreeSpace = false },
        shape = KliszaShapes.dialog,
        title = { Text(stringResource(R.string.album_archive_send_and_free)) },
        text = { Text(stringResource(R.string.album_archive_free_space_help)) },
        confirmButton = {
            KliszaButton({
                confirmFreeSpace = false
                onFreeSpace()
            }, enabled = canFreeSpace) { Text(stringResource(R.string.delete_transfer_after_receipt)) }
        },
        dismissButton = {
            KliszaTextButton({ confirmFreeSpace = false }) { Text(stringResource(R.string.add_album_cancel)) }
        })
}

@Composable
private fun ArchiveSkip(saving: Boolean, onClick: () -> Unit) {
    KliszaTextButton(onClick, Modifier.fillMaxWidth(), enabled = !saving) { Text(stringResource(R.string.album_archive_skip)) }
}

@Composable
private fun ArchiveSendSummary(missing: ArchiveMissing, bytesPerSecond: Long?) {
    val count = PolishFormats.text(pluralStringResource(R.plurals.album_archive_element_count, missing.count,
        PolishFormats.number().format(missing.count)))
    val bytes = PolishFormats.bytes(missing.bytes)
    if (missing.count == 0) Text(stringResource(R.string.album_archive_empty))
    else if (bytesPerSecond == null) Text(stringResource(R.string.album_archive_send_summary_unknown, count, bytes))
    else {
        val seconds = ceil(missing.bytes.toDouble() / bytesPerSecond).toLong()
        val time = if (seconds < 60) PolishFormats.quantity(seconds, "s", 0)
            else PolishFormats.quantity(ceil(seconds / 60.0).toLong(), "min", 0)
        Text(stringResource(R.string.album_archive_send_summary, count, bytes, time))
    }
}
