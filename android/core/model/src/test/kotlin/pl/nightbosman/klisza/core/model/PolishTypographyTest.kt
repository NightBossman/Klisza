package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class PolishTypographyTest {
    @Test fun singleLetterWordsStayWithTheNextWordAndFormattingIsIdempotent() {
        val text = PolishFormats.text("A potem i jutro, o świcie u ciebie w Kliszy z albumu a nie ze słowa.")
        assertEquals("A\u00a0potem i\u00a0jutro, o\u00a0świcie u\u00a0ciebie w\u00a0Kliszy z\u00a0albumu a\u00a0nie ze słowa.", text)
        assertEquals(text, PolishFormats.text(text))
        assertEquals("plik_a w\u00a0folderze\ni\u00a0następny", PolishFormats.text("plik_a w folderze\ni następny"))
    }

    @Test fun quotesEllipsesThousandsAndUnitsUsePolishTypography() {
        assertEquals("„Album” … 1\u00a0861 zdjęć, 312\u00a0MB i\u00a01,4\u00a0GB",
            PolishFormats.text("\"Album\" ... 1 861 zdjęć, 312 MB i 1,4 GB"))
        assertEquals("1\u00a0234\u00a0567", PolishFormats.text("1 234 567"))
        assertEquals("9\u00a0MB/s, 120\u00a0Hz", PolishFormats.text("9 MB/s, 120 Hz"))
        assertEquals("4 albumy, 200 pikseli", PolishFormats.text("4 albumy, 200 pikseli"))
    }

    @Test fun quantitiesDoNotDependOnSystemLocale() {
        assertEquals("1\u00a0861", PolishFormats.number().format(1861))
        assertEquals("1,4\u00a0GB", PolishFormats.quantity(1.4, "GB"))
        assertEquals("312\u00a0MB", PolishFormats.quantity(312, "MB"))
        assertEquals("1\u00a0234,56\u00a0MB/s", PolishFormats.quantity(1234.56, "MB/s", 2))
    }
}
