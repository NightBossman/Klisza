package pl.nightbosman.klisza.ciemnia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.work.ForegroundInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.MainActivity
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.model.PolishFormats

private const val PROGRESS_CHANNEL = "transfer_progress"
private const val BATCH_ID = "batchId"
private val entryClass = MainActivity::class.java.packageName + ".TransferNotificationEntry"

internal fun Intent.opensTransferHub() = component?.className == entryClass

internal class TransferNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun foreground(progress: BatchProgress): ForegroundInfo {
        manager.createNotificationChannel(NotificationChannel(PROGRESS_CHANNEL,
            context.getString(R.string.ciemnia_progress_channel), NotificationManager.IMPORTANCE_LOW))
        val pause = PendingIntent.getBroadcast(context, 0, Intent(context, TransferPauseReceiver::class.java)
            .setAction(progress.batchId).putExtra(BATCH_ID, progress.batchId), PendingIntent.FLAG_IMMUTABLE)
        val number = PolishFormats.number()
        val notification = Notification.Builder(context, PROGRESS_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_klisza)
            .setContentTitle(context.getString(R.string.ciemnia_progress_notification,
                number.format(progress.completed), number.format(progress.total)))
            .setContentIntent(openHub())
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.percent, false)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.ciemnia_transfer_pause), pause)
                .setAuthenticationRequired(true).build())
            .build()
        return ForegroundInfo(202, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun openHub(): PendingIntent {
        val intent = Intent().setClassName(context, entryClass)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }
}

class TransferPauseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val batchId = intent.getStringExtra(BATCH_ID) ?: return
        val work = (context.applicationContext as KliszaApplication).transferWork
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                work.pause(batchId)
            } finally {
                result.finish()
            }
        }
    }
}
