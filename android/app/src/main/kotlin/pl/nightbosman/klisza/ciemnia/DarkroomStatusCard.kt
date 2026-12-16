package pl.nightbosman.klisza.ciemnia

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.Ciemnia
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.transfer.CiemniaConnection

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun DarkroomStatusCard(name: String, connection: CiemniaConnection.Connected?, sending: Boolean, onDiagnose: () -> Unit,
    onDisconnect: (() -> Unit)? = null, disconnectEnabled: Boolean = true) {
    val animations = LocalKliszaAnimationsEnabled.current
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val glowProgress = remember { Animatable(if (sending) 1f else 0f) }
    LaunchedEffect(sending, animations) {
        val goal = if (sending) 1f else 0f
        if (animations) glowProgress.animateTo(goal, spec) else glowProgress.snapTo(goal)
    }
    Surface(shape = KliszaShapes.darkroom, color = KliszaBrand.darkroom,
        contentColor = KliszaSpecialColors.darkroomContent, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.drawBehind {
            val glow = lerp(KliszaSpecialColors.darkroomIdleGlow, KliszaSpecialColors.darkroomSendingGlow,
                glowProgress.value.coerceIn(0f, 1f))
            drawRect(Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)),
                center = Offset(size.width, 0f), radius = size.width.coerceAtLeast(1f)))
        }.padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            Row(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(KliszaIcons.Ciemnia, null, Modifier.size(32.dp).testTag("darkroom_icon"), tint = KliszaBrand.lamp)
                Text(connection?.hello?.name ?: name, style = MaterialTheme.typography.titleLarge)
            }
            val status = connection?.status
            Row(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                verticalAlignment = Alignment.CenterVertically) {
                val dot = when {
                    status == null -> KliszaSpecialColors.darkroomSecondary
                    !status.receiving -> KliszaBrand.lamp
                    else -> KliszaSpecialColors.connected(true)
                }
                Box(Modifier.size(8.dp).background(dot, CircleShape))
                val label = when {
                    status == null -> stringResource(R.string.ciemnia_unreachable_status)
                    !status.receiving -> stringResource(R.string.ciemnia_hub_receiving_paused)
                    connection.latencyMs == null -> stringResource(R.string.ciemnia_hub_connected_wifi)
                    else -> stringResource(R.string.ciemnia_hub_latency, PolishFormats.number().format(connection.latencyMs))
                }
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
            if (status != null) {
                Text(stringResource(R.string.ciemnia_hub_capacity, PolishFormats.bytes(status.freeBytes), status.appVersion),
                    style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.ciemnia_hub_save_folder, status.saveRootDisplay),
                    style = MaterialTheme.typography.bodySmall)
            }
            val content = KliszaSpecialColors.darkroomContent
            FlowRow(Modifier.padding(top = KliszaSpacing.unit * 2),
                horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2),
                verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
                OutlinedButton(onClick = onDiagnose, modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget)
                    .testTag("ciemnia_diagnose"), shapes = KliszaShapes.buttonShapes,
                    border = BorderStroke(1.dp, KliszaBrand.lamp), colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = KliszaBrand.lamp.copy(alpha = .16f), contentColor = content)) {
                    Text(stringResource(R.string.ciemnia_diagnostics_title))
                }
                if (onDisconnect != null) {
                    val disabled = content.copy(alpha = .38f)
                    OutlinedButton(onClick = onDisconnect, enabled = disconnectEnabled,
                        modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget).testTag("ciemnia_disconnect"),
                        shapes = KliszaShapes.buttonShapes, border = BorderStroke(1.dp, if (disconnectEnabled) content else disabled),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = content, disabledContentColor = disabled)) {
                        Text(stringResource(R.string.ciemnia_disconnect))
                    }
                }
            }
        }
    }
}
