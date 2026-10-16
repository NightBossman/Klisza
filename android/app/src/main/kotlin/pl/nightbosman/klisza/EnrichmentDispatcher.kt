package pl.nightbosman.klisza

import android.os.Process
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

object EnrichmentDispatcher {
    val io = Executors.newSingleThreadExecutor { task ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); task.run() }, "media-enrichment")
    }.asCoroutineDispatcher()
}
