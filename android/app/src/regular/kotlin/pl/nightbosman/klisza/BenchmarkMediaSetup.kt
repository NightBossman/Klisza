package pl.nightbosman.klisza

object BenchmarkMediaSetup {
    const val isolated = false
    fun indexSource(context: android.content.Context) = pl.nightbosman.klisza.core.media.AndroidMediaStoreSource(context)
    fun prepare(@Suppress("UNUSED_PARAMETER") activity: MainActivity) = Unit
}
