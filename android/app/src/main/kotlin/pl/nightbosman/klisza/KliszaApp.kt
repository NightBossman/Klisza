package pl.nightbosman.klisza

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.nightbosman.klisza.core.model.OnboardingStep
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.albums.*
import pl.nightbosman.klisza.core.model.Onboarding

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsLoading() { LoadingIndicator() }

@Composable
fun KliszaApp(viewModel: OnboardingViewModel, onGrant: (OnboardingStep) -> Unit,
    foldersViewModel: ClaimFoldersViewModel? = null, onVisibleItems: (List<String>) -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var settingsVisible by rememberSaveable { mutableStateOf(false) }
    var foldersVisible by rememberSaveable { mutableStateOf(false) }
    val foldersState = foldersViewModel?.state?.collectAsStateWithLifecycle()?.value ?: ClaimFoldersState()
    fun closeFolders() { foldersViewModel?.clearSelection(); foldersVisible = false }
    Surface(Modifier.fillMaxSize()) {
        when {
            state.settings == null -> Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.problem != null) {
                    Text(stringResource(problemText(state.problem!!)), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(24.dp))
                    OnboardingButton(viewModel::readSettings) { Text(stringResource(R.string.onboarding_retry)) }
                } else SettingsLoading()
            }
            state.visible -> {
                BackHandler(enabled = state.step != OnboardingStep.WELCOME || state.reviewing) {
                    if (!foldersState.saving) viewModel.back()
                }
                if (state.step == OnboardingStep.CLAIM_FOLDERS) {
                    val steps = Onboarding.steps(state.access.miui)
                    ClaimFoldersScreen(foldersState, state.index, { foldersViewModel?.toggle(it) },
                        { foldersViewModel?.claim { viewModel.next() } }, { foldersViewModel?.unclaim(it) },
                        { viewModel.next() }, { foldersViewModel?.clearSelection(); viewModel.next(true) },
                        viewModel::back, { foldersViewModel?.reload(); viewModel.retryIndex() }, onboarding = true,
                        steps = steps.size, onVisibleItems = onVisibleItems)
                } else OnboardingScreen(state, viewModel::next, viewModel::back, onGrant, viewModel::open,
                    viewModel::confirmMiui, viewModel::finish, viewModel::retryIndex)
            }
            foldersVisible -> {
                BackHandler { if (!foldersState.saving) closeFolders() }
                ClaimFoldersScreen(foldersState, state.index, { foldersViewModel?.toggle(it) },
                    { foldersViewModel?.claim { closeFolders() } }, { foldersViewModel?.unclaim(it) },
                    { closeFolders() }, { closeFolders() }, { closeFolders() },
                    { foldersViewModel?.reload(); viewModel.retryIndex() }, onVisibleItems = onVisibleItems)
            }
            settingsVisible -> {
                BackHandler { settingsVisible = false }
                Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    TextButton(onClick = { settingsVisible = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.onboarding_back))
                    }
                    Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.settings_visibility), style = MaterialTheme.typography.titleSmall)
                    OnboardingButton({ foldersViewModel?.clearSelection(); foldersVisible = true }) {
                        Text(stringResource(R.string.claim_folders_title))
                    }
                    Text(stringResource(R.string.settings_system), style = MaterialTheme.typography.titleSmall)
                    OnboardingButton(viewModel::review) { Text(stringResource(R.string.settings_check_access)) }
                }
            }
            else -> Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.photos_title), style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(vertical = 24.dp))
                Text(if (state.visibleCount == 0) stringResource(R.string.photos_empty)
                    else stringResource(R.string.onboarding_index_ready, PolishFormats.number().format(state.visibleCount)),
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 24.dp))
                OnboardingButton({ settingsVisible = true }) { Text(stringResource(R.string.settings_title)) }
            }
        }
    }
}
