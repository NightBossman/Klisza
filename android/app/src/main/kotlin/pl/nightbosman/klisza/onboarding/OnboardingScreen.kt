package pl.nightbosman.klisza.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.BackButtonInset
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton as TextButton
import pl.nightbosman.klisza.core.model.*

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onNext: (Boolean) -> Unit,
    onBack: () -> Unit,
    onGrant: (OnboardingStep) -> Unit,
    onOpen: (AccessTarget) -> Unit,
    onConfirm: (AccessTarget, Boolean) -> Unit,
    onFinish: () -> Unit,
    onRetryIndex: () -> Unit = {},
) {
    val settings = state.settings ?: return
    val steps = Onboarding.steps(state.access.miui)
    val completed = state.access.satisfied(state.step, settings)
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            if (state.step != OnboardingStep.WELCOME || state.reviewing) {
                BackButton(onBack, Modifier.offset(x = -BackButtonInset), enabled = !state.saving)
            } else Spacer(Modifier.height(48.dp))
        }
        Column(Modifier.weight(1f).fillMaxWidth()
            .verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()).padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (state.step == OnboardingStep.WELCOME) {
                Box(Modifier.size(96.dp).clip(RoundedCornerShape(24.dp))) {
                    Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
                }
            } else {
                Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center) {
                    Icon(stepIcon(state.step), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(stepTitle(state.step)), style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(stepDescription(state.step)), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            if (completed) {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(KliszaIcons.CircleCheck, null, Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.onboarding_satisfied))
                }
            }
            if (state.step == OnboardingStep.MIUI) {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.onboarding_miui_confirm), style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center)
                MiuiSetting(R.string.onboarding_autostart, settings.miuiAutostartConfirmed, AccessTarget.MIUI_AUTOSTART,
                    state.saving, onOpen, onConfirm)
                MiuiSetting(R.string.onboarding_battery, settings.miuiBatteryConfirmed, AccessTarget.MIUI_BATTERY,
                    state.saving, onOpen, onConfirm)
                MiuiSetting(R.string.onboarding_popups, settings.miuiPopupsConfirmed, AccessTarget.MIUI_POPUPS,
                    state.saving, onOpen, onConfirm)
                Text(stringResource(R.string.onboarding_miui_error_popups), style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center)
            }
            if (state.step == OnboardingStep.READY) InitialIndexProgress(state.index)
            if (state.step == OnboardingStep.READY && state.index is InitialIndexState.Failed) {
                TextButton(onClick = onRetryIndex, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.onboarding_retry))
                }
            }
            if (state.problem != null) {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(problemText(state.problem)), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
        }
        OnboardingProgress(steps.indexOf(state.step), steps.size)
        if (Onboarding.canSkip(state.step) && !completed) {
            TextButton(onClick = { onNext(true) }, enabled = !state.saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.onboarding_skip))
            }
        }
        val ready = state.step == OnboardingStep.READY
        val advance = completed || state.step == OnboardingStep.WELCOME || state.step == OnboardingStep.MIUI
        OnboardingButton(
            onClick = { if (ready) onFinish() else if (advance) onNext(false) else onGrant(state.step) },
            enabled = !state.saving && (state.step != OnboardingStep.MIUI || completed) &&
                (!ready || state.access.canReadMedia && state.index is InitialIndexState.Ready),
        ) { Text(stringResource(if (ready) R.string.onboarding_photos else if (advance) R.string.onboarding_next else R.string.onboarding_grant)) }
        if (!completed && state.step in listOf(OnboardingStep.MEDIA, OnboardingStep.LOCATION)) {
            TextButton(onClick = { onOpen(AccessTarget.APP_DETAILS) }, enabled = !state.saving,
                modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.onboarding_app_settings)) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun OnboardingProgress(current: Int, total: Int) {
    val position = stringResource(R.string.onboarding_progress, current + 1, total)
    Row(Modifier.padding(vertical = 12.dp).semantics { contentDescription = position },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { step ->
            Box(Modifier.size(width = if (step == current) 24.dp else 8.dp, height = 8.dp)
                .clip(CircleShape).background(if (step == current) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OnboardingButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    KliszaButton(onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), content = content)
}

@Composable
private fun MiuiSetting(label: Int, confirmed: Boolean, target: AccessTarget, saving: Boolean,
    onOpen: (AccessTarget) -> Unit, onConfirm: (AccessTarget, Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onOpen(target) }, enabled = !saving, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text(stringResource(label), textAlign = TextAlign.Center)
        }
        val description = stringResource(R.string.onboarding_confirm_setting, stringResource(label))
        Row(Modifier.heightIn(min = 48.dp).toggleable(value = confirmed, enabled = !saving, role = Role.Checkbox,
            onValueChange = { onConfirm(target, it) }).semantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = confirmed, onCheckedChange = null)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InitialIndexProgress(state: InitialIndexState) {
    val numbers = MaterialTheme.typography.bodyLarge
    Spacer(Modifier.height(16.dp))
    when (state) {
        InitialIndexState.Idle -> Unit
        is InitialIndexState.Scanning -> {
            val total = state.total
            if (total == null) KliszaLoadingIndicator(Modifier.size(48.dp))
            else LinearProgressIndicator(progress = { if (total == 0) 1f else state.processed.toFloat() / total },
                modifier = Modifier.fillMaxWidth().height(8.dp))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.onboarding_index_progress, PolishFormats.number().format(state.processed)),
                style = numbers, textAlign = TextAlign.Center)
        }
        is InitialIndexState.Ready -> Text(stringResource(R.string.onboarding_index_ready, PolishFormats.number().format(state.count)),
            style = numbers, textAlign = TextAlign.Center)
        InitialIndexState.Failed -> Text(stringResource(R.string.onboarding_index_failed),
            color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    }
}

private fun stepIcon(step: OnboardingStep): ImageVector = when (step) {
    OnboardingStep.MEDIA -> KliszaIcons.Image
    OnboardingStep.ALL_FILES -> KliszaIcons.FolderInput
    OnboardingStep.MANAGE_MEDIA -> KliszaIcons.Shield
    OnboardingStep.LOCATION -> KliszaIcons.Info
    OnboardingStep.MIUI -> KliszaIcons.Settings
    OnboardingStep.CLAIM_FOLDERS -> KliszaIcons.FolderInput
    OnboardingStep.WELCOME, OnboardingStep.READY -> KliszaIcons.CircleCheck
}

private fun stepTitle(step: OnboardingStep): Int = when (step) {
    OnboardingStep.WELCOME -> R.string.onboarding_welcome
    OnboardingStep.MEDIA -> R.string.onboarding_media
    OnboardingStep.ALL_FILES -> R.string.onboarding_all_files
    OnboardingStep.MANAGE_MEDIA -> R.string.onboarding_manage_media
    OnboardingStep.LOCATION -> R.string.onboarding_location
    OnboardingStep.MIUI -> R.string.onboarding_miui
    OnboardingStep.CLAIM_FOLDERS -> R.string.claim_folders_title
    OnboardingStep.READY -> R.string.onboarding_ready
}

private fun stepDescription(step: OnboardingStep): Int = when (step) {
    OnboardingStep.WELCOME -> R.string.onboarding_welcome_description
    OnboardingStep.MEDIA -> R.string.onboarding_media_description
    OnboardingStep.ALL_FILES -> R.string.onboarding_all_files_description
    OnboardingStep.MANAGE_MEDIA -> R.string.onboarding_manage_media_description
    OnboardingStep.LOCATION -> R.string.onboarding_location_description
    OnboardingStep.MIUI -> R.string.onboarding_miui_description
    OnboardingStep.CLAIM_FOLDERS -> R.string.claim_folders_description
    OnboardingStep.READY -> R.string.onboarding_ready_description
}

internal fun problemText(problem: OnboardingProblem): Int = when (problem) {
    OnboardingProblem.READ_SETTINGS -> R.string.onboarding_read_failed
    OnboardingProblem.WRITE_SETTINGS -> R.string.onboarding_write_failed
    OnboardingProblem.OPEN_SETTINGS -> R.string.onboarding_open_failed
    OnboardingProblem.ACCESS_DENIED -> R.string.onboarding_access_denied
}
