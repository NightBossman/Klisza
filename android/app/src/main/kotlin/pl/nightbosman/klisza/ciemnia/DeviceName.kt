package pl.nightbosman.klisza.ciemnia

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings

/** The phone's name as people know it, read again on every send, so a new phone brings its own. */
internal fun deviceDisplayName(context: Context): String = chooseDeviceName(
    marketName = MARKET_NAME_PROPERTIES.firstNotNullOfOrNull { systemProperty(it) },
    userName = runCatching { Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull(),
    manufacturer = Build.MANUFACTURER.orEmpty(),
    model = Build.MODEL.orEmpty(),
)

internal fun chooseDeviceName(marketName: String?, userName: String?, manufacturer: String, model: String): String {
    fun String?.usable() = this?.trim()?.takeIf { name -> name.isNotEmpty() && name.none(Char::isISOControl) }?.take(80)
    val modelName = listOf(manufacturer, model).map(String::trim).filter(String::isNotEmpty).distinct().joinToString(" ")
    return marketName.usable()
        ?: userName.usable()?.takeUnless { it.equals(model.trim(), ignoreCase = true) || it.equals(modelName, ignoreCase = true) }
        ?: modelName.usable()
        ?: "Android"
}

/** Vendors that keep the retail name out of Build publish it in one of these read-only properties. */
private val MARKET_NAME_PROPERTIES = listOf("ro.product.marketname", "ro.product.vendor.marketname",
    "ro.vendor.oplus.market.name", "ro.config.marketing_name")

@SuppressLint("PrivateApi")
private fun systemProperty(name: String): String? = runCatching {
    Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, name) as? String
}.getOrNull()?.takeIf { it.isNotBlank() }
