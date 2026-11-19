package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.ThumbnailUtils
import android.net.Uri
import android.util.Size
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.MediaType

private val viewerDecoders = Dispatchers.IO.limitedParallelism(2)

suspend fun loadViewerImage(resolver: ContentResolver, uri: Uri, type: MediaType, size: Size): Bitmap? =
    withContext(viewerDecoders) {
        try {
            val file = uri.takeIf { it.scheme == ContentResolver.SCHEME_FILE }?.path?.let(::File)
            if (type == MediaType.VIDEO) {
                if (file == null) resolver.loadThumbnail(uri, size, null)
                else ThumbnailUtils.createVideoThumbnail(file, size, null)
            } else {
                val source = if (file == null) ImageDecoder.createSource(resolver, uri) else ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val width = info.size.width
                    val height = info.size.height
                    val scale = minOf(1.0, size.width.toDouble() / width, size.height.toDouble() / height)
                    decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
