package pl.nightbosman.klisza

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.TrashExpiryItem

class TrashNotificationsTest {
    @Test fun warningCombinesItemsAndUsesPrivateVisibilityAndProtectedActions() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val notifications = TrashNotifications(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val item = TrashExpiryItem("public", ".Klisza/Kosz-debug/public.jpg", 0,
            isExpiryHeld = false, isPrivate = false, sizeBytes = 120)
        try {
            notifications.update(TrashExpiryWindow(listOf(item, item.copy(mediaId = "secret", isPrivate = true)), 1, null))
            val until = SystemClock.elapsedRealtime() + 5_000
            var active = manager.activeNotifications.singleOrNull { it.notification.channelId == "trash" }
            while (active == null && SystemClock.elapsedRealtime() < until) {
                SystemClock.sleep(50)
                active = manager.activeNotifications.singleOrNull { it.notification.channelId == "trash" }
            }
            val notification = requireNotNull(active).notification
            assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
            assertEquals(R.drawable.ic_stat_klisza, notification.smallIcon.resId)
            assertNull(notification.getLargeIcon())
            val body = notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
            assertTrue(body.contains("240"))
            assertTrue(body.contains("wstrzymano"))
            assertFalse(body.contains("secret"))
            assertEquals(listOf(R.string.trash_open, R.string.trash_restore_all).map(context::getString),
                notification.actions.map { it.title.toString() })
            assertTrue(notification.actions[1].isAuthenticationRequired)
            assertNull(Intent(context, MainActivity::class.java).setAction("RESTORE").trashNotificationAction())
            val alias = Intent("RESTORE").setClassName(context, "${MainActivity::class.java.packageName}.TrashNotificationEntry")
            assertEquals(TrashNotificationAction.RESTORE, alias.trashNotificationAction())
            assertFalse(requireNotNull(alias.resolveActivityInfo(context.packageManager, 0)).exported)
        } finally {
            notifications.clear()
        }
    }
}
