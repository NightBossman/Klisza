package pl.nightbosman.klisza.core.data

import androidx.room.Embedded
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.ReceiptVia
import pl.nightbosman.klisza.core.model.TransferState

data class HubBatch(
    @Embedded val batch: BatchEntity,
    val itemCount: Int,
    val receivedCount: Int,
    val failedCount: Int,
    val queuedBytes: Long,
    val receivedBytes: Long,
    val remainingBytes: Long,
    val priorityRemainingBytes: Long,
)

data class HubTransferEntry(
    @Embedded val item: GridMediaItem,
    val fileId: String,
    val state: TransferState,
    val isPrivate: Boolean,
    val isMissing: Boolean,
    val inTrash: Boolean,
    val via: ReceiptVia?,
    val receiptHash: String?,
    val receiptCiemniaId: String?,
)
