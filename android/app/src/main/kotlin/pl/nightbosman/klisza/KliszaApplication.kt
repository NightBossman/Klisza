package pl.nightbosman.klisza

import android.app.Application
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.SettingsRepository

class KliszaApplication : Application() {
    val mediaIndex: MediaIndex by lazy { MediaIndex.open(this) }
    val settings: SettingsRepository by lazy { SettingsRepository.open(this) }
    val indexSync: IndexSync by lazy { IndexSync(mediaIndex, BenchmarkMediaSetup.indexSource(this)) }
}
