package pl.nightbosman.klisza.core.model

object FolderPolicy {
    const val RETENTION_MS = 90L * 24 * 60 * 60 * 1000
    val systemPaths = setOf("DCIM/Camera", "DCIM/Screenshots", "DCIM/ScreenRecorder",
        "Pictures/Screenshots", "Movies", "Download", "Pictures", "DCIM")
    val appPaths = setOf("Pictures/Instagram", "Pictures/Messenger", "Pictures/Twitter")
    val neutralPackages = setOf("pl.nightbosman.klisza", "pl.nightbosman.klisza.debug",
        "pl.nightbosman.klisza.benchmark", "com.miui.gallery", "com.mi.android.globalFileexplorer",
        "com.android.fileexplorer", "com.google.android.apps.photos", "com.android.gallery3d",
        "com.google.android.documentsui", "com.android.documentsui", "com.google.android.apps.nbu.files")

    fun normalize(path: String): String {
        val parts = path.trim('/').split('/').filter { it.isNotEmpty() }
        require(parts.none { it == "." || it == ".." || '\\' in it || '\u0000' in it })
        return parts.joinToString("/").let { if (it.isEmpty()) "" else "$it/" }
    }

    fun classify(path: String, current: FolderClass = FolderClass.UNKNOWN,
        owners: Map<String?, Int> = emptyMap()): FolderClass {
        val normalized = normalize(path).trimEnd('/')
        if (normalized in systemPaths) return FolderClass.SYSTEM
        val segments = normalized.split('/')
        if ((segments.size >= 3 && segments[0] == "Android" && segments[1] == "media") ||
            appPaths.any { normalized == it || normalized.startsWith("$it/") }) return FolderClass.APP
        if (current == FolderClass.OWN) return FolderClass.OWN
        val total = owners.values.sumOf { it.toLong() }
        if (owners.any { (owner, count) -> !owner.isNullOrBlank() && owner !in neutralPackages &&
                count.toLong() * 2 > total }) return FolderClass.APP
        return FolderClass.UNKNOWN
    }

    fun operations(folderClass: FolderClass) = FolderOperations(
        canRename = folderClass == FolderClass.OWN,
        removeWhenEmpty = folderClass == FolderClass.OWN,
        contentsOnly = folderClass in setOf(FolderClass.SYSTEM, FolderClass.APP),
        warnBeforeDelete = folderClass in setOf(FolderClass.APP, FolderClass.UNKNOWN),
        defaultTarget = folderClass != FolderClass.APP,
    )
}

data class FolderOperations(val canRename: Boolean, val removeWhenEmpty: Boolean,
    val contentsOnly: Boolean, val warnBeforeDelete: Boolean, val defaultTarget: Boolean)

fun interface FolderPresence {
    suspend fun exists(volume: String, path: String): Boolean?
}
