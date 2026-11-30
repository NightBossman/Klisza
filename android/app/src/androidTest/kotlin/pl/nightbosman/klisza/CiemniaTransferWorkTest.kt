package pl.nightbosman.klisza

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.ciemnia.TransferProgressNotification

class CiemniaTransferWorkTest {
    @Test fun foregroundProgressUsesDataSyncAndHidesDetailsOnTheLockScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val service = context.packageManager.getServiceInfo(
            ComponentName(context, "androidx.work.impl.foreground.SystemForegroundService"),
            PackageManager.ComponentInfoFlags.of(0))
        val progress = TransferProgressNotification(context).foreground(38)
        val notification = progress.notification
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(notification.channelId)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, service.foregroundServiceType)
        assertEquals(service.foregroundServiceType, progress.foregroundServiceType)
        assertEquals("transfer_progress", channel.id)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals(R.drawable.ic_stat_klisza, notification.smallIcon.resId)
        assertEquals(38, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertFalse(notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
    }
}
