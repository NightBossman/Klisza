package pl.nightbosman.klisza.viewer

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaDropdownMenu
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaMotion
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.icons.CircleCheck
import pl.nightbosman.klisza.core.designsystem.icons.Gauge
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Play
import pl.nightbosman.klisza.core.designsystem.icons.Volume2
import pl.nightbosman.klisza.core.designsystem.icons.VolumeOff
import pl.nightbosman.klisza.core.designsystem.icons.VolumeX
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource

private const val SHORT_VIDEO_LIMIT_MS = 30_000L

internal fun shouldLoopVideo(durationMs: Long) = durationMs in 1..SHORT_VIDEO_LIMIT_MS

internal fun resumableVideoPosition(durationMs: Long, positionMs: Long): Long? =
    if (durationMs > SHORT_VIDEO_LIMIT_MS) positionMs.takeIf { it in 1 until durationMs } ?: 0L else null

internal enum class AudioIndicator { MUTED, ON, NO_TRACK }

internal enum class ViewerVideoSpeed(val multiplier: Float, val label: Int) {
    HALF(.5f, R.string.viewer_video_speed_half),
    NORMAL(1f, R.string.viewer_video_speed_normal),
    ONE_AND_HALF(1.5f, R.string.viewer_video_speed_one_and_half),
    DOUBLE(2f, R.string.viewer_video_speed_double),
}

private val viewerAudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

internal class SharedViewerPlayer(val player: ExoPlayer) {
    var owner: ViewerVideoPlayback? = null
    fun release() {
        owner = null
        player.release()
    }
}

@OptIn(UnstableApi::class)
internal fun createSharedViewerPlayer(context: Context): SharedViewerPlayer =
    SharedViewerPlayer(ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(viewerAudioAttributes, false)
        .setHandleAudioBecomingNoisy(true)
        .build())

@OptIn(UnstableApi::class)
internal class ViewerVideoPlayback(context: Context, uri: Uri, initiallyMuted: Boolean, initialPositionMs: Long = 0,
    private val savePosition: (Long) -> Unit = {}, private val sharedPlayer: SharedViewerPlayer? = null) : Player.Listener {
    private val player = sharedPlayer?.player ?: createSharedViewerPlayer(context).player
    private val mainHandler = Handler(Looper.getMainLooper())
    private var attachedView: TextureView? = null
    private var lastScrubSeekUptimeMs = 0L
    private var pendingScrubPositionMs: Long? = null
    private var hasAudio by mutableStateOf<Boolean?>(null)
    private var muted by mutableStateOf(initiallyMuted)
    private var fade = 1f
    private var positionChanged = false
    private var savedPositionMs = initialPositionMs
    private var scrubOriginMs by mutableStateOf<Long?>(null)
    private val activeOwner: Boolean get() = sharedPlayer == null || sharedPlayer.owner === this
    private val pendingScrubSeek = Runnable {
        val pending = pendingScrubPositionMs ?: return@Runnable
        pendingScrubPositionMs = null
        if (scrubOriginMs != null && activeOwner && durationMs > 0) {
            lastScrubSeekUptimeMs = SystemClock.uptimeMillis()
            player.seekTo(pending.coerceIn(0, durationMs - 1))
        }
    }
    val scrubbing: Boolean get() = scrubOriginMs != null
    val positionMs: Long get() = player.currentPosition
    var durationMs by mutableLongStateOf(C.TIME_UNSET)
        private set
    var playheadMs by mutableLongStateOf(initialPositionMs)
        private set
    var canSeek by mutableStateOf(false)
        private set
    val audioIndicator: AudioIndicator? get() = hasAudio?.let {
        when {
            !it -> AudioIndicator.NO_TRACK
            muted -> AudioIndicator.MUTED
            else -> AudioIndicator.ON
        }
    }
    var speed by mutableStateOf(ViewerVideoSpeed.NORMAL)
        private set
    var videoSize by mutableStateOf(VideoSize.UNKNOWN)
        private set
    var frameVisible by mutableStateOf(false)
        private set
    var playing by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    init {
        if (sharedPlayer != null) {
            sharedPlayer.owner?.onSuperseded()
            sharedPlayer.owner = this
            player.stop()
            player.clearMediaItems()
            player.playWhenReady = false
            player.repeatMode = Player.REPEAT_MODE_OFF
            player.setPlaybackSpeed(1f)
            player.setScrubbingModeEnabled(false)
            player.setSeekParameters(SeekParameters.EXACT)
        }
        // Only claim audio focus when unmuted so muted previews do not pause background music.
        player.setAudioAttributes(viewerAudioAttributes, !muted)
        player.addListener(this)
        applyVolume()
        player.setMediaItem(MediaItem.fromUri(uri), initialPositionMs)
        player.prepare()
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (!activeOwner) return
        if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
            durationMs = player.duration
            player.repeatMode = if (shouldLoopVideo(durationMs)) Player.REPEAT_MODE_ONE
                else Player.REPEAT_MODE_OFF
        }
        val wantsPlayback = player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playerError == null
        if (playing && !wantsPlayback) checkpointPosition()
        playing = wantsPlayback
        failed = player.playerError != null
        canSeek = !failed && durationMs > 0 && player.isCurrentMediaItemSeekable
        updatePlayhead()
    }

    override fun onTracksChanged(tracks: Tracks) {
        if (scrubOriginMs == null) hasAudio = if (tracks.isEmpty) null else tracks.containsType(C.TRACK_TYPE_AUDIO)
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        // A disabled renderer reports an unknown size near the end; a square fallback would shrink the frame.
        if (videoSize.width > 0 && videoSize.height > 0) this.videoSize = videoSize
    }

    override fun onRenderedFirstFrame() {
        frameVisible = true
    }

    fun togglePlaying() {
        if (!activeOwner) return
        if (playing) pause()
        else {
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            positionChanged = true
            player.play()
        }
    }

    fun pause() {
        if (!activeOwner) return
        cancelScrub()
        player.pause()
        checkpointPosition()
    }

    fun updatePlayhead() {
        if (!activeOwner || scrubOriginMs != null) return
        val position = positionMs
        playheadMs = if (durationMs > 1 && position == durationMs - 1) durationMs else position
    }

    fun beginScrub(): Boolean {
        if (!activeOwner || !canSeek || scrubOriginMs != null) return false
        pause()
        scrubOriginMs = positionMs
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        player.setScrubbingModeEnabled(true)
        return true
    }

    fun previewScrub(position: Long) {
        if (!activeOwner || scrubOriginMs == null || position == playheadMs || durationMs <= 0) return
        playheadMs = position
        val now = SystemClock.uptimeMillis()
        val elapsed = now - lastScrubSeekUptimeMs
        if (elapsed >= SCRUB_SEEK_INTERVAL_MS) {
            cancelPendingScrub()
            lastScrubSeekUptimeMs = now
            player.seekTo(position.coerceIn(0, durationMs - 1))
        } else {
            pendingScrubPositionMs = position
            mainHandler.removeCallbacks(pendingScrubSeek)
            mainHandler.postDelayed(pendingScrubSeek, SCRUB_SEEK_INTERVAL_MS - elapsed)
        }
    }

    fun finishScrub(position: Long) {
        cancelPendingScrub()
        if (scrubOriginMs == null || !activeOwner) return
        scrubOriginMs = null
        lastScrubSeekUptimeMs = 0L
        player.setScrubbingModeEnabled(false)
        player.setSeekParameters(SeekParameters.EXACT)
        seekPaused(position)
    }

    fun cancelScrub() {
        scrubOriginMs?.let(::finishScrub)
    }

    fun seekPaused(position: Long): Boolean {
        if (!activeOwner || !canSeek || scrubOriginMs != null) return false
        player.pause()
        positionChanged = true
        player.seekTo(position.coerceIn(0, durationMs - 1))
        updatePlayhead()
        checkpointPosition()
        return true
    }

    fun changeMuted(muted: Boolean) {
        if (this.muted == muted) return
        this.muted = muted
        if (activeOwner) {
            player.setAudioAttributes(viewerAudioAttributes, !muted)
            applyVolume()
        }
    }

    /** Lowers the sound while the page leaves the screen, so it fades instead of stopping abruptly. */
    fun changeFade(value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == fade) return
        fade = next
        if (activeOwner) applyVolume()
    }

    private fun applyVolume() {
        player.volume = if (muted) 0f else fade
    }

    /** The current frame at half size, for the closing animation that the video surface cannot follow. */
    fun snapshot(): Bitmap? = attachedView?.takeIf { frameVisible && it.isAvailable && it.width > 1 && it.height > 1 }
        ?.let { it.getBitmap(it.width / 2, it.height / 2) }

    fun changeSpeed(speed: ViewerVideoSpeed) {
        if (!activeOwner) return
        player.setPlaybackSpeed(speed.multiplier)
        this.speed = speed
    }

    fun attach(view: TextureView) {
        if (!activeOwner) return
        attachedView = view
        player.setVideoTextureView(view)
    }

    private fun cancelPendingScrub() {
        pendingScrubPositionMs = null
        mainHandler.removeCallbacks(pendingScrubSeek)
    }

    private fun onSuperseded() {
        cancelPendingScrub()
        checkpointPosition()
        scrubOriginMs = null
        canSeek = false
        player.removeListener(this)
        attachedView?.let(player::clearVideoTextureView)
        attachedView = null
    }

    fun release() {
        cancelPendingScrub()
        val ownsPlayer = activeOwner
        if (ownsPlayer) checkpointPosition()
        scrubOriginMs = null
        canSeek = false
        player.removeListener(this)
        if (sharedPlayer != null) {
            if (ownsPlayer) {
                player.stop()
                player.clearMediaItems()
                attachedView?.let(player::clearVideoTextureView)
                sharedPlayer.owner = null
            }
            attachedView = null
        } else {
            player.release()
        }
    }

    private fun checkpointPosition() {
        if (!positionChanged) return
        val position = scrubOriginMs ?: if (player.playbackState == Player.STATE_ENDED) 0L else positionMs
        val checkpoint = resumableVideoPosition(durationMs, position) ?: return
        if (checkpoint != savedPositionMs) {
            savePosition(checkpoint)
            savedPositionMs = checkpoint
        }
    }
}

@Composable
internal fun rememberViewerVideo(uri: Uri, muted: Boolean, loadPosition: suspend () -> Long,
    savePosition: (Long) -> Unit, sharedPlayer: SharedViewerPlayer? = null): ViewerVideoPlayback? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentMuted by rememberUpdatedState(muted)
    val currentSave by rememberUpdatedState(savePosition)
    return key(context, lifecycle, uri) {
        val playback by produceState<ViewerVideoPlayback?>(null) {
            val initialPosition = loadPosition()
            // ExoPlayer and lifecycle observers must stay on the main looper after the suspended position read.
            withContext(Dispatchers.Main.immediate) {
                val player = ViewerVideoPlayback(context, uri, currentMuted, initialPosition, { currentSave(it) }, sharedPlayer)
                val lifecycleObserver = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_PAUSE) player.pause()
                }
                lifecycle.addObserver(lifecycleObserver)
                try {
                    value = player
                    awaitCancellation()
                } finally {
                    lifecycle.removeObserver(lifecycleObserver)
                    player.release()
                }
            }
        }
        SideEffect { playback?.changeMuted(muted) }
        playback
    }
}

@Composable
internal fun ViewerVideoFrame(playback: ViewerVideoPlayback, modifier: Modifier = Modifier,
    fallbackAspectRatio: Float? = null) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val aspectRatio = playback.videoSize.aspectRatio(fallbackAspectRatio)
        val width = minOf(maxWidth, maxHeight * aspectRatio)
        AndroidView(factory = { context ->
            TextureView(context).apply {
                importantForAccessibility = TextureView.IMPORTANT_FOR_ACCESSIBILITY_NO
                isOpaque = true
                keepScreenOn = playback.playing
                playback.attach(this)
            }
        }, update = { view ->
            if (view.keepScreenOn != playback.playing) view.keepScreenOn = playback.playing
        }, modifier = Modifier.size(width, width / aspectRatio))
    }
}

/** Only a paused video shows a button; while it plays, a tap anywhere on the page pauses it. */
@Composable
internal fun ViewerVideoPlayButton(playback: ViewerVideoPlayback, modifier: Modifier = Modifier) {
    val visible = !playback.playing && !playback.scrubbing
    val animations = LocalKliszaAnimationsEnabled.current
    val alpha by animateFloatAsState(if (visible) 1f else 0f,
        if (animations) KliszaMotion.viewerEffects() else snap(), label = "videoPlayAlpha")
    if (!visible && alpha <= 0.004f) return
    val semanticsModifier = if (visible) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }
    Box(modifier.graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }.then(semanticsModifier),
        contentAlignment = Alignment.Center) {
        IconButton(playback::togglePlaying, videoControl(Modifier).testTag("viewer_video_play"),
            enabled = visible && !playback.failed) {
            Icon(KliszaIcons.Play, stringResource(R.string.viewer_video_play),
                Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
        }
    }
}

private const val SCRUB_SEEK_INTERVAL_MS = 33L

internal fun videoAspectRatio(width: Int, height: Int, pixelRatio: Float = 1f, fallback: Float? = null): Float = when {
    width > 0 && height > 0 && pixelRatio.isFinite() && pixelRatio > 0f -> width * pixelRatio / height
    fallback != null && fallback.isFinite() && fallback > 0f -> fallback
    else -> 1f
}

private fun VideoSize.aspectRatio(fallback: Float?): Float = videoAspectRatio(width, height, pixelWidthHeightRatio, fallback)

@Composable
internal fun ViewerVideoControls(playback: ViewerVideoPlayback, onMuted: ((Boolean) -> Unit)?, bottomBarHeight: Dp,
    modifier: Modifier = Modifier, fallbackAspectRatio: Float? = null, onNotice: (String) -> Unit = {}) {
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val volumeMessage = stringResource(R.string.viewer_video_system_muted)
    BoxWithConstraints(modifier) {
        val safe = viewerStableInsets.asPaddingValues()
        val end = safe.calculateEndPadding(LocalLayoutDirection.current)
        val bottom = safe.calculateBottomPadding()
        val aspect = playback.videoSize.aspectRatio(fallbackAspectRatio)
        val width = minOf(maxWidth, maxHeight * aspect)
        val height = width / aspect
        val bottomChrome = maxOf(bottom + KliszaSpacing.touchTarget, bottomBarHeight)
        val controlBottom = maxOf(bottomChrome, (maxHeight - height) / 2)
        val controlEnd = maxOf(end + KliszaSpacing.screen, (maxWidth - width) / 2)
        Row(Modifier.align(Alignment.BottomEnd).padding(end = controlEnd, bottom = controlBottom),
            horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            VideoSpeedButton(playback)
            playback.audioIndicator?.let { indicator ->
                VideoAudioButton(indicator, onMuted != null) {
                    val mute = indicator == AudioIndicator.ON
                    onMuted?.invoke(mute)
                    if (!mute && audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                        onNotice(volumeMessage)
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoAudioButton(indicator: AudioIndicator, enabled: Boolean, onClick: () -> Unit) {
    val (icon, label) = when (indicator) {
        AudioIndicator.MUTED -> KliszaIcons.VolumeX to R.string.viewer_video_unmute
        AudioIndicator.ON -> KliszaIcons.Volume2 to R.string.viewer_video_mute
        AudioIndicator.NO_TRACK -> KliszaIcons.VolumeOff to R.string.viewer_video_no_audio
    }
    val hasAudio = indicator != AudioIndicator.NO_TRACK
    val background = if (hasAudio) KliszaSpecialColors.viewerAudioScrim else KliszaSpecialColors.viewerScrimBottom
    val tint = if (hasAudio) KliszaSpecialColors.viewerContent else KliszaSpecialColors.viewerAudioUnavailable
    IconButton(onClick, Modifier.size(KliszaSpacing.touchTarget).background(background, CircleShape)
        .testTag("viewer_video_audio"), enabled = enabled && hasAudio) {
        Icon(icon, stringResource(label), Modifier.size(KliszaIconSizes.viewerAudio), tint = tint)
    }
}

@Composable
private fun VideoSpeedButton(playback: ViewerVideoPlayback) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = stringResource(playback.speed.label)
    val speedDescription = stringResource(R.string.viewer_video_speed, currentLabel)
    Box {
        IconButton({ expanded = true }, videoControl(Modifier).testTag("viewer_video_speed")) {
            if (playback.speed == ViewerVideoSpeed.NORMAL) {
                Icon(KliszaIcons.Gauge, speedDescription,
                    Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
            } else {
                Text(currentLabel, Modifier.clearAndSetSemantics { contentDescription = speedDescription },
                    color = KliszaSpecialColors.viewerContent,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            }
        }
        KliszaDropdownMenu(expanded, { expanded = false }) {
            val activeColor = MaterialTheme.colorScheme.primary
            ViewerVideoSpeed.entries.forEach { speed ->
                val isSelected = speed == playback.speed
                DropdownMenuItem(text = {
                    Text(stringResource(speed.label),
                        color = if (isSelected) activeColor else Color.Unspecified,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                }, trailingIcon = if (isSelected) ({
                    Icon(KliszaIcons.CircleCheck, null, Modifier.size(KliszaIconSizes.action), tint = activeColor)
                }) else null,
                    onClick = { playback.changeSpeed(speed); expanded = false },
                    modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget)
                        .semantics { selected = isSelected })
            }
        }
    }
}

private fun videoControl(modifier: Modifier) =
    modifier.size(KliszaSpacing.touchTarget).background(KliszaSpecialColors.viewerScrimBottom, CircleShape)
