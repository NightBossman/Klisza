package pl.nightbosman.klisza.onboarding

import android.Manifest
import android.content.Context
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.core.model.MediaAccess
import pl.nightbosman.klisza.core.model.OnboardingStep

enum class AccessTarget { APP_DETAILS, ALL_FILES, MANAGE_MEDIA, MIUI_AUTOSTART, MIUI_BATTERY, MIUI_POPUPS }

interface PermissionAccess {
    fun snapshot(): MediaAccess
    fun open(target: AccessTarget): Boolean
}

class AndroidPermissionAccess(context: Context) : PermissionAccess {
    private val context = context.applicationContext
    private val miui: Boolean by lazy {
        try {
            context.packageManager.getApplicationInfo("com.miui.securitycenter", 0)
            true
        } catch (_: PackageManager.NameNotFoundException) { false }
    }

    override fun snapshot() = MediaAccess(
        images = granted(Manifest.permission.READ_MEDIA_IMAGES),
        videos = granted(Manifest.permission.READ_MEDIA_VIDEO),
        allFiles = Environment.isExternalStorageManager(),
        manageMedia = MediaStore.canManageMedia(context),
        location = granted(Manifest.permission.ACCESS_MEDIA_LOCATION),
        miui = miui,
    )

    fun runtimeRequest(step: OnboardingStep): Array<String> {
        val requested = runtimePermissionsFor(step, Build.VERSION.SDK_INT)
        return if (requested.all(::granted)) emptyArray() else requested.toTypedArray()
    }

    private fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    override fun open(target: AccessTarget): Boolean {
        if (target == AccessTarget.MIUI_POPUPS) (context as KliszaApplication).transferNotifications.createChannels()
        return openWithFallback(intents(target)) { intent -> context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    internal fun intents(target: AccessTarget): List<Intent> {
        val packageUri = Uri.parse("package:${context.packageName}")
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        val direct = when (target) {
            AccessTarget.APP_DETAILS -> details
            AccessTarget.ALL_FILES -> Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri)
            AccessTarget.MANAGE_MEDIA -> Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, packageUri)
            AccessTarget.MIUI_AUTOSTART -> Intent().setComponent(ComponentName(
                "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ))
            AccessTarget.MIUI_BATTERY -> Intent("miui.intent.action.POWER_HIDE_MODE_APP_LIST")
                .setPackage("com.miui.powerkeeper")
                .putExtra("package_name", context.packageName)
                .putExtra("package_label", context.getString(pl.nightbosman.klisza.R.string.app_name))
            AccessTarget.MIUI_POPUPS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        return if (target == AccessTarget.APP_DETAILS) listOf(details) else listOf(direct, details)
    }
}

internal fun runtimePermissionsFor(step: OnboardingStep, sdkInt: Int): List<String> = when (step) {
    OnboardingStep.MEDIA -> buildList {
        add(Manifest.permission.READ_MEDIA_IMAGES)
        add(Manifest.permission.READ_MEDIA_VIDEO)
        // Explicit selected access prevents the compatibility mode's temporary full grant.
        if (sdkInt >= 34) add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    }
    OnboardingStep.LOCATION -> listOf(Manifest.permission.ACCESS_MEDIA_LOCATION)
    else -> emptyList()
}

internal fun openWithFallback(intents: List<Intent>, launch: (Intent) -> Unit): Boolean {
    for (intent in intents) {
        try {
            launch(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            // OEM settings can disappear after an OS update.
        } catch (_: SecurityException) {
            // An OEM screen may exist without allowing external callers.
        }
    }
    return false
}
