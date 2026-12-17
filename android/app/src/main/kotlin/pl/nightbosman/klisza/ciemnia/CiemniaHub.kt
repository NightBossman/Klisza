package pl.nightbosman.klisza.ciemnia

import android.Manifest
import android.graphics.Bitmap
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import pl.nightbosman.klisza.BackTitle
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.Ciemnia
import pl.nightbosman.klisza.core.designsystem.icons.Clock
import pl.nightbosman.klisza.core.designsystem.icons.EllipsisVertical
import pl.nightbosman.klisza.core.designsystem.icons.Info
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Package
import pl.nightbosman.klisza.core.designsystem.icons.ScanQrCode
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.transfer.ErrorCode

@Composable
internal fun CiemniaRoute(model: CiemniaViewModel?, onBack: () -> Unit,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onReveal: (String, String?, Boolean) -> Unit) {
    val state = model?.state?.collectAsStateWithLifecycle()?.value ?: CiemniaState()
    val context = LocalContext.current
    var scanning by rememberSaveable { mutableStateOf(false) }
    var showingDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showingLog by rememberSaveable { mutableStateOf(false) }
    var hubPage by rememberSaveable { mutableStateOf(HubPage.MAIN) }
    var cameraProblem by rememberSaveable { mutableStateOf<Int?>(null) }
    var networkPermissionPending by rememberSaveable { mutableStateOf(false) }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scanning = true else cameraProblem = R.string.ciemnia_camera_denied
    }
    val networkPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        networkPermissionPending = false
        model?.confirmPairing()
    }
    fun close() {
        if (scanning) scanning = false
        else if (showingDiagnostics) {
            showingDiagnostics = false
            model?.clearDiagnostics()
        } else if (showingLog) showingLog = false
        else if (hubPage != HubPage.MAIN) hubPage = HubPage.MAIN
        else {
            model?.dismissPairing()
            onBack()
        }
    }
    DisposableEffect(model) {
        model?.openHub()
        onDispose { model?.closeHub() }
    }
    LaunchedEffect(state.step) { if (state.step is PairingStep.Confirm) scanning = false }
    BackHandler(enabled = LocalOverlayActive.current, onBack = ::close)
    val subPage = when {
        scanning -> 1
        showingDiagnostics && model != null -> 2
        showingLog && model != null -> 3
        hubPage == HubPage.QUEUE && model != null -> 4
        hubPage == HubPage.HISTORY && model != null -> 5
        else -> 0
    }
    val onScan = {
        cameraProblem = null
        if (context.hasPermission(Manifest.permission.CAMERA)) scanning = true
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }.takeIf { model != null }
    KliszaSectionTransition(subPage, Modifier.fillMaxSize()) { page ->
        when (page) {
            1 -> PairingPage(R.string.ciemnia_scan, ::close) {
                Text(stringResource(R.string.ciemnia_scan_hint))
                PairingCamera(Modifier.fillMaxWidth().height(300.dp).clip(KliszaShapes.card)
                    .background(Color.Black).semantics { hideFromAccessibility() }, onCode = {
                        scanning = false
                        model?.offerPairing(it)
                    }, onUnavailable = {
                        scanning = false
                        cameraProblem = R.string.ciemnia_camera_unavailable
                    })
            }
            2 -> if (model != null) {
                val diagnostics by model.diagnostics.collectAsStateWithLifecycle()
                LaunchedEffect(model, state.device?.deviceId) {
                    if (!diagnostics.running && diagnostics.checks.isEmpty()) model.runDiagnostics()
                }
                PairingPage(R.string.ciemnia_diagnostics_title, ::close) {
                    CiemniaDiagnostics(diagnostics, model::runDiagnostics, model::measureThroughput)
                }
            }
            3 -> if (model != null) {
                val entries by model.eventLog.collectAsStateWithLifecycle(emptyList())
                CiemniaEventLog(entries, state.eventLogFailed, ::close)
            }
            else -> CiemniaHub(when (page) {
                4 -> HubPage.QUEUE
                5 -> HubPage.HISTORY
                else -> HubPage.MAIN
            }, state, model, cameraProblem, ::close, onScan = onScan, onPermissions = { context.openAppSettings() },
                loadThumbnail = loadThumbnail, onReveal = onReveal, onDiagnose = { showingDiagnostics = true },
                onShowLog = { showingLog = true }, onShowPage = { hubPage = it })
        }
    }
    val target = state.step as? PairingStep.Confirm
    KliszaDialogPresence(target) { confirmTarget, visible, onExited ->
        val canConfirm = !networkPermissionPending && !state.loading
        KliszaAlertDialog(visible = visible, onDismissRequest = { model?.dismissPairing() }, shape = KliszaShapes.dialog,
            onExited = onExited,
            title = { Text(stringResource(R.string.ciemnia_pair)) },
            text = {
                val device = state.device
                Text(if (device == null) stringResource(R.string.ciemnia_pair_confirm, confirmTarget.name)
                    else stringResource(R.string.ciemnia_replace_confirm, device.name, confirmTarget.name))
            },
            confirmButton = { KliszaTextButton({
                if (Build.VERSION.SDK_INT >= 37 && !context.hasPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)) {
                    networkPermissionPending = true
                    networkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                } else model?.confirmPairing()
            }, enabled = canConfirm) { Text(stringResource(R.string.ciemnia_pair)) } },
            dismissButton = { KliszaTextButton({ model?.dismissPairing() }) { Text(stringResource(R.string.add_album_cancel)) } })
    }
}

@Composable
private fun CiemniaHub(page: HubPage, state: CiemniaState, model: CiemniaViewModel?, cameraProblem: Int?, onBack: () -> Unit,
    onScan: (() -> Unit)?, onPermissions: () -> Unit, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
    onReveal: (String, String?, Boolean) -> Unit, onDiagnose: () -> Unit, onShowLog: () -> Unit,
    onShowPage: (HubPage) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var cancelBatch by rememberSaveable { mutableStateOf<String?>(null) }
    var disconnecting by rememberSaveable { mutableStateOf(false) }
    val batches = model?.batches?.collectAsStateWithLifecycle(emptyList())?.value.orEmpty().filter { it.itemCount > 0 }
    val errors = model?.transferErrors?.collectAsStateWithLifecycle(emptyList())?.value.orEmpty()
    val entries = key(expanded) {
        remember(model, expanded) { expanded?.let { model?.batchEntries(it) } }
            ?.collectAsStateWithLifecycle(emptyList())?.value.orEmpty()
    }
    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(KliszaSpacing.screen),
            flingBehavior = rememberKliszaFlingBehavior(),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
            item("title") {
                when (page) {
                    HubPage.MAIN -> Row(verticalAlignment = Alignment.CenterVertically) {
                        BackTitle(stringResource(R.string.ciemnia_hub_title), onBack, Modifier.weight(1f))
                        if (model != null) HubMenu(enabled = !state.loading, scanEnabled = !state.saving, onScan = onScan,
                            onQueue = { onShowPage(HubPage.QUEUE) }, onHistory = { onShowPage(HubPage.HISTORY) },
                            onLog = onShowLog)
                    }
                    HubPage.QUEUE -> BackTitle(stringResource(R.string.ciemnia_hub_queue), onBack)
                    HubPage.HISTORY -> BackTitle(stringResource(R.string.ciemnia_hub_history), onBack)
                }
            }
            if (page == HubPage.MAIN) item("connection") {
                HubConnection(state, cameraProblem, onScan, onPermissions, onDiagnose,
                    onDisconnect = model?.let { { disconnecting = true } })
            }
            if (model != null && (page != HubPage.MAIN || state.device != null || batches.isNotEmpty())) {
                ciemniaBatches(page, batches, state, model, expanded, entries, { expanded = it }, { cancelBatch = it },
                    loadThumbnail, onReveal) {
                    ciemniaErrors(state, model, batches, errors, loadThumbnail)
                }
            }
        }
        KliszaVerticalScrollbar(list)
    }
    KliszaDialogPresence(cancelBatch) { batchId, visible, onExited ->
        KliszaAlertDialog(visible = visible, onDismissRequest = { cancelBatch = null }, shape = KliszaShapes.dialog,
            onExited = onExited,
            title = { Text(stringResource(R.string.ciemnia_hub_cancel_batch)) },
            text = { Text(stringResource(R.string.ciemnia_hub_cancel_detail)) },
            confirmButton = { KliszaDestructiveButton({
                cancelBatch = null
                model?.transferAction(HubTransferAction.CANCEL, batchId)
            }) { Text(stringResource(R.string.ciemnia_hub_cancel_batch)) } },
            dismissButton = { KliszaTextButton({ cancelBatch = null }) { Text(stringResource(R.string.ciemnia_hub_keep_batch)) } })
    }
    KliszaAlertDialog(visible = disconnecting && state.device != null, onDismissRequest = { disconnecting = false },
        shape = KliszaShapes.dialog,
        title = { Text(stringResource(R.string.ciemnia_disconnect)) },
        text = { Text(stringResource(R.string.ciemnia_disconnect_confirm)) },
        confirmButton = { KliszaDestructiveButton({
            disconnecting = false
            model?.forget()
        }, Modifier.testTag("ciemnia_disconnect_confirm")) { Text(stringResource(R.string.ciemnia_disconnect)) } },
        dismissButton = { KliszaTextButton({ disconnecting = false }) { Text(stringResource(R.string.add_album_cancel)) } })
}

@Composable
private fun HubConnection(state: CiemniaState, cameraProblem: Int?, onScan: (() -> Unit)?, onPermissions: () -> Unit,
    onDiagnose: () -> Unit, onDisconnect: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
        val device = state.device
        if (state.loading) KliszaLoadingIndicator(Modifier.size(32.dp))
        else if (device == null) {
            Text(stringResource(R.string.ciemnia_welcome), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.ciemnia_unpaired_description))
            Text(stringResource(R.string.ciemnia_pair_instructions))
        } else {
            DarkroomStatusCard(device.name, state.connection, state.transferring, onDiagnose,
                onDisconnect, disconnectEnabled = !state.saving)
        }
        when (val step = state.step) {
            PairingStep.Connecting -> PairingProgress(R.string.ciemnia_connecting)
            PairingStep.Verifying -> PairingProgress(R.string.ciemnia_verifying)
            PairingStep.Success -> if (device != null) Text(stringResource(R.string.ciemnia_paired, device.name),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            PairingStep.InvalidCode -> PairingMessage(R.string.ciemnia_invalid_code)
            is PairingStep.Failure -> PairingMessage(step.code.pairingMessage())
            else -> Unit
        }
        if (state.storageFailed) PairingMessage(R.string.ciemnia_storage_failed)
        if (cameraProblem != null) PairingMessage(cameraProblem)
        // Paired, the code lives in the menu; unpaired, it is the only next step, so it stays in view.
        if (onScan != null && !state.loading && device == null) {
            KliszaButton(onScan, enabled = !state.saving) { Text(stringResource(R.string.ciemnia_scan)) }
        }
        if (cameraProblem == R.string.ciemnia_camera_denied ||
            (state.step as? PairingStep.Failure)?.code == ErrorCode.A3 || state.connectionError == ErrorCode.A3
        ) KliszaTextButton(onPermissions) { Text(stringResource(R.string.ciemnia_permissions)) }
    }
}

@Composable
private fun HubMenu(enabled: Boolean, scanEnabled: Boolean, onScan: (() -> Unit)?, onQueue: () -> Unit,
    onHistory: () -> Unit, onLog: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }, Modifier.size(KliszaSpacing.touchTarget).testTag("ciemnia_menu"), enabled = enabled) {
            Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.gallery_menu), Modifier.size(KliszaIconSizes.action))
        }
        KliszaDropdownMenu(expanded, { expanded = false }) {
            KliszaSortedMenuItems(listOf(
                KliszaMenuEntry(stringResource(R.string.ciemnia_hub_queue), KliszaIcons.Clock, tag = "ciemnia_menu_queue",
                    onClick = onQueue),
                KliszaMenuEntry(stringResource(R.string.ciemnia_scan), KliszaIcons.ScanQrCode,
                    enabled = scanEnabled && onScan != null, tag = "ciemnia_menu_scan") { onScan?.invoke() },
                KliszaMenuEntry(stringResource(R.string.ciemnia_hub_history_all), KliszaIcons.Package,
                    tag = "ciemnia_menu_history", onClick = onHistory),
                KliszaMenuEntry(stringResource(R.string.ciemnia_event_log), KliszaIcons.Info, tag = "ciemnia_menu_log",
                    onClick = onLog),
            ), close = { expanded = false })
        }
    }
}

@Composable
private fun PairingPage(title: Int, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.fillMaxSize()
            .verticalScroll(scroll, flingBehavior = rememberKliszaFlingBehavior())
            .padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
            BackTitle(stringResource(title), onBack)
            content()
        }
        KliszaVerticalScrollbar(scroll)
    }
}

@Composable
private fun PairingProgress(label: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
        KliszaLoadingIndicator(Modifier.size(32.dp))
        Text(stringResource(label), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
internal fun PairingMessage(message: Int) {
    Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun CiemniaStatusIcon(indicatorFlow: StateFlow<CiemniaIndicator>?, fallback: CiemniaIndicator, onClick: () -> Unit) {
    val indicator = indicatorFlow?.collectAsStateWithLifecycle()?.value ?: fallback
    CiemniaStatusIcon(indicator, onClick)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CiemniaStatusIcon(indicator: CiemniaIndicator, onClick: () -> Unit) {
    val label = stringResource(indicator.status.label())
    val newLabel = stringResource(R.string.ciemnia_status_new)
    val colors = MaterialTheme.colorScheme
    val tint = colors.onSurfaceVariant
    val dot = when (indicator.status) {
        CiemniaStatus.CONNECTED -> KliszaSpecialColors.connected(colors.surface.luminance() < 0.5f)
        CiemniaStatus.ERROR -> colors.error
        else -> tint.takeIf { indicator.showNew }
    }
    IconButton(onClick, Modifier.size(KliszaSpacing.touchTarget).testTag("ciemnia_status").semantics {
        if (indicator.showNew) stateDescription = newLabel
    }) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Icon(KliszaIcons.Ciemnia, label, Modifier.size(KliszaIconSizes.action), tint = tint)
            // The ring in the bar colour keeps the dot readable where it covers the glyph's corner.
            if (dot != null) Box(Modifier.align(Alignment.TopStart).offset(x = 18.dp, y = 2.dp).size(12.dp)
                .background(colors.surface, CircleShape).padding(2.dp).background(dot, CircleShape))
            if (indicator.status == CiemniaStatus.TRANSFERRING) {
                val progress = { indicator.progress ?: 0f }
                if (LocalKliszaAnimationsEnabled.current) CircularWavyProgressIndicator(progress,
                    Modifier.fillMaxSize(), color = colors.primary)
                else CircularProgressIndicator(progress, Modifier.fillMaxSize(), strokeWidth = 2.dp, color = colors.primary)
            }
        }
    }
}

private fun CiemniaStatus.label(): Int = when (this) {
    CiemniaStatus.UNPAIRED -> R.string.ciemnia_unpaired_status
    CiemniaStatus.UNREACHABLE -> R.string.ciemnia_unreachable_status
    CiemniaStatus.CONNECTED -> R.string.ciemnia_connected_status
    CiemniaStatus.TRANSFERRING -> R.string.ciemnia_transferring_status
    CiemniaStatus.ERROR -> R.string.ciemnia_error_status
}

private fun ErrorCode.pairingMessage(): Int = when (this) {
    ErrorCode.N1 -> R.string.ciemnia_error_n1
    ErrorCode.N2 -> R.string.ciemnia_error_n2
    ErrorCode.N3 -> R.string.ciemnia_error_n3
    ErrorCode.N4 -> R.string.ciemnia_error_n4
    ErrorCode.N5 -> R.string.ciemnia_error_n5
    ErrorCode.S1 -> R.string.ciemnia_error_s1
    ErrorCode.S2 -> R.string.ciemnia_error_s2
    ErrorCode.S3 -> R.string.ciemnia_error_s3
    ErrorCode.S4 -> R.string.ciemnia_error_s4
    ErrorCode.A3 -> R.string.ciemnia_error_a3
    else -> R.string.ciemnia_error_response
}

internal fun ErrorCode.transferMessage(): Int = when (this) {
    ErrorCode.N5 -> R.string.ciemnia_transfer_n5
    ErrorCode.C1 -> R.string.ciemnia_transfer_c1
    ErrorCode.C2 -> R.string.ciemnia_transfer_c2
    ErrorCode.C3 -> R.string.ciemnia_transfer_c3
    ErrorCode.C4 -> R.string.ciemnia_transfer_c4
    ErrorCode.C5 -> R.string.ciemnia_transfer_c5
    ErrorCode.C6 -> R.string.ciemnia_transfer_c6
    ErrorCode.F1 -> R.string.ciemnia_transfer_f1
    ErrorCode.F2 -> R.string.ciemnia_transfer_f2
    ErrorCode.F3 -> R.string.ciemnia_transfer_f3
    ErrorCode.F4 -> R.string.ciemnia_transfer_f4
    ErrorCode.A1 -> R.string.ciemnia_transfer_a1
    ErrorCode.A2 -> R.string.ciemnia_transfer_a2
    ErrorCode.X1 -> R.string.ciemnia_transfer_x1
    else -> pairingMessage()
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Context.openAppSettings() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", packageName, null)))
