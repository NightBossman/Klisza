package pl.nightbosman.klisza.ciemnia

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceNameTest {
    @Test
    fun retailNameWinsOverModelCodeAndUserNameOnlyWhenItIsNotTheCode() {
        assertEquals("POCO X3 Pro", chooseDeviceName(" POCO X3 Pro ", "M2102J20SG", "Xiaomi", "M2102J20SG"))
        assertEquals("Telefon Łukasza", chooseDeviceName(null, "Telefon Łukasza", "Xiaomi", "M2102J20SG"))
        assertEquals("Xiaomi M2102J20SG", chooseDeviceName(null, "M2102J20SG", "Xiaomi", "M2102J20SG"))
        assertEquals("Xiaomi M2102J20SG", chooseDeviceName("", "xiaomi m2102j20sg", "Xiaomi", "M2102J20SG"))
        assertEquals("Google Pixel 8", chooseDeviceName(null, null, "Google", "Pixel 8"))
        assertEquals("Google Pixel 8", chooseDeviceName(null, "Pixel 8", "Google", "Pixel 8"))
        assertEquals("Google", chooseDeviceName("\u0000", null, "Google", "Google"))
        assertEquals("Android", chooseDeviceName(null, " ", "", ""))
        assertEquals(80, chooseDeviceName("a".repeat(200), null, "", "").length)
    }
}
