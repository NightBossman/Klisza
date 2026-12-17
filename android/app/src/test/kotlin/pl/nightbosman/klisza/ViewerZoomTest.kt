package pl.nightbosman.klisza

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.nightbosman.klisza.viewer.ViewerTransform
import pl.nightbosman.klisza.viewer.doubleTapZoomScale
import pl.nightbosman.klisza.viewer.fittedViewerImage

class ViewerZoomTest {
    private val viewport = Rect(0f, 0f, 1000f, 1600f)
    private val fitted = fittedViewerImage(viewport, 8000, 6400)

    @Test fun zoomKeepsTheTappedPointWhenTheImageCanCoverTheViewport() {
        val focus = Offset(650f, 700f)
        val zoom = ViewerTransform().around(fitted, viewport, focus, 3f, Offset.Zero)
        val frame = zoom.frame(fitted)
        assertEquals((focus.x - fitted.left) / fitted.width, (focus.x - frame.left) / frame.width, .001f)
        assertEquals((focus.y - fitted.top) / fitted.height, (focus.y - frame.top) / frame.height, .001f)
    }

    @Test fun panningStopsAtTheImageEdgeAndResetCentersBothAxes() {
        val zoom = ViewerTransform().around(fitted, viewport, viewport.center, 2f, Offset(900f, -900f))
        assertEquals(500f, zoom.offset.x, .001f)
        assertEquals(0f, zoom.offset.y, .001f)
        assertEquals(ViewerTransform(), zoom.around(fitted, viewport, viewport.center, 1f, Offset.Zero))
    }

    @Test fun doubleTapFillsViewportForVeryTallOrWideImagesAndClampsToMax() {
        assertEquals(2.5f, doubleTapZoomScale(fitted, viewport, zoomed = false), .001f)
        assertEquals(1f, doubleTapZoomScale(fitted, viewport, zoomed = true), .001f)
        val tall = fittedViewerImage(viewport, 1000, 6400)
        assertEquals(4f, doubleTapZoomScale(tall, viewport, zoomed = false), .001f)
        val extreme = fittedViewerImage(viewport, 100, 10000)
        assertEquals(8f, doubleTapZoomScale(extreme, viewport, zoomed = false), .001f)
    }
}
