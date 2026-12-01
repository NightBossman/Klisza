package pl.nightbosman.klisza.ciemnia

import android.Manifest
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
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.Ciemnia
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.transfer.ErrorCode

@Composable
internal fun CiemniaRoute(model: CiemniaViewModel?, onBack: () -> Unit) {
    val state = model?.state?.collectAsStateWithLifecycle()?.value ?: CiemniaState()
    val context = LocalContext.current
    var scanning by rememberSaveable { mutableStateOf(false) }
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
        else {
            model?.closeHub()
            onBack()
        }
    }
    LaunchedEffect(model) { model?.openHub() }
    LaunchedEffect(state.step) { if (state.step is PairingStep.Confirm) scanning = false }
    BackHandler(onBack = ::close)
    if (scanning) {
        PairingPage(R.string.ciemnia_scan, ::close) {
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
    } else {
        CiemniaHub(state, cameraProblem, ::close, onScan = {
            cameraProblem = null
            if (context.hasPermission(Manifest.permission.CAMERA)) scanning = true
            else cameraPermission.launch(Manifest.permission.CAMERA)
        }.takeIf { model != null }, onPermissions = { context.openAppSettings() },
            onSend = model?.let { it::requestTransfer }, onRetry = model?.let { it::retryFailedTransfers })
    }
    val target = state.step as? PairingStep.Confirm
    if (target != null) {
        val canConfirm = !networkPermissionPending && !state.loading
        AlertDialog(onDismissRequest = { model?.closeHub() }, shape = KliszaShapes.dialog,
            title = { Text(stringResource(R.string.ciemnia_pair)) },
            text = {
                val device = state.device
                Text(if (device == null) stringResource(R.string.ciemnia_pair_confirm, target.name)
                    else stringResource(R.string.ciemnia_replace_confirm, device.name, target.name))
            },
            confirmButton = { KliszaTextButton({
                if (Build.VERSION.SDK_INT >= 37 && !context.hasPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)) {
                    networkPermissionPending = true
                    networkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                } else model?.confirmPairing()
            }, enabled = canConfirm) { Text(stringResource(R.string.ciemnia_pair)) } },
            dismissButton = { KliszaTextButton({ model?.closeHub() }) { Text(stringResource(R.string.add_album_cancel)) } })
    }
}

@Composable
internal fun CiemniaHub(state: CiemniaState, cameraProblem: Int?, onBack: () -> Unit,
    onScan: (() -> Unit)?, onPermissions: () -> Unit, onSend: (() -> Unit)? = null, onRetry: (() -> Unit)? = null) {
    PairingPage(R.string.ciemnia_hub_title, onBack) {
        val device = state.device
        if (state.loading) KliszaLoadingIndicator(Modifier.size(32.dp))
        else if (device == null) {
            Text(stringResource(R.string.ciemnia_welcome), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.ciemnia_unpaired_description))
            Text(stringResource(R.string.ciemnia_pair_instructions))
        } else {
            Surface(shape = KliszaShapes.darkroom, color = KliszaBrand.darkroom,
                contentColor = KliszaSpecialColors.darkroomContent, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    Icon(KliszaIcons.Ciemnia, null, Modifier.size(32.dp), tint = KliszaBrand.lamp)
                    Text(device.name, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(state.indicator.status.label()),
                        style = MaterialTheme.typography.bodySmall, color = KliszaSpecialColors.darkroomSecondary)
                }
            }
        }
        when (val step = state.step) {
            PairingStep.Connecting -> PairingProgress(R.string.ciemnia_connecting)
            PairingStep.Verifying -> PairingProgress(R.string.ciemnia_verifying)
            PairingStep.Success -> if (device != null) Text(stringResource(R.string.ciemnia_paired, device.name),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            PairingStep.InvalidCode -> PairingMessage(R.string.ciemnia_invalid_code)
            is PairingStep.Failure -> PairingMessage(step.code.pairingMessage())
            else -> if (device != null && state.connectionError != null) PairingMessage(state.connectionError.pairingMessage())
        }
        if (state.storageFailed) PairingMessage(R.string.ciemnia_storage_failed)
        if (device != null && state.hasFailedTransfers) PairingMessage(R.string.ciemnia_failed_transfers)
        state.transferError?.takeIf { device != null && state.transferProgress == null }?.let { code ->
            PairingMessage(code.transferMessage())
        }
        if (onSend != null && device != null && state.queuePending) {
            KliszaButton(onSend, enabled = state.transferProgress == null && !state.saving) {
                Text(stringResource(R.string.ciemnia_queue_send))
            }
        }
        if (onRetry != null && device != null && state.canRetryTransfers) {
            KliszaButton(onRetry, enabled = state.transferProgress == null && !state.saving) {
                Text(stringResource(R.string.ciemnia_queue_retry))
            }
        }
        if (cameraProblem != null) PairingMessage(cameraProblem)
        if (onScan != null && !state.loading) {
            KliszaButton(onScan, enabled = !state.saving) { Text(stringResource(R.string.ciemnia_scan)) }
        }
        if (cameraProblem == R.string.ciemnia_camera_denied ||
            (state.step as? PairingStep.Failure)?.code == ErrorCode.A3 || state.connectionError == ErrorCode.A3
        ) KliszaTextButton(onPermissions) { Text(stringResource(R.string.ciemnia_permissions)) }
    }
}

@Composable
private fun PairingPage(title: Int, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())
        .padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
        KliszaTextButton(onBack) { Text(stringResource(R.string.onboarding_back)) }
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        content()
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
            if (dot != null) Box(Modifier.padding(3.dp).size(6.dp)
                .align(Alignment.TopEnd).background(dot, CircleShape))
            if (indicator.status == CiemniaStatus.TRANSFERRING) {
                CircularProgressIndicator(progress = { indicator.progress ?: 0f }, modifier = Modifier.fillMaxSize(),
                    strokeWidth = 2.dp, color = colors.primary)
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
