package pl.nightbosman.klisza.core.model

import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

object PolishFormats {
    val locale: Locale = Locale.forLanguageTag("pl-PL")

    fun number(): NumberFormat = NumberFormat.getNumberInstance(locale)

    fun date(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, locale)
}
