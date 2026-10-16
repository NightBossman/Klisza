package pl.nightbosman.klisza.core.model

data class MediaDimensions(val width: Int, val height: Int, val rotationDegrees: Int = 0) {
    init { require(width >= 0 && height >= 0); require(rotationDegrees in listOf(0, 90, 180, 270)) }
    val pixelArea: Long get() = width.toLong() * height
    val displayWidth: Int get() = if (rotationDegrees % 180 == 0) width else height
    val displayHeight: Int get() = if (rotationDegrees % 180 == 0) height else width
    fun fillMissing(header: MediaDimensions?) = if (width > 0 && height > 0) this else header ?: this
}

object SourceAppPolicy {
    private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
    fun isPackageName(value: String) = packageName.matches(value)
    fun sourceApp(displayName: String, ownerPackageName: String?): String? {
        val parsed = FileNameParser.parse(displayName)
        return if (parsed.kind == FileNameKind.SCREENSHOT) parsed.sourceApp
        else ownerPackageName?.takeIf { packageName.matches(it) }
    }
}

data class SourceAppInfo(val label: String, val icon: ByteArray?)
