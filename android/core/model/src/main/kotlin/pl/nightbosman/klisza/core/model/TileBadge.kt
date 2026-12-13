package pl.nightbosman.klisza.core.model

enum class TileBadge { IMAGE, VIDEO, ANIMATION, MOTION_PHOTO, HDR, RAW }

private val RAW_MIME_TYPES = hashSetOf(
    "image/x-adobe-dng", "image/x-dng", "image/dng", "image/x-canon-cr2",
    "image/x-nikon-nef", "image/x-sony-arw", "image/x-panasonic-rw2",
    "image/x-olympus-orf", "image/x-pentax-pef",
)

fun GridMediaItem.typeBadge(sparse: Boolean = false): TileBadge? = when {
    mimeType in RAW_MIME_TYPES -> TileBadge.RAW
    isMotionPhoto -> TileBadge.MOTION_PHOTO
    isHdr -> TileBadge.HDR
    isAnimated || detectedFormat == "GIF" || mimeType == "image/gif" -> TileBadge.ANIMATION
    mediaType == MediaType.VIDEO -> TileBadge.VIDEO
    sparse -> null
    else -> TileBadge.IMAGE
}

fun mediaDuration(durationMs: Long): String {
    val seconds = durationMs.coerceAtLeast(0) / 1000
    val sec = (seconds % 60).toInt()
    val min = ((seconds / 60) % 60).toInt()
    val hours = seconds / 3600
    return StringBuilder(8).apply {
        if (hours > 0) {
            append(hours).append(':')
            if (min < 10) append('0')
        }
        append(min).append(':')
        if (sec < 10) append('0')
        append(sec)
    }.toString()
}
