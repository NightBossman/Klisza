package pl.nightbosman.klisza

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.SystemClock
import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.ciemnia.BatchProgress
import pl.nightbosman.klisza.ciemnia.TransferNotifications
import pl.nightbosman.klisza.ciemnia.TransferNotificationChannel
import pl.nightbosman.klisza.ciemnia.availabilityReceiverId
import pl.nightbosman.klisza.ciemnia.opensTransferHub
import pl.nightbosman.klisza.core.transfer.ErrorCode

class CiemniaTransferWorkTest {
    @Test fun foregroundProgressUsesDataSyncAndHidesDetailsOnTheLockScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val service = context.packageManager.getServiceInfo(
            ComponentName(context, "androidx.work.impl.foreground.SystemForegroundService"),
            PackageManager.ComponentInfoFlags.of(0))
        val progress = TransferNotifications(context).foreground(BatchProgress("test-batch", 2, 6, 38))
        val notification = progress.notification
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(notification.channelId)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, service.foregroundServiceType)
        assertEquals(service.foregroundServiceType, progress.foregroundServiceType)
        assertEquals("transfer_progress", channel.id)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals(R.drawable.ic_stat_klisza, notification.smallIcon.resId)
        assertEquals(38, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertTrue(notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString().endsWith("2/6"))
        assertEquals(context.getString(R.string.ciemnia_transfer_pause), notification.actions.single().title.toString())
        assertTrue(notification.actions.single().isAuthenticationRequired)
        assertFalse(notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
    }

    @Test fun transferResultsAndOptInAvailabilityUsePrivateChannelsAndProtectedActions() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val notifications = TransferNotifications(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val batch = "notification-test"
        try {
            notifications.createChannels()
            val importance = listOf(NotificationManager.IMPORTANCE_LOW, NotificationManager.IMPORTANCE_DEFAULT,
                NotificationManager.IMPORTANCE_HIGH, NotificationManager.IMPORTANCE_LOW)
            for ((channel, priority) in TransferNotificationChannel.entries.zip(importance)) {
                assertEquals(priority, manager.getNotificationChannel(channel.id).importance)
                assertEquals(channel.id, notifications.settingsIntent(channel).getStringExtra(Settings.EXTRA_CHANNEL_ID))
            }
            assertFalse(notifications.available("receiver", 3))
            notifications.setAvailabilityEnabled(true)
            assertTrue(TransferNotifications(context).availabilityEnabled.value)
            assertTrue(notifications.available("receiver", 3))
            notifications.completed(batch, "Demo-PC", 2, 1_000_000)
            notifications.failed(batch, ErrorCode.N4, terminal = false)

            val channels = setOf("transfer_done", "transfer_errors", "ciemnia_available")
            val deadline = SystemClock.elapsedRealtime() + 5_000
            var active = manager.activeNotifications.filter { it.notification.channelId in channels }
            while (active.size < 3 && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(50)
                active = manager.activeNotifications.filter { it.notification.channelId in channels }
            }
            val byChannel = active.associate { it.notification.channelId to it.notification }
            assertEquals(channels, byChannel.keys)
            byChannel.values.forEach { notification ->
                assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
                assertNull(notification.getLargeIcon())
                assertTrue(notification.actions.single().isAuthenticationRequired)
                assertTrue(notification.actions.single().actionIntent.isActivity)
            }
            val done = byChannel.getValue("transfer_done")
            assertTrue(done.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("2 elementy (1\u00a0MB)"))
            assertEquals(context.getString(R.string.ciemnia_open_hub), done.actions.single().title.toString())
            val error = byChannel.getValue("transfer_errors")
            assertTrue(error.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("(N4)"))
            val available = byChannel.getValue("ciemnia_available")
            assertEquals(context.getString(R.string.ciemnia_queue_send), available.actions.single().title.toString())

            val exported = Intent(context, MainActivity::class.java).setAction("sendFromAvailability")
                .putExtra("receiverId", "untrusted")
            assertFalse(exported.opensTransferHub())
            assertNull(exported.availabilityReceiverId())
            val alias = Intent().setClassName(context, MainActivity::class.java.packageName + ".TransferNotificationEntry")
            assertTrue(alias.opensTransferHub())
            assertFalse(requireNotNull(alias.resolveActivityInfo(context.packageManager, 0)).exported)
        } finally {
            notifications.setAvailabilityEnabled(false)
            manager.activeNotifications.filter { it.tag == batch }.forEach { manager.cancel(it.tag, it.id) }
        }
    }
}
