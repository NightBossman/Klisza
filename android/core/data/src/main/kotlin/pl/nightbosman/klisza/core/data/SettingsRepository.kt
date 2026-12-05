package pl.nightbosman.klisza.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val store: DataStore<Preferences>) {
    val settings = store.data.map(::decode).distinctUntilChanged()
    val cacheSuggestionDismissals = store.data.map { it.read(Keys.cacheSuggestionDismissals).orEmpty() }.distinctUntilChanged()
    val recentAlbumTargets = store.data.map { it.read(Keys.recentTargets).orEmpty().lineSequence()
        .filter(String::isNotEmpty).distinct().take(8).toList() }.distinctUntilChanged()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { preferences -> encode(transform(decode(preferences)), preferences) }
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
        fun open(context: Context) = SettingsRepository(context.applicationContext.settingsDataStore)
    }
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
}

private fun collectionSortField(collection: Collection) = stringPreferencesKey("collection_sort_field_${collection.name}")
private fun collectionSortDirection(collection: Collection) = stringPreferencesKey("collection_sort_direction_${collection.name}")

private inline fun <reified T> Preferences.read(key: Preferences.Key<T>): T? =
    asMap()[key] as? T

private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, default: T): T =
    enumValues<T>().firstOrNull { it.name == read(key) } ?: default

private fun decode(preferences: Preferences): AppSettings = with(preferences) {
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
}
