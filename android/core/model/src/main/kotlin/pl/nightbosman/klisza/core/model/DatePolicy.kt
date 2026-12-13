package pl.nightbosman.klisza.core.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class DateSource { EXIF, MEDIA_STORE, FILE_NAME, MODIFIED }

data class ResolvedDate(val takenAt: Long?, val source: DateSource?, val hasTime: Boolean) {
    val undated: Boolean get() = takenAt == null
    val isSuspiciousDate: Boolean get() = undated
}

class DatePolicy(private val now: Instant, private val zone: ZoneId) {
    private val earliestMs = LocalDate.of(1990, 1, 2).atStartOfDay(zone).toInstant().toEpochMilli()
    private val latestMs = now.plus(Duration.ofDays(1)).toEpochMilli()

    fun isSuspiciousDate(value: Long): Boolean = value < earliestMs || value > latestMs

    fun resolve(exifTakenAtMs: Long? = null, mediaStoreTakenAtMs: Long? = null,
        fileName: FileNameMetadata = FileNameMetadata(), modifiedAtMs: Long? = null): ResolvedDate {
        if (exifTakenAtMs != null && !isSuspiciousDate(exifTakenAtMs)) {
            return ResolvedDate(exifTakenAtMs, DateSource.EXIF, true)
        }
        if (mediaStoreTakenAtMs != null) {
            // A whole-second UTC value keeps its DST occurrence; only missing precision comes from the name.
            val storeTime = if (!isSuspiciousDate(mediaStoreTakenAtMs) && fileName.kind == FileNameKind.SCREENSHOT &&
                mediaStoreTakenAtMs % 1000L == 0L) {
                mediaStoreTakenAtMs + (fileName.localDateTime?.nano ?: 0) / 1_000_000
            } else mediaStoreTakenAtMs
            if (!isSuspiciousDate(storeTime)) return ResolvedDate(storeTime, DateSource.MEDIA_STORE, true)
        }
        val nameTime = fileNameTakenAtMs(fileName)
        if (nameTime != null && !isSuspiciousDate(nameTime)) {
            return ResolvedDate(nameTime, DateSource.FILE_NAME, fileName.hasTime)
        }
        if (modifiedAtMs != null && !isSuspiciousDate(modifiedAtMs)) {
            return ResolvedDate(modifiedAtMs, DateSource.MODIFIED, true)
        }
        return ResolvedDate(null, null, false)
    }

    fun fileNameTakenAtMs(fileName: FileNameMetadata): Long? {
        val local = fileName.localDateTime ?: return null
        // A gap has no valid instant; an overlap without an offset consistently uses its first occurrence.
        val offset = zone.rules.getValidOffsets(local).firstOrNull() ?: return null
        return local.toInstant(offset).toEpochMilli()
    }
}
