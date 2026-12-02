package pl.nightbosman.klisza.core.data

data class StatsTrashEntry(val sizeBytes: Long, val trashedPath: String, val trashedAtMs: Long,
    val isExpiryHeld: Boolean, val retentionStartedAtMs: Long? = null)
