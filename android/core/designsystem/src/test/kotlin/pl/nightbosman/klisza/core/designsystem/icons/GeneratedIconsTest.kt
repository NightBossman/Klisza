package pl.nightbosman.klisza.core.designsystem.icons

import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test

class GeneratedIconsTest {
    @Test
    fun vectorsAreCachedAndKeepTheBrandViewport() {
        assertSame(KliszaIcons.Ciemnia, KliszaIcons.Ciemnia)
        assertEquals(24f, KliszaIcons.Ciemnia.viewportWidth, 0f)
        assertEquals(24f, KliszaIcons.Ciemnia.viewportHeight, 0f)
        assertEquals(4, KliszaIcons.Ciemnia.root.size)
    }

    @Test
    fun toolbarAndBadgeStrokesUseTheDesignWeights() {
        for ((vector, width) in listOf(KliszaIcons.Ciemnia to 1.75f, KliszaBadgeIcons.Ciemnia to 2.25f)) {
            for (node in vector.root) {
                val path = node as VectorPath
                assertEquals(width, path.strokeLineWidth, 0f)
                assertEquals(StrokeCap.Round, path.strokeLineCap)
                assertEquals(StrokeJoin.Round, path.strokeLineJoin)
            }
        }
    }

    @Test
    fun selectedIconsHaveFillAndTheCheckRemainsACutout() {
        for (vector in listOf(KliszaIcons.HeartFilled, KliszaBadgeIcons.PlayFilled)) {
            assertNotNull((vector.root[0] as VectorPath).fill)
        }
        val selected = KliszaIcons.CircleCheckFilled
        assertEquals(1, selected.root.size)
        assertEquals(PathFillType.EvenOdd, (selected.root[0] as VectorPath).pathFillType)
    }
}
