package pl.nightbosman.klisza.core.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

enum class FileNameKind { OTHER, CAMERA, WHATSAPP, SCREENSHOT, SCREEN_RECORDING }

data class FileNameMetadata(
    val kind: FileNameKind = FileNameKind.OTHER,
    val localDateTime: LocalDateTime? = null,
    val hasTime: Boolean = false,
    val sourceApp: String? = null,
)

object FileNameParser {
    private val screenshot = Regex("^Screenshot_([0-9]{4}(?:-[0-9]{2}){5}-[0-9]{3})_(.+)\\.[A-Za-z0-9]+$")
    private val recording = Regex("^Screenrecorder-([0-9]{4}(?:-[0-9]{2}){5}-[0-9]{3}).*\\.[A-Za-z0-9]+$")
    private val camera = Regex("^(?:IMG|VID)_([0-9]{8}_[0-9]{6}).*\\.[A-Za-z0-9]+$")
    private val whatsapp = Regex("^(?:IMG|VID)-([0-9]{8})-WA[0-9]{4}.*\\.[A-Za-z0-9]+$")
    private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
    private val miuiTime = formatter("uuuu-MM-dd-HH-mm-ss-SSS")
    private val cameraTime = formatter("uuuuMMdd_HHmmss")
    private val day = formatter("uuuuMMdd")

    fun parse(displayName: String): FileNameMetadata {
        for (i in displayName.indices) {
            val c = displayName[i]
            if (c == '/' || c == '\\' || c.isISOControl()) return FileNameMetadata()
        }
        if (displayName.startsWith("Screenshot_")) {
            screenshot.matchEntire(displayName)?.let { match ->
                val time = parseTime(match.groupValues[1], miuiTime)
                return FileNameMetadata(FileNameKind.SCREENSHOT, time, time != null,
                    match.groupValues[2].takeIf { time != null && packageName.matches(it) })
            }
            return FileNameMetadata(FileNameKind.SCREENSHOT)
        }
        if (displayName.startsWith("Screenrecorder-")) {
            recording.matchEntire(displayName)?.let {
                val time = parseTime(it.groupValues[1], miuiTime)
                return FileNameMetadata(FileNameKind.SCREEN_RECORDING, time, time != null)
            }
            return FileNameMetadata()
        }
        if (displayName.length >= 4 && (displayName.startsWith("IMG") || displayName.startsWith("VID"))) {
            when (displayName[3]) {
                '_' -> camera.matchEntire(displayName)?.let {
                    val time = parseTime(it.groupValues[1], cameraTime)
                    return FileNameMetadata(FileNameKind.CAMERA, time, time != null)
                }
                '-' -> whatsapp.matchEntire(displayName)?.let {
                    val time = try { LocalDate.parse(it.groupValues[1], day).atTime(12, 0) }
                        catch (_: DateTimeParseException) { null }
                    return FileNameMetadata(FileNameKind.WHATSAPP, time)
                }
            }
        }
        return FileNameMetadata()
    }

    private fun formatter(pattern: String) = DateTimeFormatter.ofPattern(pattern, java.util.Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    private fun parseTime(value: String, formatter: DateTimeFormatter) =
        try { LocalDateTime.parse(value, formatter) } catch (_: DateTimeParseException) { null }
}
