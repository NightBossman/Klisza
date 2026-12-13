package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.net.Uri
import androidx.exifinterface.media.ExifInterface

data class MotionPhoto(val offset: Long, val length: Long)

suspend fun loadMotionPhoto(resolver: ContentResolver, uri: Uri): MotionPhoto? = decodeViewerMedia {
    resolver.openAssetFileDescriptor(uri, "r")?.use { asset ->
        val size = asset.length
        if (size < 13) return@use null
        val exif = if (asset.startOffset == 0L && trySeek(asset.fileDescriptor, 0L)) {
            ExifInterface(asset.fileDescriptor)
        } else {
            asset.createInputStream().use { ExifInterface(it) }
        }
        val length = XmpTraits.read(exif.getAttribute(ExifInterface.TAG_XMP)).videoLength ?: return@use null
        if (length !in 12 until size) return@use null
        MotionPhoto(size - length, length)
    }
}
