package pl.nightbosman.klisza.core.model

import java.util.Locale

enum class FolderNameError { EMPTY, INVALID_CHARACTERS, RESERVED, INVALID_ENDING, TOO_LONG }

private val reservedFolderNames = setOf("CON", "PRN", "AUX", "NUL") +
    listOf("COM", "LPT").flatMap { prefix -> "123456789¹²³".map { digit -> "$prefix$digit" } }

fun visibleFolderName(name: String): String = if (name.startsWith('.')) "_$name" else name

data class FileNameParts(val base: String, val extension: String) {
    fun renamed(base: String): String = visibleFolderName(base) + extension

    fun error(base: String): FolderNameError? =
        folderNameError(visibleFolderName(base)) ?: folderNameError(renamed(base))

    companion object {
        fun from(name: String): FileNameParts {
            val dot = name.lastIndexOf('.')
            return if (dot > 0 && dot < name.lastIndex) FileNameParts(name.take(dot), name.substring(dot))
                else FileNameParts(name, "")
        }
    }
}

fun folderNameError(name: String): FolderNameError? = when {
    name.isBlank() -> FolderNameError.EMPTY
    name.any { it.code < 32 || it == '\u007f' || it in "<>:\"/\\|?*" } -> FolderNameError.INVALID_CHARACTERS
    name.endsWith(' ') || name.endsWith('.') -> FolderNameError.INVALID_ENDING
    name.substringBefore('.').trimEnd().uppercase(Locale.ROOT) in reservedFolderNames -> FolderNameError.RESERVED
    name.toByteArray().size > 255 -> FolderNameError.TOO_LONG
    else -> null
}
