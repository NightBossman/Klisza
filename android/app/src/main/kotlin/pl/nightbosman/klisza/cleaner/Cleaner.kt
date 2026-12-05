package pl.nightbosman.klisza.cleaner

import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.data.CleanerIgnoreEntity
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.GridMediaItem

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

internal class Cleaner(database: MediaIndex, private val duplicates: DuplicateAnalysis,
    private val installedAtMs: Long, private val clock: () -> Long = System::currentTimeMillis) {
    private val media = database.media()
    private val metadata = database.metadata()
    private val similar = SimilarAnalysis(database)
    private val quality = ImageQualityAnalysis(database)

    fun observe(settings: AppSettings, albumId: String?) = combine(
        duplicates.observeGroups(albumId).map { groups ->
            CleanerCategoryResult(CleanerCategory.EXACT_DUPLICATES, groups.map { CleanerGroup(listOf(it.keeper) + it.duplicates, it.keeper) })
        },
        similar.observeGroups(albumId).map { groups ->
            CleanerCategoryResult(CleanerCategory.SIMILAR, groups.map { CleanerGroup(listOf(it.keeper) + it.others, it.keeper) })
        },
        observeUnopened(settings, albumId),
        observeScreenshots(settings, albumId),
        quality.observeDark(albumId).map { singles(CleanerCategory.DARK, it) },
        quality.observeBlurry(albumId).map { singles(CleanerCategory.BLURRY, it) },
        quality.observeTiny(settings.cleanerTinyPx, albumId).map { singles(CleanerCategory.TINY, it) },
        media.observeCleanerCandidates(CleanerCategory.LARGE_VIDEOS, albumId, limit = 20)
            .map { rows -> singles(CleanerCategory.LARGE_VIDEOS, rows.map { it.item }) },
    ) { results -> CleanerSnapshot(results.toList()) }.flowOn(Dispatchers.Default)

    /** Before X days have passed, "not opened" means not opened since installation. */
    private fun observeUnopened(settings: AppSettings, albumId: String?) =
        observeAtCutoff(settings.cleanerUnopenedDays) { cutoff ->
            media.observeCleanerCandidates(CleanerCategory.UNOPENED_LARGE, albumId, cutoff, settings.cleanerLargeBytes)
                .map { rows ->
                    val remaining = cleanerDaysRemaining(installedAtMs, clock(), settings.cleanerUnopenedDays)
                    singles(CleanerCategory.UNOPENED_LARGE, rows.map { it.item })
                        .copy(daysRemaining = remaining, countedSinceMs = installedAtMs.takeIf { remaining > 0 })
                }
        }.distinctUntilChanged()

    private fun observeScreenshots(settings: AppSettings, albumId: String?) =
        observeAtCutoff(settings.cleanerScreenshotDays) { cutoff ->
            media.observeCleanerCandidates(CleanerCategory.OLD_SCREENSHOTS, albumId, cutoff).map { rows ->
                CleanerCategoryResult(CleanerCategory.OLD_SCREENSHOTS, rows.groupBy { it.sourceApp }.values.map { group ->
                    val source = group.first()
                    CleanerGroup(group.map { it.item }, source = source.sourceLabel ?: source.sourceApp)
                })
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> observeAtCutoff(days: Int, query: (Long) -> Flow<T>): Flow<T> = flow {
        val interval = Duration.ofDays(days.toLong()).toMillis()
        while (true) {
            emit(clock() - interval)
            delay(60_000)
        }
    }.flatMapLatest(query)

    suspend fun ignore(category: CleanerCategory, ids: Set<String>) {
        val now = clock()
        metadata.putIgnores(ids.map { CleanerIgnoreEntity(it, category, now) })
    }

    suspend fun clearIgnores() = metadata.clearCleanerIgnores()

    fun observeVisibleItem(mediaId: String) = media.observeStatsItem(mediaId, includeHidden = false)

    suspend fun albumFor(mediaId: String) = observeVisibleItem(mediaId).first()
}

internal fun cleanerDaysRemaining(installedAtMs: Long, now: Long, days: Int): Int {
    val remaining = (Duration.ofDays(days.toLong()).toMillis() - (now - installedAtMs).coerceAtLeast(0)).coerceAtLeast(0)
    return ((remaining + 86_399_999L) / 86_400_000L).toInt()
}

private fun singles(category: CleanerCategory, items: List<GridMediaItem>) =
    CleanerCategoryResult(category, items.map { CleanerGroup(listOf(it)) })

private fun Sequence<GridMediaItem>.totalBytes() =
    fold(0L) { total, item -> total + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - total) }
