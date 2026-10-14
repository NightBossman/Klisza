package pl.nightbosman.klisza

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.core.media.SyntheticMediaSource

object BenchmarkMediaSetup {
    private val mutableSource = MutableStateFlow<SyntheticMediaSource?>(null)
    val source = mutableSource.asStateFlow()

    fun prepare(activity: MainActivity) {
        activity.lifecycleScope.launch {
            mutableSource.value = SyntheticMediaSource.create(activity.applicationContext)
            activity.reportFullyDrawn()
        }
    }
}
