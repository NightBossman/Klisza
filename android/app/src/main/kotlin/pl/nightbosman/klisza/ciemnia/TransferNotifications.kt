package pl.nightbosman.klisza.ciemnia

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.provider.Settings
import androidx.work.ForegroundInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.MainActivity
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.transfer.ErrorCode

private const val OPEN_HUB = "openTransferHub"
private const val SEND = "sendFromAvailability"
private const val RECEIVER_ID = "receiverId"
private const val AVAILABILITY_ENABLED = "availabilityEnabled"
private const val PERMISSION_REQUESTED = "permissionRequested"
private const val FOREGROUND_ID = 202
private const val DONE_ID = 203
private const val ERROR_ID = 204
private const val AVAILABLE_ID = 205
private val entryClass = MainActivity::class.java.packageName + ".TransferNotificationEntry"

internal fun Intent.opensTransferHub() = component?.className == entryClass
internal fun Intent.availabilityReceiverId(): String? =
    getStringExtra(RECEIVER_ID).takeIf { opensTransferHub() && action == SEND }

internal enum class TransferNotificationChannel(val id: String, val label: Int, val importance: Int) {
    PROGRESS("transfer_progress", R.string.ciemnia_progress_channel, NotificationManager.IMPORTANCE_LOW),
    DONE("transfer_done", R.string.ciemnia_done_channel, NotificationManager.IMPORTANCE_DEFAULT),
    ERRORS("transfer_errors", R.string.ciemnia_errors_channel, NotificationManager.IMPORTANCE_HIGH),
    AVAILABLE("ciemnia_available", R.string.ciemnia_available_channel, NotificationManager.IMPORTANCE_LOW),
}

internal class TransferNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val polishResources by lazy {
        context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            setLocale(PolishFormats.locale)
        }).resources
    }
    private val preferences = context.getSharedPreferences("transfer-notifications", Context.MODE_PRIVATE)
    private val enabled = MutableStateFlow(preferences.getBoolean(AVAILABILITY_ENABLED, false))
    val availabilityEnabled = enabled.asStateFlow()

    fun setAvailabilityEnabled(value: Boolean) {
        preferences.edit().putBoolean(AVAILABILITY_ENABLED, value).apply()
        enabled.value = value
        if (!value) clearAvailability()
    }

    @Synchronized
    fun markFirstPermissionRequest(): Boolean {
        if (hasPermission() || preferences.getBoolean(PERMISSION_REQUESTED, false)) return false
        preferences.edit().putBoolean(PERMISSION_REQUESTED, true).apply()
        return true
    }

    fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private val channelsCreated by lazy {
        manager.createNotificationChannels(TransferNotificationChannel.entries.map { channel ->
            NotificationChannel(channel.id, context.getString(channel.label), channel.importance)
        })
    }

    fun createChannels() { channelsCreated }

    fun settingsIntent(channel: TransferNotificationChannel) = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, channel.id)

    private fun builder(channel: TransferNotificationChannel) = Notification.Builder(context, channel.id)
        .setSmallIcon(R.drawable.ic_stat_klisza).setVisibility(Notification.VISIBILITY_PRIVATE)

    fun foreground(progress: BatchProgress): ForegroundInfo {
        createChannels()
        val pause = PendingIntent.getBroadcast(context, 0, Intent(context, TransferPauseReceiver::class.java)
            .setAction(progress.batchId), PendingIntent.FLAG_IMMUTABLE)
        val number = PolishFormats.number()
        val notification = builder(TransferNotificationChannel.PROGRESS)
            .setContentTitle(context.getString(R.string.ciemnia_progress_notification,
                number.format(progress.completed), number.format(progress.total)))
            .setContentIntent(hubIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.percent, false)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.ciemnia_transfer_pause), pause)
                .setAuthenticationRequired(true).build())
            .build()
        return ForegroundInfo(FOREGROUND_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    fun completed(batchId: String, computer: String, count: Int, bytes: Long) {
        if (count == 0) return
        val message = polishResources.getQuantityString(R.plurals.ciemnia_done_notification, count, computer,
            PolishFormats.number().format(count), PolishFormats.bytes(bytes))
        post(batchId, DONE_ID, TransferNotificationChannel.DONE, message)
    }

    fun failed(batchId: String, code: ErrorCode, terminal: Boolean) {
        val heading = if (terminal) R.string.ciemnia_errors_channel else R.string.ciemnia_transfer_stalled
        post(batchId, ERROR_ID, TransferNotificationChannel.ERRORS, context.getString(code.transferMessage()),
            title = context.getString(heading))
    }

    fun clearError(batchId: String) = manager.cancel(batchId, ERROR_ID)

    fun available(receiverId: String, count: Int): Boolean {
        if (!availabilityEnabled.value || count == 0) return false
        val message = polishResources.getQuantityString(R.plurals.ciemnia_available_notification, count,
            PolishFormats.number().format(count))
        return post(null, AVAILABLE_ID, TransferNotificationChannel.AVAILABLE, message,
            action = hubIntent(receiverId), actionLabel = R.string.ciemnia_queue_send)
    }

    fun clearAvailability() = manager.cancel(AVAILABLE_ID)

    private fun post(tag: String?, id: Int, channel: TransferNotificationChannel, text: String,
        title: String = context.getString(channel.label), action: PendingIntent = hubIntent(),
        actionLabel: Int = R.string.ciemnia_open_hub): Boolean {
        if (!hasPermission() || !manager.areNotificationsEnabled()) return false
        createChannels()
        if (manager.getNotificationChannel(channel.id)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val notification = builder(channel).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(hubIntent()).setAutoCancel(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, context.getString(actionLabel), action)
                .setAuthenticationRequired(true).build())
            .build()
        return try {
            manager.notify(tag, id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun hubIntent(receiverId: String? = null): PendingIntent {
        val intent = Intent(if (receiverId == null) OPEN_HUB else SEND).setClassName(context, entryClass)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (receiverId != null) {
            intent.identifier = receiverId
            intent.putExtra(RECEIVER_ID, receiverId)
        }
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }
}

class TransferPauseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val batchId = intent.action ?: return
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
