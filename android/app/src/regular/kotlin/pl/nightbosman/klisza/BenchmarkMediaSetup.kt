package pl.nightbosman.klisza

object BenchmarkMediaSetup {
    const val isolated = false
    fun thumbnailUri(@Suppress("UNUSED_PARAMETER") context: android.content.Context,
        item: pl.nightbosman.klisza.core.model.GridMediaItem): android.net.Uri = android.content.ContentUris.withAppendedId(
        android.provider.MediaStore.Files.getContentUri(item.volumeName), requireNotNull(item.mediaStoreId))
    fun indexSource(context: android.content.Context) = pl.nightbosman.klisza.core.media.AndroidMediaStoreSource(context)
    suspend fun enrichmentUri(@Suppress("UNUSED_PARAMETER") context: android.content.Context,
        item: pl.nightbosman.klisza.core.data.MediaItemEntity): android.net.Uri = android.content.ContentUris.withAppendedId(
        android.provider.MediaStore.Files.getContentUri(item.volumeName), requireNotNull(item.mediaStoreId))
    fun prepare(@Suppress("UNUSED_PARAMETER") activity: MainActivity) = false
}
