package pl.nightbosman.klisza

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.core.media.SyntheticMediaSource

object BenchmarkMediaSetup {
    const val isolated = true
    // Context.getFilesDir checks the directory on disk at every call; the grid builds URIs on the main thread.
    @Volatile private var mediaRoot: java.io.File? = null
    fun thumbnailUri(context: android.content.Context, item: pl.nightbosman.klisza.core.model.GridMediaItem): android.net.Uri {
        require(item.volumeName == "synthetic")
        val root = mediaRoot ?: java.io.File(context.filesDir, "synthetic-media-v1").also { mediaRoot = it }
        return android.net.Uri.fromFile(java.io.File(root, item.path))
    }
    fun indexSource(context: android.content.Context) = pl.nightbosman.klisza.core.media.SyntheticIndexSource(context)
    suspend fun enrichmentUri(context: android.content.Context,
        item: pl.nightbosman.klisza.core.data.MediaItemEntity): android.net.Uri {
        require(item.volumeName == "synthetic")
        val source = source.value ?: SyntheticMediaSource.create(context).also { mutableSource.value = it }
        return source.uri(source.items[(requireNotNull(item.mediaStoreId) - 1).toInt()])
    }
    private val mutableSource = MutableStateFlow<SyntheticMediaSource?>(null)
    val source = mutableSource.asStateFlow()

    fun prepare(activity: MainActivity): Boolean {
        val calibration = activity.intent.getBooleanExtra("thumbnailCalibration", false)
        activity.lifecycleScope.launch {
            mutableSource.value = SyntheticMediaSource.create(activity.applicationContext)
            if (calibration) ThumbnailCalibration.run(activity, requireNotNull(source.value))
            activity.reportFullyDrawn()
        }
        return calibration
    }
}
