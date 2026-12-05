package pl.nightbosman.klisza

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.*

class TileBadgesScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val density = mutableStateOf(GridDensity.COLS_4)
    private val sparse = mutableStateOf(false)
    private val theme = mutableStateOf(ThemeMode.LIGHT)
    private val base = GridMediaItem("demo", "demo", 1, "demo.png", "demo.png", MediaType.IMAGE, 1, 1, 1, null, null)
    private val rows = listOf(base.copy(isFavorite = true, isOnPc = true), base.copy(mediaType = MediaType.VIDEO, durationMs = 42_000),
        base.copy(isAnimated = true), base.copy(isMotionPhoto = true), base.copy(isHdr = true),
        base.copy(mimeType = "image/x-adobe-dng"), base).mapIndexed { index, item -> item.copy(mediaId = "demo-$index") }
    private fun render() {
        compose.runOnUiThread { compose.activity.setContent {
            val physical = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(physical.density, 2f), LocalKliszaAnimationsEnabled provides false) {
                KliszaTheme(theme.value) { Surface {
                    MediaGrid(rows, true, { Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) } },
                        {}, density = density.value, sparseBadges = sparse.value)
                } }
            }
        } }
    }
    @Test fun sparseSettingPreservesSpecialTypesFavoritesAndConfirmedPcAndFullDescriptions() {
        render()
        compose.onNodeWithTag("tile_demo-0").assertContentDescriptionEquals("Zdjęcie, demo.png, Bez daty, ulubiony, na PC")
        compose.onNodeWithTag("tile_demo-1").assertContentDescriptionEquals("Film, demo.png, 0:42, Bez daty")
        compose.runOnIdle { sparse.value = true }
        compose.onNodeWithTag("tile_demo-0").assert(SemanticsMatcher.expectValue(TileBadgeDescription, "FAVORITE,ON_PC"))
        compose.onNodeWithTag("tile_demo-6").assert(SemanticsMatcher.expectValue(TileBadgeDescription, ""))
        listOf("VIDEO", "ANIMATION", "MOTION_PHOTO", "HDR", "RAW").forEachIndexed { index, badge ->
            compose.onNodeWithTag("tile_demo-${index + 1}").assert(SemanticsMatcher.expectValue(TileBadgeDescription, badge))
        }
    }
    @Test fun typeBadgeSitsBottomLeftWithAHaloAndTheCornersStayUndarkened() {
        render()
        val tile = compose.onNodeWithTag("tile_demo-1").captureToImage().asAndroidBitmap()
        fun luminance(x: Int, y: Int) = tile.getPixel(x, y).let { (android.graphics.Color.red(it) + android.graphics.Color.green(it) + android.graphics.Color.blue(it)) / 3 }
        val w = tile.width
        val h = tile.height
        assertTrue("bottom-right corner must stay white", luminance(w - 2, h - 2) > 245)
        assertTrue("top corners must stay white", luminance(1, 1) > 245 && luminance(w - 2, 1) > 245)
        val left = (h * 3 / 4 until h).flatMap { y -> (0 until w / 2).map { x -> luminance(x, y) } }
        val right = (h * 3 / 4 until h).flatMap { y -> (w * 85 / 100 until w).map { x -> luminance(x, y) } }
        assertTrue("the halo darkens pixels next to the badge", left.min() < 200)
        assertTrue("the bottom-right corner has no badge", right.min() > 245)
    }

    @Test fun everyTileHasTheSameSquareEdgeAtEachDensity() {
        render()
        for (level in GridDensity.entries) {
            compose.runOnIdle { density.value = level }
            compose.waitForIdle()
            val sizes = rows.indices.map { compose.onNodeWithTag("tile_demo-$it").fetchSemanticsNode().size }
            assertEquals("$level: $sizes", 1, sizes.toSet().size)
            assertEquals(sizes.first().width, sizes.first().height)
        }
    }

    @Test fun allDensitiesAndThemesRenderAtTwoHundredPercentOnWhiteImages() {
        render()
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (level in GridDensity.entries) {
            compose.runOnIdle { density.value = level; theme.value = mode }
            compose.waitForIdle()
            val output = File(compose.activity.cacheDir, "c5-badges-${mode.name}-${level.columns}.png")
            output.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
