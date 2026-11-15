package pl.nightbosman.klisza.benchmark

import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.regex.Pattern
import kotlin.math.roundToInt

private val tile = By.res(Pattern.compile("tile_.+"))

internal fun MacrobenchmarkScope.prepareGrid(columns: Int = 4) {
    listOf("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO").forEach { permission ->
        device.executeShellCommand("pm grant ${targetAppId()} android.permission.$permission")
    }
    killProcess()
    startActivityAndWait()
    // Compilation reset on Android 13 can clear the isolated application's onboarding.
    for (attempt in 0 until 120) {
        if (device.wait(Until.hasObject(tile), 500)) break
        val confirmations = device.findObjects(By.descStartsWith("Potwierdź ustawienie"))
        if (confirmations.any { !it.isChecked }) confirmations.filter { !it.isChecked }.forEach { it.click() }
        else device.findObject(By.text(Pattern.compile("Dalej|Pomiń|Przejdź do Zdjęć")))
            ?.takeIf { it.isEnabled }?.click()
    }
    awaitGrid()
    assertTrue("Index preparation must finish before timing", device.wait(Until.gone(By.res("photos_index_progress")), 60_000))
    if (gridColumns() != columns) {
        requireNotNull(device.findObject(By.desc("Menu"))).click()
        requireNotNull(device.wait(Until.findObject(By.text("Ustawienia")), 3000)).click()
        requireNotNull(device.wait(Until.findObject(By.text("Gęstość siatki")), 3000)).click()
        device.waitForIdle()
        val label = if (columns == 4) "4 kolumny" else "$columns kolumn"
        requireNotNull(device.wait(Until.findObject(By.text(label)), 3000)).click()
        device.waitForIdle()
        device.pressBack()
        awaitGrid()
    }
    device.waitForIdle()
    assertEquals("The measured grid must have the requested density", columns, gridColumns())
    awaitGridTransition()
}

internal fun MacrobenchmarkScope.awaitGrid() {
    assertTrue("The prepared grid must be visible", device.wait(Until.hasObject(tile), 30_000))
}

private fun MacrobenchmarkScope.awaitGridTransition() {
    assertTrue("The density transition must finish before the next gesture",
        device.wait(Until.gone(By.res("grid_zoom_transition")), 5000))
}

internal fun MacrobenchmarkScope.gridColumns(): Int {
    val width = requireNotNull(device.findObject(tile)).visibleBounds.width()
    val gap = (2 * InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density).toInt()
    return ((device.displayWidth + gap).toFloat() / (width + gap)).roundToInt()
}

internal fun MacrobenchmarkScope.swipeGrid(duration: Int = 1600) {
    device.executeShellCommand("input swipe 133 ${device.displayHeight - 313} 133 493 $duration")
}

internal fun MacrobenchmarkScope.dragFastScroll() {
    val configuration = Configurator.getInstance()
    val idleTimeout = configuration.waitForIdleTimeout
    // Waiting for accessibility silence can outlast the handle's 1.5 s visibility.
    configuration.setWaitForIdleTimeout(0)
    try {
        val handle = fastScrollBounds()
        device.executeShellCommand("input swipe ${handle.centerX()} ${handle.centerY()} ${handle.centerX()} ${device.displayHeight - 180} 3500")
        val bottom = fastScrollBounds()
        assertTrue("The held gesture must reach the lower track", bottom.centerY() > device.displayHeight * .7)
        device.executeShellCommand("input swipe ${bottom.centerX()} ${bottom.centerY()} ${bottom.centerX()} 160 3500")
        val top = fastScrollBounds()
        assertTrue("The reverse gesture must reach the upper track", top.centerY() < device.displayHeight * .3)
    } finally {
        configuration.setWaitForIdleTimeout(idleTimeout)
    }
}

private fun MacrobenchmarkScope.fastScrollBounds(): Rect {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val deadline = SystemClock.uptimeMillis() + 1000
    do {
        val root = automation.rootInActiveWindow
        if (root != null) try {
            check(root.packageName == targetAppId())
            findHandle(root)?.let { return it }
        } finally { root.recycle() }
        SystemClock.sleep(16)
    } while (SystemClock.uptimeMillis() < deadline)
    error("The fast scroll handle must be visible beside the grid")
}

private fun findHandle(node: AccessibilityNodeInfo): Rect? {
    // UI Automator's searches still traverse hundreds of tile nodes before the overlay.
    if (!node.refresh()) return null
    if (node.viewIdResourceName == "photos_content") return null
    if (node.viewIdResourceName == "photos_fast_scroll_handle") return Rect().also(node::getBoundsInScreen)
    for (index in node.childCount - 1 downTo 0) {
        val child = node.getChild(index) ?: continue
        try { findHandle(child)?.let { return it } } finally { child.recycle() }
    }
    return null
}

internal fun MacrobenchmarkScope.pinchGrid() {
    val grid = device.findObject(UiSelector().resourceId("photos_content"))
    for (columns in listOf(8, 12, 8, 4)) {
        if (columns > gridColumns()) assertTrue(grid.pinchIn(60, 40)) else assertTrue(grid.pinchOut(60, 40))
        device.waitForIdle()
        assertEquals("Each pinch must change exactly one density", columns, gridColumns())
        awaitGridTransition()
    }
}
