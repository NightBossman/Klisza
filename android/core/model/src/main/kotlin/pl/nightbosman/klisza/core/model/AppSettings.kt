package pl.nightbosman.klisza.core.model

enum class ThemeMode { LIGHT, DARK, SYSTEM }
enum class GridDensity(val columns: Int) { COLS_4(4), COLS_8(8), COLS_12(12) }
enum class ViewerChrome { VISIBLE, HIDDEN }
enum class AddToAlbumAction { ASK, MOVE, COPY }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val gridDensity: GridDensity = GridDensity.COLS_4,
    val albumColumns: Int = 3,
    val viewerChrome: ViewerChrome = ViewerChrome.VISIBLE,
    val sortField: SortField = SortField.DATE,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val albumSort: AlbumSort = AlbumSort.LAST_ITEM,
    val sparseBadges: Boolean = false,
    val dynamicColors: Boolean = false,
    val showHidden: Boolean = false,
    val includeHiddenInStats: Boolean = false,
    val smallImageFilter: Boolean = false,
    val smallImageThresholdPx: Int = 200,
    val trashRetention: Int? = 30,
    val addToAlbumAction: AddToAlbumAction = AddToAlbumAction.ASK,
    val deleteWarningLevel: DeleteWarningLevel = DeleteWarningLevel.ARCHIVED_ONLY,
    val cleanerLargeBytes: Long = 50_000_000,
    val cleanerUnopenedDays: Int = 60,
    val cleanerScreenshotDays: Int = 90,
    val cleanerTinyPx: Int = 200,
    val queueMode: QueueMode = QueueMode.IMMEDIATE,
    val manualAddress: String = "",
    val onboardingCompleted: Boolean = false,
    val miuiAutostartConfirmed: Boolean = false,
    val miuiBatteryConfirmed: Boolean = false,
    val miuiPopupsConfirmed: Boolean = false,
    val videoMuted: Boolean = false,
    val albumList: Boolean = false,
    val sendNotice: Boolean = true,
    val screenshotSources: Boolean = true,
) {
    init {
        require(albumColumns in 2..3)
        require(smallImageThresholdPx > 0)
        require(trashRetention == null || trashRetention > 0)
        require(cleanerLargeBytes > 0)
        require(cleanerUnopenedDays > 0 && cleanerScreenshotDays > 0 && cleanerTinyPx > 0)
    }
}
