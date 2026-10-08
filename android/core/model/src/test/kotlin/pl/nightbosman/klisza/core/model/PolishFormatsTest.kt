package pl.nightbosman.klisza.core.model

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class PolishFormatsTest {
    @Test
    fun formattingDoesNotFollowTheDeviceLanguage() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("1,5", PolishFormats.number().format(1.5))
            assertEquals("8 października 2026", PolishFormats.date("d MMMM uuuu").format(LocalDate.of(2026, 10, 8)))
        } finally {
            Locale.setDefault(original)
        }
    }
}
