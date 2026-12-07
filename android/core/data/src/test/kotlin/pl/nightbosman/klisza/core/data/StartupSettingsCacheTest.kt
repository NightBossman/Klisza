package pl.nightbosman.klisza.core.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.nightbosman.klisza.core.model.*

class StartupSettingsCacheTest {
    @Test
    fun emptyCacheReturnsNullAndEverySettingSurvivesReopen() {
        val prefs = InMemorySharedPreferences()
        val first = StartupSettingsCache { prefs }
        assertNull(first.read())
        val expected = AppSettings(
            themeMode = ThemeMode.DARK, gridDensity = GridDensity.COLS_12, albumColumns = 2,
            viewerChrome = ViewerChrome.HIDDEN, sortField = SortField.SIZE, sortDirection = SortDirection.ASCENDING,
            albumSort = AlbumSort.COUNT, sparseBadges = true, dynamicColors = true, showHidden = true,
            includeHiddenInStats = true, smallImageFilter = true, smallImageThresholdPx = 320, trashRetention = null,
            addToAlbumAction = AddToAlbumAction.COPY, deleteWarningLevel = DeleteWarningLevel.ALL,
            cleanerLargeBytes = 75_000_000, cleanerUnopenedDays = 45, cleanerScreenshotDays = 120,
            cleanerTinyPx = 180, queueMode = QueueMode.MANUAL, manualAddress = "demo.invalid",
            onboardingCompleted = true, miuiAutostartConfirmed = true, miuiBatteryConfirmed = true,
            miuiPopupsConfirmed = true, videoMuted = true, albumList = true,
        )
        first.write(expected)
        val reopened = StartupSettingsCache { prefs }
        assertEquals(expected, reopened.read())
    }

    @Test
    fun unknownEnumAndInvalidBoundsFallBackToDefaults() {
        val prefs = InMemorySharedPreferences()
        prefs.edit().putBoolean("startup_saved", true).putString("theme_mode", "FUTURE")
            .putInt("album_columns", 99).putInt("trash_retention_days", -5).apply()
        val read = StartupSettingsCache { prefs }.read()
        assertEquals(AppSettings(), read)
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val values = LinkedHashMap<String, Any?>()
        override fun getAll(): MutableMap<String, *> = LinkedHashMap(values)
        override fun getString(key: String, defValue: String?) = values[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: MutableSet<String>?) = values[key] as? MutableSet<String> ?: defValues
        override fun getInt(key: String, defValue: Int) = values[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long) = values[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float) = values[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean) = values[key] as? Boolean ?: defValue
        override fun contains(key: String) = key in values
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = LinkedHashMap<String, Any?>()
            private var clearAll = false
            override fun putString(key: String, value: String?) = apply { pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { pending[key] = values }
            override fun putInt(key: String, value: Int) = apply { pending[key] = value }
            override fun putLong(key: String, value: Long) = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
            override fun remove(key: String) = apply { pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) values.clear()
                pending.forEach { (k, v) -> if (v == null) values.remove(k) else values[k] = v }
            }
        }
    }
}
