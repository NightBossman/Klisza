package pl.nightbosman.klisza.core.media

import android.content.Context
import java.io.File
import pl.nightbosman.klisza.core.model.*

class SyntheticIndexSource(context: Context) : MediaStoreSource {
    private val context = context.applicationContext
    private var source: SyntheticMediaSource? = null
    private suspend fun prepared(): SyntheticMediaSource = source ?: SyntheticMediaSource.create(context).also { source = it }
    override suspend fun volumes(): Set<String> { prepared(); return setOf("synthetic") }
    override suspend fun version(volume: String) = MediaStoreVersion("synthetic-v1", 1)
    override suspend fun presentIds(volume: String) = prepared().items.map { it.id }.toSet()
    override suspend fun readChanges(volume: String, after: Long?, through: Long,
        consume: suspend (List<MediaStoreRecord>) -> Unit) {
        if (after != null && after >= 1) return
        val prepared = prepared()
        prepared.items.chunked(256).forEach { page ->
            consume(page.map {
                val video = it.durationMs != null
                MediaStoreRecord(it.id, it.relativePath, it.relativePath.substringAfterLast('/'),
                    if (video) MediaType.VIDEO else MediaType.IMAGE,
                    if (video) "video/${it.detectedFormat}" else "image/png",
                    File(prepared.root, it.assetName).length(), it.width, it.height,
                    durationMs = it.durationMs, takenAtMs = it.takenAt, modifiedAtMs = it.takenAt,
                    addedAtMs = it.takenAt, generation = 1)
            })
        }
    }
}
