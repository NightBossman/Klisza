package pl.nightbosman.klisza.ciemnia

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.VisibilitySwitch
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton
import pl.nightbosman.klisza.core.designsystem.polishStringResource

@Composable
internal fun rememberTransferNotificationPermission(): () -> Unit {
    val context = LocalContext.current
    val notifications = (context.applicationContext as KliszaApplication).transferNotifications
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (notifications.markFirstPermissionRequest()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
internal fun TransferNotificationSettings() {
    val context = LocalContext.current
    val notifications = (context.applicationContext as KliszaApplication).transferNotifications
    val enabled by notifications.availabilityEnabled.collectAsStateWithLifecycle()
    var permissionGranted by remember { mutableStateOf(notifications.hasPermission()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        requested = true
        permissionGranted = granted
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permissionGranted = notifications.hasPermission() }
    if (!permissionGranted) {
        KliszaTextButton({
            if (requested) context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            else {
                notifications.markFirstPermissionRequest()
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }) { Text(polishStringResource(R.string.ciemnia_allow_notifications)) }
    }
    VisibilitySwitch(enabled, saving = false, R.string.ciemnia_available_channel, notifications::setAvailabilityEnabled)
    TransferNotificationChannel.entries.forEach { channel ->
        KliszaTextButton({
            notifications.createChannels()
            context.startActivity(notifications.settingsIntent(channel))
        }) {
            Text(polishStringResource(if (channel == TransferNotificationChannel.AVAILABLE)
                R.string.ciemnia_available_settings else channel.label))
        }
    }
}
