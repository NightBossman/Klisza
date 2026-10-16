package pl.nightbosman.klisza

import android.app.Application
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.media.AndroidFolderPresence
import pl.nightbosman.klisza.core.media.AndroidSourceApps
import pl.nightbosman.klisza.core.data.SourceAppRepository

class KliszaApplication : Application() {
    val mediaIndex: MediaIndex by lazy { MediaIndex.open(this) }
    val settings: SettingsRepository by lazy { SettingsRepository.open(this) }
    val albums: AlbumRepository by lazy { AlbumRepository(mediaIndex) }
    private val androidSourceApps by lazy { AndroidSourceApps(this) }
    val sourceApps by lazy { SourceAppRepository(mediaIndex, androidSourceApps::lookup, androidSourceApps::fallbackLabel) }
    val mediaEnrichment by lazy { MediaEnrichment(mediaIndex, contentResolver, sourceApps) }
    val indexSync: IndexSync by lazy { IndexSync(mediaIndex, BenchmarkMediaSetup.indexSource(this), AndroidFolderPresence(this), sourceApps) }
}
