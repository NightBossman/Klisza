package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.net.Uri
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface

data class MotionPhoto(val offset: Long, val length: Long)

private val noMotionPhoto = MotionPhoto(-1L, -1L)
private val motionPhotoCache = LruCache<Any, MotionPhoto>(32)

suspend fun loadMotionPhoto(resolver: ContentResolver, uri: Uri, cacheKey: Any? = null): MotionPhoto? {
    if (cacheKey != null) {
        motionPhotoCache.get(cacheKey)?.let { return if (it === noMotionPhoto) null else it }
    }
    val loaded = decodeViewerMedia {
        resolver.openAssetFileDescriptor(uri, "r")?.use { asset ->
            val size = asset.length
            if (size < 13) return@use null
            val exif = if (asset.startOffset == 0L && trySeek(asset.fileDescriptor, 0L)) {
                ExifInterface(asset.fileDescriptor)
            } else {
                asset.createInputStream().use { ExifInterface(it) }
            }
            val traits = XmpTraits.read(exif.getAttribute(ExifInterface.TAG_XMP))
            val length = traits.videoLength ?: return@use null
            val offsetFromEnd = traits.videoOffsetFromEnd ?: return@use null
            if (length < 12 || offsetFromEnd < length || offsetFromEnd >= size) return@use null
            val offset = size - offsetFromEnd
            if (offset + length > size) return@use null
            MotionPhoto(offset, length)
        }
    }
    if (cacheKey != null) motionPhotoCache.put(cacheKey, loaded ?: noMotionPhoto)
    return loaded
}
