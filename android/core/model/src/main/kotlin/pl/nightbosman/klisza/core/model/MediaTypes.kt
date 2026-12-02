package pl.nightbosman.klisza.core.model

enum class MediaType { IMAGE, VIDEO }
enum class FolderClass { SYSTEM, APP, OWN, UNKNOWN }
enum class NewItemsPolicy { NONE, REMIND, AUTO }
enum class ArchiveStep { CLEAN, SEND, FREE_SPACE }
enum class HideScope { APP, SYSTEM }
enum class HideRuleType { BY_FOLDER, BY_APP }
enum class SortField { DATE, NAME, SIZE, PIXEL_AREA, DURATION }
enum class SortDirection { ASCENDING, DESCENDING }
enum class AlbumSort { LAST_ITEM, NAME, COUNT }
enum class TransferState { QUEUED, SENDING, VERIFYING, RECEIVED, FAILED, CANCELLED, PAUSED }
enum class QueueMode { IMMEDIATE, MANUAL }
enum class DeleteWarningLevel { OFF, ARCHIVED_ONLY, ALL }
enum class CleanerCategory { EXACT_DUPLICATES, SIMILAR, UNOPENED_LARGE, OLD_SCREENSHOTS, DARK, BLURRY, TINY, LARGE_VIDEOS }
enum class ReceiptVia { UPLOAD, COPY, DEDUP }
enum class WatermarkColor { AUTO, LIGHT, DARK }
enum class WatermarkMode { SINGLE, TILED }
