package pl.nightbosman.klisza.ciemnia

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.transfer.DiagnosticCheck
import pl.nightbosman.klisza.core.transfer.DiagnosticNotice
import pl.nightbosman.klisza.core.transfer.DiagnosticStep

@Composable
internal fun CiemniaDiagnostics(state: DiagnosticsState, onRepeat: () -> Unit, onMeasure: () -> Unit) {
    val firstFailure = state.checks.firstOrNull { it.code != null }
    for (check in state.checks) key(check.step) {
        DiagnosticRow(check, firstFailure == check, state.bytesPerSecond)
    }
    if (state.running || state.measuring) KliszaLoadingIndicator(Modifier.size(48.dp))
    if (state.canMeasure) {
        KliszaButton(onMeasure, enabled = !state.measuring) { Text(stringResource(R.string.ciemnia_diagnostics_measure)) }
    }
    if (!state.running && state.checks.isNotEmpty()) {
        KliszaTextButton(onRepeat, enabled = !state.measuring) { Text(stringResource(R.string.ciemnia_queue_retry)) }
    }
}

@Composable
private fun DiagnosticRow(check: DiagnosticCheck, firstFailure: Boolean, bytesPerSecond: Long?) {
    val colors = MaterialTheme.colorScheme
    val code = check.code
    Surface(Modifier.fillMaxWidth(), shape = KliszaShapes.card,
        color = if (firstFailure) colors.errorContainer else colors.surfaceContainer) {
        Column(Modifier.padding(KliszaSpacing.screen).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            val label = stringResource(check.step.label())
            val result = if (code == null) stringResource(R.string.ciemnia_diagnostics_passed, label)
                else stringResource(R.string.ciemnia_diagnostics_failed, label, code.name)
            val mark = if (code == null) KliszaSpecialColors.connected(colors.surface.luminance() < 0.5f) else colors.error
            Text(buildAnnotatedString {
                append(result)
                addStyle(SpanStyle(color = mark), 0, 1)
            }, style = MaterialTheme.typography.titleMedium)
            if (firstFailure) Text(stringResource(R.string.ciemnia_diagnostics_first_failure),
                style = MaterialTheme.typography.labelLarge)
            val notice = when (check.notice) {
                DiagnosticNotice.VPN_ACTIVE -> R.string.ciemnia_diagnostics_vpn_active
                DiagnosticNotice.NO_SAVED_ADDRESS -> R.string.ciemnia_diagnostics_address_missing
                null -> null
            }
            when {
                code != null -> Text(stringResource(code.errorText().advice))
                notice != null -> Text(stringResource(notice))
                check.step == DiagnosticStep.THROUGHPUT && bytesPerSecond != null ->
                    Text(stringResource(R.string.ciemnia_diagnostics_rate, PolishFormats.bytes(bytesPerSecond)))
                else -> Text(stringResource(check.step.passedHint()))
            }
        }
    }
}

private fun DiagnosticStep.label() = when (this) {
    DiagnosticStep.WIFI -> R.string.ciemnia_diagnostics_wifi
    DiagnosticStep.VPN -> R.string.ciemnia_diagnostics_vpn
    DiagnosticStep.DISCOVERY -> R.string.ciemnia_diagnostics_mdns
    DiagnosticStep.LAST_ADDRESS -> R.string.ciemnia_diagnostics_address
    DiagnosticStep.CERTIFICATE -> R.string.ciemnia_diagnostics_certificate
    DiagnosticStep.PROTOCOL -> R.string.ciemnia_diagnostics_protocol
    DiagnosticStep.STATUS -> R.string.ciemnia_diagnostics_status
    DiagnosticStep.THROUGHPUT -> R.string.ciemnia_diagnostics_throughput
}

private fun DiagnosticStep.passedHint() = when (this) {
    DiagnosticStep.WIFI -> R.string.ciemnia_diagnostics_wifi_ok
    DiagnosticStep.VPN -> R.string.ciemnia_diagnostics_vpn_ok
    DiagnosticStep.DISCOVERY -> R.string.ciemnia_diagnostics_mdns_ok
    DiagnosticStep.LAST_ADDRESS -> R.string.ciemnia_diagnostics_address_ok
    DiagnosticStep.CERTIFICATE -> R.string.ciemnia_diagnostics_certificate_ok
    DiagnosticStep.PROTOCOL -> R.string.ciemnia_diagnostics_protocol_ok
    DiagnosticStep.STATUS -> R.string.ciemnia_diagnostics_status_ok
    DiagnosticStep.THROUGHPUT -> R.string.ciemnia_diagnostics_throughput_ok
}
