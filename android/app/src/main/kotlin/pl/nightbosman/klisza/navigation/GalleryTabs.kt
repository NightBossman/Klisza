package pl.nightbosman.klisza.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
fun PhotosTab(visibleCount: Int) {
    Column(Modifier.fillMaxSize().testTag("photos_content").verticalScroll(rememberScrollState())
        .padding(KliszaSpacing.screen), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (visibleCount == 0) stringResource(R.string.photos_empty)
            else stringResource(R.string.onboarding_index_ready, PolishFormats.number().format(visibleCount)),
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = KliszaSpacing.section))
    }
}

@Composable
fun AlbumsTab(onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().testTag("albums_content").verticalScroll(rememberScrollState())
        .padding(KliszaSpacing.screen), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.albums_folder_settings), style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = KliszaSpacing.section))
        KliszaButton(onSettings) { Text(stringResource(R.string.settings_title)) }
    }
}

@Composable
fun UnpairedCiemniaScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())
        .padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        KliszaTextButton(onBack) { Text(stringResource(R.string.onboarding_back)) }
        Text(stringResource(R.string.ciemnia_hub_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.ciemnia_unpaired_description), style = MaterialTheme.typography.bodyLarge)
    }
}
