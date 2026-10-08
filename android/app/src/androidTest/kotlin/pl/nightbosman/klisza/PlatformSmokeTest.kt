package pl.nightbosman.klisza

import android.graphics.Paint
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.nightbosman.klisza.core.designsystem.R as DesignR

@RunWith(AndroidJUnit4::class)
class PlatformSmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun emptyComposeScreenStartsWithSeparateDebugIdentity() {
        compose.onRoot().assertExists()
        assertEquals("pl.nightbosman.klisza.debug", compose.activity.packageName)
        assertEquals("Klisza", compose.activity.getString(R.string.app_name))
    }

    @Test
    fun windowIsEdgeToEdgeAndRequests120Hz() {
        compose.runOnIdle {
            assertEquals(120f, compose.activity.window.attributes.preferredRefreshRate, 0.01f)
            val decor = compose.activity.window.decorView
            val content = decor.findViewById<android.view.View>(android.R.id.content)
            assertEquals(decor.height, content.height)
            assertEquals(decor.width, content.width)
        }
    }

    @Test
    fun bundledFontAndIconsLoadWithoutNetwork() {
        val resources = compose.activity.resources
        val paint = Paint().apply { typeface = resources.getFont(DesignR.font.instrument_sans) }
        "ąćęłńóśźżĄĆĘŁŃÓŚŹŻ".forEach { assertTrue(paint.hasGlyph(it.toString())) }
        assertNotNull(resources.getDrawable(R.mipmap.ic_launcher, compose.activity.theme))
        assertNotNull(resources.getDrawable(R.drawable.ic_stat_klisza, compose.activity.theme))
    }
}
