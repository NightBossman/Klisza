package pl.nightbosman.klisza.core.files

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.MediaItemEntity

class MediaContentHashReader(context: Context, private val dispatcher: CoroutineDispatcher) {
    private val media = AlbumMediaStore(context)

    suspend fun read(item: MediaItemEntity): String = withContext(dispatcher) {
        val coroutine = currentCoroutineContext()
        media.originalHash(item, coroutine::ensureActive)
    }
}
