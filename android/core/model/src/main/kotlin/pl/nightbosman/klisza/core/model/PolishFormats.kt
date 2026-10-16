package pl.nightbosman.klisza.core.model

import java.text.NumberFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.util.Locale

object PolishFormats {
    val locale: Locale = Locale.forLanguageTag("pl-PL")

    fun number(): NumberFormat = (NumberFormat.getNumberInstance(locale) as DecimalFormat).apply {
        decimalFormatSymbols = DecimalFormatSymbols(locale).apply { groupingSeparator = '\u00a0' }
    }

    fun quantity(value: Number, unit: String, fractionDigits: Int = 1): String {
        require(fractionDigits in 0..3)
        return number().apply { maximumFractionDigits = fractionDigits }.format(value) + "\u00a0" + unit
    }

    fun text(value: String): String = value.replace("...", "…")
        .replace(Regex("\"([^\"\\n]+)\""), "„$1”")
        .replace(Regex("(?<![\\p{L}\\p{N}_])([aAiIoOuUwWzZ]) +(?=\\S)"), "$1\u00a0")
        .replace(Regex("(?<=\\d)[ \\u202f](?=\\d{3}(?:\\D|$))"), "\u00a0")
        .replace(Regex("(?<=\\d) +(?=(?:B|kB|KB|MB|GB|TB|px|dp|sp|ms|s|min|h|Hz|%)(?:/s)?(?![\\p{L}\\p{N}_]))"), "\u00a0")

    fun date(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, locale)
}
