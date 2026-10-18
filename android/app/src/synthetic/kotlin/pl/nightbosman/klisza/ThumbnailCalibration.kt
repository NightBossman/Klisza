package pl.nightbosman.klisza

import android.content.Context
import java.io.File
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import pl.nightbosman.klisza.core.media.*
import pl.nightbosman.klisza.core.model.*

object ThumbnailCalibration {
    suspend fun run(context: Context, source: SyntheticMediaSource) = withContext(Dispatchers.IO) {
        val root = File(context.cacheDir, "thumbnail-calibration")
        val report = JSONObject().put("variant", BuildConfig.BUILD_TYPE).put("rowsPerDensity", 24)
        val results = JSONArray()
        try {
            for (density in GridDensity.entries) {
                val cache = File(root, density.name)
                cache.deleteRecursively()
                val loader = ThumbnailLoader(context, disk = ThumbnailDiskCache(cache))
                val times = (0 until 24).map { row ->
                    val start = System.nanoTime()
                    coroutineScope {
                        (0 until density.columns).map { column -> async {
                            val item = source.items[1000 + row * density.columns + column]
                            val request = ThumbnailRequest(source.uri(item).toString(), "demo-${item.id}", 1,
                                item.takenAt, 100, density, if (item.durationMs == null) MediaType.IMAGE else MediaType.VIDEO)
                            check(loader.load(request) != null)
                        } }.awaitAll()
                    }
                    (System.nanoTime() - start) / 1_000_000.0
                }
                results.put(JSONObject().put("columns", density.columns).put("coldRowMs", JSONArray(times))
                    .put("p95RowMs", times.sorted()[22]).put("rowsPerSecond", 24000.0 / times.sum()))
                loader.clearMemory()
            }
            report.put("results", results)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            report.put("error", error.javaClass.simpleName)
        } finally { root.deleteRecursively() }
        File(context.getExternalFilesDir(null), "thumbnail-calibration.json").writeText(report.toString(2))
    }
}
