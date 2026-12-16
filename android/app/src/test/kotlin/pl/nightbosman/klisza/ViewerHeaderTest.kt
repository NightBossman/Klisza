package pl.nightbosman.klisza

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.nightbosman.klisza.viewer.ViewerSource
import pl.nightbosman.klisza.viewer.viewerDate
import pl.nightbosman.klisza.viewer.viewerSource

class ViewerHeaderTest {
    @Test fun dateUsesThePolishLocalDayAndOmitsAnUnknownTime() {
        val time = Instant.parse("2026-10-02T22:50:00Z").toEpochMilli()
        val zone = ZoneId.of("Europe/Warsaw")
        assertEquals("Sobota, 3 października 2026" to "00:50", viewerDate(time, true, zone, "EEEE, d MMMM yyyy", "HH:mm"))
        assertEquals("Sobota, 3 października 2026" to null, viewerDate(time, false, zone, "EEEE, d MMMM yyyy", "HH:mm"))
    }

    @Test fun sourceUsesTheScreenshotPackageAndNeverDisplaysAnUnresolvedPackageAsALabel() {
        val screenshot = "Screenshot_2026-09-12-11-20-37-100_com.instagram.android.jpg"
        assertEquals(ViewerSource(R.string.viewer_source_screenshot_app, "Instagram"),
            viewerSource("Pictures/Screenshots/$screenshot", screenshot, "com.instagram.android", "Instagram"))
        assertEquals(ViewerSource(R.string.viewer_source_screenshot),
            viewerSource("Pictures/Screenshots/Screenshot_bad.jpg", "Screenshot_bad.jpg", null, null))
        assertEquals(ViewerSource(R.string.viewer_source_camera),
            viewerSource("DCIM/Camera/demo.jpg", "demo.jpg", null, null))
        assertEquals(ViewerSource(R.string.viewer_source_download, "Chrome"),
            viewerSource("Download/demo.jpg", "demo.jpg", "com.android.chrome", "Chrome"))
        assertEquals(ViewerSource(R.string.viewer_source_download, "WhatsApp"),
            viewerSource("Pictures/demo.jpg", "demo.jpg", "com.whatsapp", "WhatsApp"))
        // An app's photos and videos share one wording, wherever the app puts each of them.
        assertEquals(viewerSource("Download/demo.mp4", "demo.mp4", "com.reddit.frontpage", "Reddit"),
            viewerSource("Pictures/Reddit/demo.jpg", "demo.jpg", "com.reddit.frontpage", "Reddit"))
        assertNull(viewerSource("Pictures/demo.jpg", "demo.jpg", "demo.unknown", "demo.unknown"))
    }
}
