package pl.nightbosman.klisza.cleaner

import android.database.sqlite.SQLiteException
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.UserMutationBus
import pl.nightbosman.klisza.core.data.CleanerIgnoreEntity
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.throttleLatest

internal data class CleanerGroup(
    val items: List<GridMediaItem>,
    val keeper: GridMediaItem? = null,
    val source: String? = null,
) {
    val suggested get() = items.asSequence().filter { it.mediaId != keeper?.mediaId }
}

internal data class CleanerCategoryResult(
    val category: CleanerCategory,
    val groups: List<CleanerGroup>,
    val daysRemaining: Int = 0,
    val countedSinceMs: Long? = null,
) {
    val suggested get() = groups.asSequence().flatMap { it.suggested }
    val count = suggested.count()
    val bytes = suggested.totalBytes()
    val previews = groups.asSequence().flatMap { it.items.asSequence() }.take(3).toList()
}

internal data class CleanerSnapshot(val categories: List<CleanerCategoryResult>) {
    val bytes = categories.asSequence().flatMap { it.suggested }.distinctBy { it.mediaId }.totalBytes()
}

internal class Cleaner(
    database: MediaIndex,
    private val duplicates: DuplicateAnalysis,
    private val installedAtMs: Long,
    private val cacheScope: CoroutineScope? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class CacheKey(val largeBytes: Long, val unopenedDays: Int, val screenshotDays: Int,
        val tinyPx: Int, val albumId: String?)
    private data class CachedCleaner(val key: CacheKey, val attempt: Int, val flow: SharedFlow<Result<CleanerSnapshot>>)
    private data class BaseCategories(
        val exact: CleanerCategoryResult,
        val similar: CleanerCategoryResult,
        val dark: CleanerCategoryResult,
        val blurry: CleanerCategoryResult,
        val tiny: CleanerCategoryResult,
        val largeVideos: CleanerCategoryResult,
    )
    private data class TimedCategories(
        val unopened: CleanerCategoryResult,
        val screenshots: CleanerCategoryResult,
    )

    private val media = database.media()
    private val metadata = database.metadata()
    private val similar = SimilarAnalysis(database)
    private val cacheLock = Any()
    private var cached: CachedCleaner? = null

    fun observe(settings: AppSettings, albumId: String?): Flow<CleanerSnapshot> = combine(
        observeBase(settings.cleanerTinyPx, albumId),
        observeTimed(settings, albumId),
    ) { base, timed ->
        CleanerSnapshot(listOf(base.exact, base.similar, timed.unopened, timed.screenshots,
            base.dark, base.blurry, base.tiny, base.largeVideos))
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun observeResult(settings: AppSettings, albumId: String?, attempt: Int): Flow<Result<CleanerSnapshot>> {
        val raw = observe(settings, albumId)
            .map { Result.success(it) }
            .catch { if (it !is SQLiteException) throw it else emit(Result.failure(it)) }
        val scope = cacheScope ?: return raw
        val key = CacheKey(settings.cleanerLargeBytes, settings.cleanerUnopenedDays,
            settings.cleanerScreenshotDays, settings.cleanerTinyPx, albumId)
        return synchronized(cacheLock) {
            val existing = cached
            if (existing != null && existing.key == key && existing.attempt == attempt) existing.flow
            // Cancel upstream Room scans immediately on exit while keeping replay warm for 30 s.
            else raw.shareIn(scope, SharingStarted.WhileSubscribed(0L, CACHE_TTL_MS), replay = 1)
                .also { cached = CachedCleaner(key, attempt, it) }
        }
    }

    private fun observeBase(tinyPx: Int, albumId: String?): Flow<BaseCategories> =
        media.observeCleanerBaseInvalidations().throttleLatest(INDEX_UPDATE_PERIOD_MS).map {
            val exactGroups = duplicates.groups(albumId)
            val similarGroups = similar.groupIds(albumId)
            val qualityMatches = media.cleanerImageQualityMatches(DARK_BRIGHTNESS, BLURRY_VARIANCE, tinyPx, albumId)
            val largeVideos = media.largeVideoCandidates(albumId, limit = 20)
            val darkIds = ArrayList<String>()
            val blurryIds = ArrayList<String>()
            val tinyIds = ArrayList<String>()
            val neededIds = HashSet<String>()
            for (group in similarGroups) {
                neededIds.add(group.keeperId)
                neededIds.addAll(group.otherIds)
            }
            for (match in qualityMatches) {
                val mask = match.mask
                if (mask == 0) continue
                neededIds.add(match.mediaId)
                if ((mask and 1) != 0) darkIds.add(match.mediaId)
                if ((mask and 2) != 0) blurryIds.add(match.mediaId)
                if ((mask and 4) != 0) tinyIds.add(match.mediaId)
            }
            val items = media.loadGridItemsByIds(neededIds)
            BaseCategories(
                exact = CleanerCategoryResult(CleanerCategory.EXACT_DUPLICATES,
                    exactGroups.map { CleanerGroup(listOf(it.keeper) + it.duplicates, it.keeper) }),
                similar = CleanerCategoryResult(CleanerCategory.SIMILAR,
                    hydrateSimilarGroups(similarGroups, items).map { CleanerGroup(listOf(it.keeper) + it.others, it.keeper) }),
                dark = singles(CleanerCategory.DARK, darkIds.mapNotNull(items::get)),
                blurry = singles(CleanerCategory.BLURRY, blurryIds.mapNotNull(items::get)),
                tiny = singles(CleanerCategory.TINY, tinyIds.mapNotNull(items::get)),
                largeVideos = singles(CleanerCategory.LARGE_VIDEOS, largeVideos),
            )
        }.distinctUntilChanged()

    /** Before X days have passed, "not opened" means not opened since installation. */
    private fun observeTimed(settings: AppSettings, albumId: String?): Flow<TimedCategories> {
        val ticker = flow {
            emit(Unit)
            while (true) {
                delay(60_000)
                emit(Unit)
            }
        }
        return combine(media.observeCleanerTimedInvalidations().throttleLatest(INDEX_UPDATE_PERIOD_MS), ticker) { _, _ ->
            val now = clock()
            val unopenedCutoff = now - Duration.ofDays(settings.cleanerUnopenedDays.toLong()).toMillis()
            val screenshotCutoff = now - Duration.ofDays(settings.cleanerScreenshotDays.toLong()).toMillis()
            val unopenedIds = media.unopenedLargeIds(albumId, unopenedCutoff, settings.cleanerLargeBytes)
            val screenshotRows = media.oldScreenshotCandidates(albumId, screenshotCutoff)
            val neededIds = HashSet<String>((unopenedIds.size + screenshotRows.size) * 2)
            neededIds.addAll(unopenedIds)
            for (row in screenshotRows) neededIds.add(row.mediaId)
            val items = media.loadGridItemsByIds(neededIds)
            val sourceLabels = if (screenshotRows.isEmpty()) emptyMap()
            else media.statsSourceLabels().associate { it.sourceApp to it.label }
            val remaining = cleanerDaysRemaining(installedAtMs, now, settings.cleanerUnopenedDays)
            val unopened = singles(CleanerCategory.UNOPENED_LARGE, unopenedIds.mapNotNull(items::get))
                .copy(daysRemaining = remaining, countedSinceMs = installedAtMs.takeIf { remaining > 0 })
            val groupedScreenshots = LinkedHashMap<String?, MutableList<GridMediaItem>>()
            for (row in screenshotRows) {
                val item = items[row.mediaId] ?: continue
                groupedScreenshots.getOrPut(row.sourceApp) { ArrayList() }.add(item)
            }
            val screenshots = CleanerCategoryResult(CleanerCategory.OLD_SCREENSHOTS,
                groupedScreenshots.entries.map { (sourceApp, groupItems) ->
                    CleanerGroup(groupItems, source = sourceApp?.let { sourceLabels[it] ?: it })
                })
            TimedCategories(unopened, screenshots)
        }.distinctUntilChanged()
    }

    suspend fun ignore(category: CleanerCategory, ids: Set<String>) {
        val now = clock()
        metadata.putIgnores(ids.map { CleanerIgnoreEntity(it, category, now) })
        UserMutationBus.mark()
    }

    suspend fun clearIgnores() {
        metadata.clearCleanerIgnores()
        UserMutationBus.mark()
    }

    fun observeVisibleItem(mediaId: String) = media.observeStatsItem(mediaId, includeHidden = false)

    suspend fun albumFor(mediaId: String) = observeVisibleItem(mediaId).first()

    private companion object {
        const val CACHE_TTL_MS = 30_000L
    }
}

internal fun cleanerDaysRemaining(installedAtMs: Long, now: Long, days: Int): Int {
    val remaining = (Duration.ofDays(days.toLong()).toMillis() - (now - installedAtMs).coerceAtLeast(0)).coerceAtLeast(0)
    return ((remaining + 86_399_999L) / 86_400_000L).toInt()
}

private fun singles(category: CleanerCategory, items: List<GridMediaItem>) =
    CleanerCategoryResult(category, items.map { CleanerGroup(listOf(it)) })

private fun Sequence<GridMediaItem>.totalBytes() =
    fold(0L) { total, item -> total + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - total) }
