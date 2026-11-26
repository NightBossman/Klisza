package pl.nightbosman.klisza

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton
import pl.nightbosman.klisza.core.designsystem.polishStringResource
import pl.nightbosman.klisza.core.model.PolishFormats

internal enum class TrashNotificationAction { OPEN, RESTORE }

private const val CHANNEL = "trash"
private const val NOTIFICATION_ID = 201
private val entryClass = MainActivity::class.java.name.substringBeforeLast('.') + ".TrashNotificationEntry"

internal fun Intent.trashNotificationAction(): TrashNotificationAction? =
    if (component?.className == entryClass) TrashNotificationAction.entries.find { it.name == action } else null

@Composable
internal fun TrashNotificationSettingsButton() {
    val context = LocalContext.current
    val notifications = remember(context) { TrashNotifications(context) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { requested = true }
    KliszaTextButton({
        notifications.createChannel()
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            if (!requested) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        } else context.startActivity(notifications.settingsIntent())
    }) { Text(polishStringResource(R.string.trash_notification_settings)) }
}

internal class TrashNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.albums_trash),
            NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun settingsIntent() = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)

    fun clear() { manager.cancel(NOTIFICATION_ID) }

    fun update(window: TrashExpiryWindow) {
        if (window.upcoming.isEmpty()) {
            clear()
            return
        }
        createChannel()
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ||
            !manager.areNotificationsEnabled()) return
        val count = window.upcoming.size
        val headline = context.resources.getQuantityString(R.plurals.trash_expiry_notification, count,
            PolishFormats.number().format(count), PolishFormats.bytes(window.sizeBytes))
        val held = window.held.takeIf { it > 0 }?.let {
            context.getString(R.string.trash_expiry_held_count, PolishFormats.number().format(it))
        }
        val message = PolishFormats.text(headline)
        val text = listOfNotNull(message, held?.let(PolishFormats::text)).joinToString("\n")
        val open = actionIntent(TrashNotificationAction.OPEN)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_klisza)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentTitle(context.getString(R.string.albums_trash))
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.trash_open), open).build())
            .addAction(Notification.Action.Builder(null, context.getString(R.string.trash_restore_all),
                actionIntent(TrashNotificationAction.RESTORE)).setAuthenticationRequired(true).build())
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun actionIntent(action: TrashNotificationAction): PendingIntent {
        val route = Intent(action.name).setClassName(context, entryClass)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, action.ordinal, route, PendingIntent.FLAG_IMMUTABLE)
    }
}
