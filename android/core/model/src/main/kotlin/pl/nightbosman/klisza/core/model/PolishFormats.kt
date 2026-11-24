package pl.nightbosman.klisza.core.model

import java.text.NumberFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.util.Locale

object PolishFormats {
    val locale: Locale = Locale.forLanguageTag("pl-PL")
    private val quotes = Regex("\"([^\"\\n]+)\"")
    private val singleLetterWord = Regex("(?<![\\p{L}\\p{N}_])([aAiIoOuUwWzZ]) +(?=\\S)")
    private val thousands = Regex("(?<=\\d)[ \\u202f](?=\\d{3}(?:\\D|$))")
    private val units = Regex("(?<=\\d) +(?=(?:B|kB|KB|MB|GB|TB|px|dp|sp|ms|s|min|h|Hz|%)(?:/s)?(?![\\p{L}\\p{N}_]))")

    fun number(): NumberFormat = (NumberFormat.getNumberInstance(locale) as DecimalFormat).apply {
        decimalFormatSymbols = DecimalFormatSymbols(locale).apply { groupingSeparator = '\u00a0' }
    }

    fun quantity(value: Number, unit: String, fractionDigits: Int = 1): String {
        require(fractionDigits in 0..3)
        return number().apply { maximumFractionDigits = fractionDigits }.format(value) + "\u00a0" + unit
    }

    fun bytes(value: Long): String = when {
        value >= 1_000_000_000 -> quantity(value / 1_000_000_000.0, "GB")
        value >= 1_000_000 -> quantity(value / 1_000_000.0, "MB")
        value >= 1_000 -> quantity(value / 1_000.0, "KB")
        else -> quantity(value, "B", 0)
    }

    fun text(value: String): String = value.replace("...", "…")
        .replace(quotes, "„$1”")
        .replace(singleLetterWord, "$1\u00a0")
        .replace(thousands, "\u00a0")
        .replace(units, "\u00a0")

    fun date(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, locale)

    fun dateTitle(pattern: String, value: java.time.LocalDate): String =
        date(pattern).format(value).replaceFirstChar { it.titlecase(locale) }
}
