package pl.nightbosman.klisza.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val store: DataStore<Preferences>,
    private val snapshot: StartupSettingsCache? = null) {
    val settings = store.data.map(::decode).distinctUntilChanged()
        .onEach { snapshot?.write(it) }.flowOn(Dispatchers.IO)
    val cacheSuggestionDismissals = store.data.map { it.read(Keys.cacheSuggestionDismissals).orEmpty() }.distinctUntilChanged()
    val recentAlbumTargets = store.data.map { it.read(Keys.recentTargets).orEmpty().lineSequence()
        .filter(String::isNotEmpty).distinct().take(8).toList() }.distinctUntilChanged()

    // Lets cold start render the user's theme and grid before DataStore finishes async disk I/O.
    fun peekStartupSettings(): AppSettings? = snapshot?.read()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        var updated: AppSettings? = null
        store.edit { preferences ->
            val next = transform(decode(preferences))
            encode(next, preferences)
            updated = next
        }
        updated?.let { next -> withContext(Dispatchers.IO) { snapshot?.write(next) } }
    }

    suspend fun dismissCacheSuggestions(paths: Set<String>) {
        store.edit { preferences ->
            preferences[Keys.cacheSuggestionDismissals] = preferences.read(Keys.cacheSuggestionDismissals).orEmpty() + paths
        }
    }

    suspend fun rememberAlbumTarget(targetId: String) {
        require(targetId.isNotBlank() && '\n' !in targetId && '\r' !in targetId)
        store.edit { preferences ->
            val previous = preferences.read(Keys.recentTargets).orEmpty().lineSequence().filter(String::isNotEmpty)
            preferences[Keys.recentTargets] = (sequenceOf(targetId) + previous).distinct().take(8).joinToString("\n")
        }
    }

    fun archiveStep(albumId: String) =
        store.data.map { it.enum(stringPreferencesKey("archive_step_$albumId"), ArchiveStep.CLEAN) }.distinctUntilChanged()

    suspend fun setArchiveStep(albumId: String, step: ArchiveStep) {
        val key = stringPreferencesKey("archive_step_$albumId")
        store.edit { if (step == ArchiveStep.CLEAN) it.remove(key) else it[key] = step.name }
    }

    /** A collection keeps its own order once the user picks one; until then it follows the gallery order. */
    fun collectionSort(collection: Collection) = store.data.map { preferences ->
        val field = enumValues<SortField>().firstOrNull { it.name == preferences.read(collectionSortField(collection)) }
        val direction = enumValues<SortDirection>().firstOrNull { it.name == preferences.read(collectionSortDirection(collection)) }
        if (field != null && direction != null) MediaSort(field, direction) else null
    }.distinctUntilChanged()

    suspend fun setCollectionSort(collection: Collection, sort: MediaSort) {
        store.edit {
            it[collectionSortField(collection)] = sort.field.name
            it[collectionSortDirection(collection)] = sort.direction.name
        }
    }

    companion object {
        fun open(context: Context): SettingsRepository {
            val app = context.applicationContext
            return SettingsRepository(app.settingsDataStore, StartupSettingsCache(app))
        }
    }
}

class StartupSettingsCache internal constructor(private val readPrefs: () -> SharedPreferences) {
    constructor(context: Context) : this({ context.getSharedPreferences("settings-startup", Context.MODE_PRIVATE) })
    @Volatile private var cached: AppSettings? = null

    fun read(): AppSettings? {
        cached?.let { return it }
        val prefs = readPrefs()
        if (!prefs.getBoolean(SAVED, false)) return null
        val default = AppSettings()
        val retention = prefs.getInt(Keys.trashRetention.name, default.trashRetention ?: 0)
        return AppSettings(
            themeMode = prefs.enum(Keys.theme.name, default.themeMode),
            gridDensity = prefs.enum(Keys.grid.name, default.gridDensity),
            albumColumns = prefs.getInt(Keys.albumColumns.name, default.albumColumns).takeIf { it in 2..3 } ?: default.albumColumns,
            albumList = prefs.getBoolean(Keys.albumList.name, default.albumList),
            viewerChrome = prefs.enum(Keys.viewer.name, default.viewerChrome),
            sortField = prefs.enum(Keys.sortField.name, default.sortField),
            sortDirection = prefs.enum(Keys.sortDirection.name, default.sortDirection),
            albumSort = prefs.enum(Keys.albumSort.name, default.albumSort),
            sparseBadges = prefs.getBoolean(Keys.sparseBadges.name, default.sparseBadges),
            dynamicColors = prefs.getBoolean(Keys.dynamicColors.name, default.dynamicColors),
            showHidden = prefs.getBoolean(Keys.showHidden.name, default.showHidden),
            includeHiddenInStats = prefs.getBoolean(Keys.includeHiddenInStats.name, default.includeHiddenInStats),
            smallImageFilter = prefs.getBoolean(Keys.smallImageFilter.name, default.smallImageFilter),
            smallImageThresholdPx = prefs.getInt(Keys.smallImageThreshold.name, default.smallImageThresholdPx)
                .takeIf { it > 0 } ?: default.smallImageThresholdPx,
            trashRetention = if (retention == 0) null else retention.takeIf { it > 0 } ?: default.trashRetention,
            addToAlbumAction = prefs.enum(Keys.addAction.name, default.addToAlbumAction),
            deleteWarningLevel = prefs.enum(Keys.warning.name, default.deleteWarningLevel),
            cleanerLargeBytes = prefs.getLong(Keys.cleanerLarge.name, default.cleanerLargeBytes)
                .takeIf { it > 0 } ?: default.cleanerLargeBytes,
            cleanerUnopenedDays = prefs.getInt(Keys.cleanerUnopened.name, default.cleanerUnopenedDays)
                .takeIf { it > 0 } ?: default.cleanerUnopenedDays,
            cleanerScreenshotDays = prefs.getInt(Keys.cleanerScreenshot.name, default.cleanerScreenshotDays)
                .takeIf { it > 0 } ?: default.cleanerScreenshotDays,
            cleanerTinyPx = prefs.getInt(Keys.cleanerTiny.name, default.cleanerTinyPx)
                .takeIf { it > 0 } ?: default.cleanerTinyPx,
            queueMode = prefs.enum(Keys.queue.name, default.queueMode),
            manualAddress = prefs.getString(Keys.manualAddress.name, default.manualAddress) ?: default.manualAddress,
            onboardingCompleted = prefs.getBoolean(Keys.onboarding.name, default.onboardingCompleted),
            miuiAutostartConfirmed = prefs.getBoolean(Keys.miuiAutostart.name, default.miuiAutostartConfirmed),
            miuiBatteryConfirmed = prefs.getBoolean(Keys.miuiBattery.name, default.miuiBatteryConfirmed),
            miuiPopupsConfirmed = prefs.getBoolean(Keys.miuiPopups.name, default.miuiPopupsConfirmed),
            videoMuted = prefs.getBoolean(Keys.videoMuted.name, default.videoMuted),
            sendNotice = prefs.getBoolean(Keys.sendNotice.name, default.sendNotice),
            screenshotSources = prefs.getBoolean(Keys.screenshotSources.name, default.screenshotSources),
        ).also { cached = it }
    }

    fun write(settings: AppSettings) {
        if (cached == settings) return
        cached = settings
        readPrefs().edit()
            .putBoolean(SAVED, true)
            .putString(Keys.theme.name, settings.themeMode.name)
            .putString(Keys.grid.name, settings.gridDensity.name)
            .putInt(Keys.albumColumns.name, settings.albumColumns)
            .putBoolean(Keys.albumList.name, settings.albumList)
            .putString(Keys.viewer.name, settings.viewerChrome.name)
            .putBoolean(Keys.videoMuted.name, settings.videoMuted)
            .putString(Keys.sortField.name, settings.sortField.name)
            .putString(Keys.sortDirection.name, settings.sortDirection.name)
            .putString(Keys.albumSort.name, settings.albumSort.name)
            .putBoolean(Keys.sparseBadges.name, settings.sparseBadges)
            .putBoolean(Keys.dynamicColors.name, settings.dynamicColors)
            .putBoolean(Keys.showHidden.name, settings.showHidden)
            .putBoolean(Keys.includeHiddenInStats.name, settings.includeHiddenInStats)
            .putBoolean(Keys.smallImageFilter.name, settings.smallImageFilter)
            .putInt(Keys.smallImageThreshold.name, settings.smallImageThresholdPx)
            .putInt(Keys.trashRetention.name, settings.trashRetention ?: 0)
            .putString(Keys.addAction.name, settings.addToAlbumAction.name)
            .putString(Keys.warning.name, settings.deleteWarningLevel.name)
            .putLong(Keys.cleanerLarge.name, settings.cleanerLargeBytes)
            .putInt(Keys.cleanerUnopened.name, settings.cleanerUnopenedDays)
            .putInt(Keys.cleanerScreenshot.name, settings.cleanerScreenshotDays)
            .putInt(Keys.cleanerTiny.name, settings.cleanerTinyPx)
            .putString(Keys.queue.name, settings.queueMode.name)
            .putString(Keys.manualAddress.name, settings.manualAddress)
            .putBoolean(Keys.onboarding.name, settings.onboardingCompleted)
            .putBoolean(Keys.miuiAutostart.name, settings.miuiAutostartConfirmed)
            .putBoolean(Keys.miuiBattery.name, settings.miuiBatteryConfirmed)
            .putBoolean(Keys.miuiPopups.name, settings.miuiPopupsConfirmed)
            .putBoolean(Keys.sendNotice.name, settings.sendNotice)
            .putBoolean(Keys.screenshotSources.name, settings.screenshotSources)
            .apply()
    }

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == getString(key, null) } ?: default

    private companion object { const val SAVED = "startup_saved" }
}

private object Keys {
    val cacheSuggestionDismissals = stringSetPreferencesKey("cache_suggestion_dismissals")
    val theme = stringPreferencesKey("theme_mode")
    val grid = stringPreferencesKey("grid_density")
    val albumColumns = intPreferencesKey("album_columns")
    val albumList = booleanPreferencesKey("album_list")
    val viewer = stringPreferencesKey("viewer_chrome")
    val videoMuted = booleanPreferencesKey("video_muted")
    val sortField = stringPreferencesKey("sort_field")
    val sortDirection = stringPreferencesKey("sort_direction")
    val albumSort = stringPreferencesKey("album_sort")
    val sparseBadges = booleanPreferencesKey("sparse_badges")
    val dynamicColors = booleanPreferencesKey("dynamic_colors")
    val showHidden = booleanPreferencesKey("show_hidden")
    val includeHiddenInStats = booleanPreferencesKey("include_hidden_in_stats")
    val smallImageFilter = booleanPreferencesKey("small_image_filter")
    val smallImageThreshold = intPreferencesKey("small_image_threshold_px")
    val trashRetention = intPreferencesKey("trash_retention_days")
    val addAction = stringPreferencesKey("add_to_album_action")
    val recentTargets = stringPreferencesKey("recent_album_targets")
    val warning = stringPreferencesKey("delete_warning_level")
    val cleanerLarge = longPreferencesKey("cleaner_large_bytes")
    val cleanerUnopened = intPreferencesKey("cleaner_unopened_days")
    val cleanerScreenshot = intPreferencesKey("cleaner_screenshot_days")
    val cleanerTiny = intPreferencesKey("cleaner_tiny_px")
    val queue = stringPreferencesKey("queue_mode")
    val manualAddress = stringPreferencesKey("manual_address")
    val onboarding = booleanPreferencesKey("onboarding_completed")
    val miuiAutostart = booleanPreferencesKey("miui_autostart_confirmed")
    val miuiBattery = booleanPreferencesKey("miui_battery_confirmed")
    val miuiPopups = booleanPreferencesKey("miui_popups_confirmed")
    val sendNotice = booleanPreferencesKey("send_notice")
    val screenshotSources = booleanPreferencesKey("screenshot_sources")
}

private fun collectionSortField(collection: Collection) = stringPreferencesKey("collection_sort_field_${collection.name}")
private fun collectionSortDirection(collection: Collection) = stringPreferencesKey("collection_sort_direction_${collection.name}")

private inline fun <reified T> Map<Preferences.Key<*>, Any>.read(key: Preferences.Key<T>): T? =
    this[key] as? T

private inline fun <reified T : Enum<T>> Map<Preferences.Key<*>, Any>.enum(key: Preferences.Key<String>, default: T): T =
    enumValues<T>().firstOrNull { it.name == read(key) } ?: default

private inline fun <reified T> Preferences.read(key: Preferences.Key<T>): T? =
    asMap()[key] as? T

private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, default: T): T =
    enumValues<T>().firstOrNull { it.name == read(key) } ?: default

private fun decode(preferences: Preferences): AppSettings = with(preferences.asMap()) {
    val default = AppSettings()
    val retention = read(Keys.trashRetention)
    AppSettings(
        themeMode = enum(Keys.theme, default.themeMode),
        gridDensity = enum(Keys.grid, default.gridDensity),
        albumColumns = read(Keys.albumColumns)?.takeIf { it in 2..3 } ?: default.albumColumns,
        albumList = read(Keys.albumList) ?: default.albumList,
        viewerChrome = enum(Keys.viewer, default.viewerChrome),
        sortField = enum(Keys.sortField, default.sortField),
        sortDirection = enum(Keys.sortDirection, default.sortDirection),
        albumSort = enum(Keys.albumSort, default.albumSort),
        sparseBadges = read(Keys.sparseBadges) ?: default.sparseBadges,
        dynamicColors = read(Keys.dynamicColors) ?: default.dynamicColors,
        showHidden = read(Keys.showHidden) ?: default.showHidden,
        includeHiddenInStats = read(Keys.includeHiddenInStats) ?: default.includeHiddenInStats,
        smallImageFilter = read(Keys.smallImageFilter) ?: default.smallImageFilter,
        smallImageThresholdPx = read(Keys.smallImageThreshold)?.takeIf { it > 0 } ?: default.smallImageThresholdPx,
        trashRetention = if (retention == 0) null else retention?.takeIf { it > 0 } ?: default.trashRetention,
        addToAlbumAction = enum(Keys.addAction, default.addToAlbumAction),
        deleteWarningLevel = enum(Keys.warning, default.deleteWarningLevel),
        cleanerLargeBytes = read(Keys.cleanerLarge)?.takeIf { it > 0 } ?: default.cleanerLargeBytes,
        cleanerUnopenedDays = read(Keys.cleanerUnopened)?.takeIf { it > 0 } ?: default.cleanerUnopenedDays,
        cleanerScreenshotDays = read(Keys.cleanerScreenshot)?.takeIf { it > 0 } ?: default.cleanerScreenshotDays,
        cleanerTinyPx = read(Keys.cleanerTiny)?.takeIf { it > 0 } ?: default.cleanerTinyPx,
        queueMode = enum(Keys.queue, default.queueMode),
        manualAddress = read(Keys.manualAddress) ?: default.manualAddress,
        onboardingCompleted = read(Keys.onboarding) ?: default.onboardingCompleted,
        miuiAutostartConfirmed = read(Keys.miuiAutostart) ?: default.miuiAutostartConfirmed,
        miuiBatteryConfirmed = read(Keys.miuiBattery) ?: default.miuiBatteryConfirmed,
        miuiPopupsConfirmed = read(Keys.miuiPopups) ?: default.miuiPopupsConfirmed,
        videoMuted = read(Keys.videoMuted) ?: default.videoMuted,
        sendNotice = read(Keys.sendNotice) ?: default.sendNotice,
        screenshotSources = read(Keys.screenshotSources) ?: default.screenshotSources,
    )
}

private fun encode(settings: AppSettings, preferences: MutablePreferences) = with(preferences) {
    this[Keys.theme] = settings.themeMode.name
    this[Keys.grid] = settings.gridDensity.name
    this[Keys.albumColumns] = settings.albumColumns
    this[Keys.albumList] = settings.albumList
    this[Keys.viewer] = settings.viewerChrome.name
    this[Keys.videoMuted] = settings.videoMuted
    this[Keys.sortField] = settings.sortField.name
    this[Keys.sortDirection] = settings.sortDirection.name
    this[Keys.albumSort] = settings.albumSort.name
    this[Keys.sparseBadges] = settings.sparseBadges
    this[Keys.dynamicColors] = settings.dynamicColors
    this[Keys.showHidden] = settings.showHidden
    this[Keys.includeHiddenInStats] = settings.includeHiddenInStats
    this[Keys.smallImageFilter] = settings.smallImageFilter
    this[Keys.smallImageThreshold] = settings.smallImageThresholdPx
    this[Keys.trashRetention] = settings.trashRetention ?: 0
    this[Keys.addAction] = settings.addToAlbumAction.name
    this[Keys.warning] = settings.deleteWarningLevel.name
    this[Keys.cleanerLarge] = settings.cleanerLargeBytes
    this[Keys.cleanerUnopened] = settings.cleanerUnopenedDays
    this[Keys.cleanerScreenshot] = settings.cleanerScreenshotDays
    this[Keys.cleanerTiny] = settings.cleanerTinyPx
    this[Keys.queue] = settings.queueMode.name
    this[Keys.manualAddress] = settings.manualAddress
    this[Keys.onboarding] = settings.onboardingCompleted
    this[Keys.miuiAutostart] = settings.miuiAutostartConfirmed
    this[Keys.miuiBattery] = settings.miuiBatteryConfirmed
    this[Keys.miuiPopups] = settings.miuiPopupsConfirmed
    this[Keys.sendNotice] = settings.sendNotice
    this[Keys.screenshotSources] = settings.screenshotSources
}
