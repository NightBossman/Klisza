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
    private val earliest = LocalDate.of(1990, 1, 2).atStartOfDay(zone).toInstant()
    private val latest = now.plus(Duration.ofDays(1))

    fun isSuspiciousDate(value: Long): Boolean = Instant.ofEpochMilli(value).let { it < earliest || it > latest }

    fun resolve(exifTakenAtMs: Long? = null, mediaStoreTakenAtMs: Long? = null,
        fileName: FileNameMetadata = FileNameMetadata(), modifiedAtMs: Long? = null): ResolvedDate {
        val storeTime = mediaStoreTakenAtMs?.let { value ->
            // A whole-second UTC value keeps its DST occurrence; only missing precision comes from the name.
            if (!isSuspiciousDate(value) && fileName.kind == FileNameKind.SCREENSHOT && value % 1000L == 0L)
                value + (fileName.localDateTime?.nano ?: 0) / 1_000_000 else value
        }
        val candidates = listOf(
            Triple(exifTakenAtMs, DateSource.EXIF, true),
            Triple(storeTime, DateSource.MEDIA_STORE, true),
            Triple(fileNameTakenAtMs(fileName), DateSource.FILE_NAME, fileName.hasTime),
            Triple(modifiedAtMs, DateSource.MODIFIED, true),
        )
        val chosen = candidates.firstOrNull { it.first?.let { value -> !isSuspiciousDate(value) } == true }
        return if (chosen == null) ResolvedDate(null, null, false)
            else ResolvedDate(chosen.first, chosen.second, chosen.third)
    }

    fun fileNameTakenAtMs(fileName: FileNameMetadata): Long? {
        val local = fileName.localDateTime ?: return null
        // A gap has no valid instant; an overlap without an offset consistently uses its first occurrence.
        val offset = zone.rules.getValidOffsets(local).firstOrNull() ?: return null
        return local.toInstant(offset).toEpochMilli()
    }
}
