package pl.nightbosman.klisza.core.files

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.media.WatermarkOutput
import pl.nightbosman.klisza.core.media.renderWatermarkCopy
import pl.nightbosman.klisza.core.model.DatePolicy
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.Watermark

data class WatermarkSource(val uri: Uri, val takenAt: Long?)

enum class WatermarkResult { SAVED, ALREADY_EXISTS, UNAVAILABLE, FAILED, STOPPED }

private val exportLock = Mutex()

class WatermarkExporter(context: Context) {
    private val app = context.applicationContext
    private val resolver = app.contentResolver
    private val deletes = DeleteCoordinator.Storage(resolver)

    suspend fun save(source: WatermarkSource, watermark: Watermark, shouldStop: () -> Boolean = { false }): WatermarkResult =
        withContext(Dispatchers.IO) {
            fun checkCancelled() {
                ensureActive()
                if (shouldStop()) throw StopRequested()
            }
            exportLock.withLock {
                try {
                    checkCancelled()
                    val location = location(source) ?: return@withLock WatermarkResult.UNAVAILABLE
                    val file = File.createTempFile("watermark-", ".tmp", app.cacheDir)
                    try {
                        val format = renderWatermarkCopy(resolver, source.uri, file, watermark, location.takenAt, ::checkCancelled)
                        publish(location, format, file, ::checkCancelled)
                    } finally {
                        file.delete()
                    }
                } catch (_: StopRequested) {
                    WatermarkResult.STOPPED
                } catch (_: SecurityException) {
                    WatermarkResult.UNAVAILABLE
                } catch (_: IOException) {
                    WatermarkResult.FAILED
                } catch (_: IllegalArgumentException) {
                    WatermarkResult.FAILED
                }
            }
        }

    private fun location(source: WatermarkSource): Location? {
        val uri = when {
            source.uri.authority == MediaStore.AUTHORITY -> source.uri
            DocumentsContract.isDocumentUri(app, source.uri) -> MediaStore.getMediaUri(app, source.uri)
            else -> null
        } ?: return null
        return resolver.query(uri, arrayOf(VOLUME_NAME, RELATIVE_PATH, DISPLAY_NAME, DATE_TAKEN, DATE_MODIFIED),
            null, null, null)
            ?.use { row ->
                if (!row.moveToFirst()) return@use null
                val volume = row.getString(0)?.takeIf { it in MediaStore.getExternalVolumeNames(app) } ?: return@use null
                val path = row.getString(1)?.takeIf(String::isNotBlank) ?: return@use null
                val name = row.getString(2)?.takeIf(String::isNotBlank) ?: return@use null
                val policy = DatePolicy(Instant.now(), ZoneId.systemDefault())
                val resolved = policy.resolve(mediaStoreTakenAtMs = row.getLong(3).takeIf { it > 0 },
                    fileName = FileNameParser.parse(name), modifiedAtMs = row.getLong(4).takeIf { it > 0 }?.times(1000))
                val date = source.takenAt?.takeUnless(policy::isSuspiciousDate) ?: resolved.takenAt
                val withTime = resolved.hasTime || date != resolved.takenAt
                Location(uri, volume, path, name, date.takeIf { withTime })
            }
    }

    private fun publish(location: Location, format: WatermarkOutput, file: File,
        checkCancelled: () -> Unit): WatermarkResult {
        val hash by lazy { file.inputStream().use { it.sha256(checkCancelled) } }
        val collection = MediaStore.Images.Media.getContentUri(location.volume)
        var suffix = 1
        while (true) {
            checkCancelled()
            val name = copyName(location.name, format, suffix++)
            val existing = existing(location, name)
            if (existing.isNotEmpty()) {
                if (existing.any { matchingFile(it, hash, checkCancelled) }) return WatermarkResult.ALREADY_EXISTS
                continue
            }
            val values = ContentValues().apply {
                put(DISPLAY_NAME, name)
                put(RELATIVE_PATH, location.path)
                put(MIME_TYPE, format.mimeType)
                put(IS_PENDING, 1)
                location.takenAt?.let { put(DATE_TAKEN, it) }
            }
            val extras = Bundle().apply { putParcelable(MediaStore.QUERY_ARG_RELATED_URI, location.original) }
            val pending = resolver.insert(collection, values, extras) ?: throw IOException("Copy allocation failed")
            var published = false
            try {
                file.inputStream().use { input ->
                    resolver.openOutputStream(pending, "w")?.use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            checkCancelled()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                    } ?: throw IOException("Copy stream unavailable")
                }
                checkCancelled()
                val ready = ContentValues().apply { put(IS_PENDING, 0) }
                if (resolver.update(pending, ready, null, null) != 1) throw IOException("Copy publication failed")
                published = true
                return WatermarkResult.SAVED
            } finally {
                if (!published) deletes.discardPendingCopy(pending)
            }
        }
    }

    private fun existing(location: Location, name: String): List<Uri> {
        val files = MediaStore.Files.getContentUri(location.volume)
        return resolver.query(files, arrayOf(_ID), "$RELATIVE_PATH = ? AND $DISPLAY_NAME = ? COLLATE NOCASE",
            arrayOf(location.path, name), null)?.use { rows ->
            buildList {
                while (rows.moveToNext()) add(ContentUris.withAppendedId(files, rows.getLong(0)))
            }
        } ?: emptyList()
    }

    private fun matchingFile(uri: Uri, hash: ByteArray, checkCancelled: () -> Unit): Boolean = try {
        resolver.openInputStream(uri)?.use { it.sha256(checkCancelled).contentEquals(hash) } == true
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private data class Location(val original: Uri, val volume: String, val path: String, val name: String, val takenAt: Long?)
    private class StopRequested : Exception()
}

private fun copyName(original: String, format: WatermarkOutput, suffix: Int): String {
    val dot = original.lastIndexOf('.').takeIf { it > 0 } ?: original.length
    val extension = original.substring(dot).drop(1)
    val outputExtension = when {
        format == WatermarkOutput.JPEG && extension.lowercase() in setOf("jpg", "jpeg") -> extension
        format == WatermarkOutput.PNG && extension.equals("png", ignoreCase = true) -> extension
        else -> format.extension
    }
    val number = if (suffix == 1) "" else " ($suffix)"
    return "${original.take(dot)}_wm$number.$outputExtension"
}

internal fun InputStream.sha256(checkCancelled: () -> Unit, expectedSize: Long? = null): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var readBytes = 0L
    while (true) {
        checkCancelled()
        val count = read(buffer)
        if (count < 0) break
        readBytes += count
        if (expectedSize != null && readBytes > expectedSize) throw IOException("Original media changed size")
        digest.update(buffer, 0, count)
    }
    if (expectedSize != null && readBytes != expectedSize) throw IOException("Original media changed size")
    return digest.digest()
}
