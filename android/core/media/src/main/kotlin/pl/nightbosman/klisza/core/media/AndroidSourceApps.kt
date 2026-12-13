package pl.nightbosman.klisza.core.media

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.SourceAppInfo
import pl.nightbosman.klisza.core.model.SourceAppPolicy

class AndroidSourceApps(context: Context) {
    private val context = context.applicationContext
    private val gameCache = ConcurrentHashMap<String, Boolean>()

    fun isGame(ownerPackage: String): Boolean = gameCache.getOrPut(ownerPackage) {
        try {
            context.packageManager.getApplicationInfo(ownerPackage, PackageManager.ApplicationInfoFlags.of(0))
                .category == android.content.pm.ApplicationInfo.CATEGORY_GAME
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    suspend fun lookup(sourceApp: String): SourceAppInfo? = withContext(Dispatchers.IO) {
        require(SourceAppPolicy.isPackageName(sourceApp))
        val manager = context.packageManager
        val info = try { manager.getApplicationInfo(sourceApp, PackageManager.ApplicationInfoFlags.of(0)) }
            catch (_: PackageManager.NameNotFoundException) { return@withContext null }
        val label = specialLabel(sourceApp) ?: manager.getApplicationLabel(info).toString().takeIf { it.isNotBlank() } ?: sourceApp
        val icon = try {
            val drawable = manager.getApplicationIcon(info)
            val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            try {
                drawable.setBounds(0, 0, 64, 64)
                drawable.draw(Canvas(bitmap))
                ByteArrayOutputStream().use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    output.toByteArray()
                }
            } finally { bitmap.recycle() }
        } catch (_: android.content.res.Resources.NotFoundException) { null }
        SourceAppInfo(label, icon)
    }

    fun fallbackLabel(sourceApp: String): String = specialLabel(sourceApp) ?: when (sourceApp) {
        "com.instagram.android" -> context.getString(R.string.source_instagram)
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> context.getString(R.string.source_tiktok)
        "com.facebook.katana" -> context.getString(R.string.source_facebook)
        "com.facebook.orca" -> context.getString(R.string.source_messenger)
        "com.whatsapp", "com.whatsapp.w4b" -> context.getString(R.string.source_whatsapp)
        "org.telegram.messenger" -> context.getString(R.string.source_telegram)
        else -> sourceApp
    }

    private fun specialLabel(sourceApp: String): String? = when (sourceApp) {
        "com.miui.home" -> context.getString(R.string.source_home_screen)
        "com.android.systemui" -> context.getString(R.string.source_system_panel)
        "pl.nightbosman.klisza", context.packageName -> context.getString(R.string.source_klisza)
        else -> null
    }
}
