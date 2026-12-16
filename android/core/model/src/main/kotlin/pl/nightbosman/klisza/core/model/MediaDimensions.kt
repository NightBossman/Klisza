package pl.nightbosman.klisza.core.model

data class MediaDimensions(val width: Int, val height: Int, val rotationDegrees: Int = 0) {
    init {
        require(width >= 0 && height >= 0)
        require(rotationDegrees == 0 || rotationDegrees == 90 || rotationDegrees == 180 || rotationDegrees == 270)
    }
    val pixelArea: Long get() = width.toLong() * height
    val displayWidth: Int get() = if (rotationDegrees % 180 == 0) width else height
    val displayHeight: Int get() = if (rotationDegrees % 180 == 0) height else width
    fun fillMissing(header: MediaDimensions?) = if (width > 0 && height > 0) this else header ?: this
}

object SourceAppPolicy {
    const val KLISZA_PACKAGE = "pl.nightbosman.klisza"
    val cameraApps = setOf("com.android.camera", "com.google.android.GoogleCamera")
    private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
    fun isPackageName(value: String) = packageName.matches(value)
    fun sourceApp(displayName: String, ownerPackageName: String?): String? {
        if (displayName.startsWith("Screenshot_")) {
            val parsed = FileNameParser.parse(displayName)
            if (parsed.kind == FileNameKind.SCREENSHOT) return parsed.sourceApp
        }
        return ownerPackageName?.takeIf { packageName.matches(it) }
    }
}

data class SourceAppInfo(val label: String, val icon: ByteArray?)
