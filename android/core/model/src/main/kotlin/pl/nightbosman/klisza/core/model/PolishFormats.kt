package pl.nightbosman.klisza.core.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object PolishFormats {
    val locale: Locale = Locale.forLanguageTag("pl-PL")
    private val quotes = Regex("\"([^\"\\n]+)\"")
    private val singleLetterWord = Regex("(?<![\\p{L}\\p{N}_])([aAiIoOuUwWzZ]) +(?=\\S)")
    private val thousands = Regex("(?<=\\d)[ \\u202f](?=\\d{3}(?:\\D|$))")
    private val units = Regex("(?<=\\d) +(?=(?:B|kB|KB|MB|GB|TB|px|dp|sp|ms|s|min|h|Hz|%)(?:/s)?(?![\\p{L}\\p{N}_]))")
    private val dateCache = ConcurrentHashMap<String, DateTimeFormatter>()
    private val decimalFormat = ThreadLocal.withInitial { createNumberFormat() }
    private val numberFormat = ThreadLocal.withInitial { createNumberFormat() }

    private fun createNumberFormat(): DecimalFormat = (NumberFormat.getNumberInstance(locale) as DecimalFormat).apply {
        decimalFormatSymbols = DecimalFormatSymbols(locale).apply { groupingSeparator = '\u00a0' }
    }

    fun number(): NumberFormat = numberFormat.get()!!.apply { maximumFractionDigits = 3 }

    fun number(maxFractionDigits: Int): NumberFormat = createNumberFormat().apply { maximumFractionDigits = maxFractionDigits }

    fun quantity(value: Number, unit: String, fractionDigits: Int = 1): String {
        require(fractionDigits in 0..3)
        val format = decimalFormat.get()!!
        format.maximumFractionDigits = fractionDigits
        return format.format(value) + "\u00a0" + unit
    }

    fun bytes(value: Long): String = when {
        value >= 1_000_000_000 -> quantity(value / 1_000_000_000.0, "GB")
        value >= 1_000_000 -> quantity(value / 1_000_000.0, "MB")
        value >= 1_000 -> quantity(value / 1_000.0, "KB")
        else -> quantity(value, "B", 0)
    }

    fun text(value: String): String {
        var result = if ("..." in value) value.replace("...", "…") else value
        if ('"' in result) result = result.replace(quotes, "„$1”")
        if (' ' in result || '\u202f' in result) {
            result = result.replace(singleLetterWord, "$1\u00a0")
                .replace(thousands, "\u00a0")
                .replace(units, "\u00a0")
        }
        return result
    }

    fun date(pattern: String): DateTimeFormatter =
        dateCache.computeIfAbsent(pattern) { DateTimeFormatter.ofPattern(it, locale) }

    fun dateTitle(pattern: String, value: java.time.LocalDate): String =
        date(pattern).format(value).replaceFirstChar { it.titlecase(locale) }
}
