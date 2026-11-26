package pl.nightbosman.klisza.core.model

const val TRASH_PATH = ".Klisza/Kosz/"
private const val DEBUG_TRASH_PATH = ".Klisza/Kosz-debug/"

fun trashPathFor(packageName: String) = if (packageName.endsWith(".debug")) DEBUG_TRASH_PATH else TRASH_PATH

fun isTrashPath(path: String) = path.startsWith(TRASH_PATH, ignoreCase = true) ||
    path.startsWith(DEBUG_TRASH_PATH, ignoreCase = true)
