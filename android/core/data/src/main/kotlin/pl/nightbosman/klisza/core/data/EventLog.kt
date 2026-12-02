package pl.nightbosman.klisza.core.data

enum class TransferEvent {
    BATCH_QUEUED, BATCH_PAUSED, BATCH_RESUMED, TRANSFER_RETRY, TRANSFER_CANCELLED,
    FILE_RECEIVED, TRANSFER_FAILURE, DIAGNOSTICS_FINISHED, THROUGHPUT_FINISHED,
    ALBUM_RENAMED, ALBUM_RENAME_UNMAPPED, ALBUM_RENAME_FAILED;

    internal val storedType: String get() = "CIEMNIA_$name"

    companion object {
        fun fromStoredType(value: String): TransferEvent? = entries.firstOrNull { it.storedType == value }
    }
}
