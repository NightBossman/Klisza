package pl.nightbosman.klisza.core.model

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object ExifDateParser {
    private val time = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss", java.util.Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)
    private val offset = Regex("[+-][0-9]{2}:[0-9]{2}")

    fun parse(dateTimeOriginal: String?, offsetTimeOriginal: String? = null,
        subSecTimeOriginal: String? = null, zone: ZoneId): Long? {
        if (dateTimeOriginal == null) return null
        return try {
            val local = LocalDateTime.parse(dateTimeOriginal.trim(), time)
            val fraction = subSecTimeOriginal?.trim()?.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
                ?.take(3)?.padEnd(3, '0')?.toInt() ?: 0
            val offsetText = offsetTimeOriginal?.trim()?.takeIf { it.isNotEmpty() }
            val explicit = offsetText?.let {
                if (!offset.matches(it)) return null
                ZoneOffset.of(it)
            }
            val resolvedOffset = explicit ?: zone.rules.getValidOffsets(local).firstOrNull() ?: return null
            local.withNano(fraction * 1_000_000).toInstant(resolvedOffset).toEpochMilli()
        } catch (_: DateTimeException) { null }
    }
}
