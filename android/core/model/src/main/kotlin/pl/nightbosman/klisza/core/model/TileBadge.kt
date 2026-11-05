package pl.nightbosman.klisza.core.model

enum class TileBadge { IMAGE, VIDEO, ANIMATION, MOTION_PHOTO, HDR, RAW }

fun GridMediaItem.typeBadge(sparse: Boolean = false): TileBadge? = when {
    mimeType in setOf("image/x-adobe-dng", "image/x-dng", "image/dng", "image/x-canon-cr2",
        "image/x-nikon-nef", "image/x-sony-arw", "image/x-panasonic-rw2", "image/x-olympus-orf", "image/x-pentax-pef") -> TileBadge.RAW
    isMotionPhoto -> TileBadge.MOTION_PHOTO
    isHdr -> TileBadge.HDR
    isAnimated || detectedFormat == "GIF" || mimeType == "image/gif" -> TileBadge.ANIMATION
    mediaType == MediaType.VIDEO -> TileBadge.VIDEO
    sparse -> null
    else -> TileBadge.IMAGE
}

fun mediaDuration(durationMs: Long): String {
    val seconds = durationMs.coerceAtLeast(0) / 1000
    return if (seconds < 3600) "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
        else "${seconds / 3600}:${(seconds / 60 % 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
}
