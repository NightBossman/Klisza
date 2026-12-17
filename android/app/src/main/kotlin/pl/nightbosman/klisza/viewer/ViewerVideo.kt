package pl.nightbosman.klisza.viewer

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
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

@OptIn(UnstableApi::class)
internal fun createSharedViewerPlayer(context: Context): ExoPlayer =
    ExoPlayer.Builder(context.applicationContext).setAudioAttributes(AudioAttributes.DEFAULT, true).build()

@OptIn(UnstableApi::class)
internal class ViewerVideoPlayback(context: Context, uri: Uri, initiallyMuted: Boolean, initialPositionMs: Long = 0,
    private val savePosition: (Long) -> Unit = {}, private val sharedPlayer: ExoPlayer? = null) : Player.Listener {
    private val player = sharedPlayer ?: createSharedViewerPlayer(context)
    private var attachedView: TextureView? = null
    private var lastScrubSeekUptimeMs = 0L
    private var hasAudio by mutableStateOf<Boolean?>(null)
    private var muted by mutableStateOf(initiallyMuted)
    private var fade = 1f
    private var positionChanged = false
    private var savedPositionMs = initialPositionMs
    private var scrubOriginMs by mutableStateOf<Long?>(null)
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
            player.stop()
            player.clearMediaItems()
            player.playWhenReady = false
            player.setPlaybackSpeed(1f)
            player.setScrubbingModeEnabled(false)
            player.setSeekParameters(SeekParameters.EXACT)
        }
        player.addListener(this)
        applyVolume()
        player.setMediaItem(MediaItem.fromUri(uri), initialPositionMs)
        player.prepare()
    }

    override fun onEvents(player: Player, events: Player.Events) {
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
        if (playing) pause()
        else {
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            positionChanged = true
            player.play()
        }
    }

    fun pause() {
        cancelScrub()
        player.pause()
        checkpointPosition()
    }

    fun updatePlayhead() {
        if (scrubOriginMs != null) return
        val position = positionMs
        playheadMs = if (durationMs > 1 && position == durationMs - 1) durationMs else position
    }

    fun beginScrub(): Boolean {
        if (!canSeek || scrubOriginMs != null) return false
        pause()
        scrubOriginMs = positionMs
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        player.setScrubbingModeEnabled(true)
        return true
    }

    fun previewScrub(position: Long) {
        if (scrubOriginMs == null || position == playheadMs) return
        playheadMs = position
        val now = SystemClock.uptimeMillis()
        if (now - lastScrubSeekUptimeMs >= SCRUB_SEEK_INTERVAL_MS) {
            lastScrubSeekUptimeMs = now
            player.seekTo(position.coerceIn(0, durationMs - 1))
        }
    }

    fun finishScrub(position: Long) {
        if (scrubOriginMs == null) return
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
        if (!canSeek || scrubOriginMs != null) return false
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
        applyVolume()
    }

    /** Lowers the sound while the page leaves the screen, so it fades instead of stopping abruptly. */
    fun changeFade(value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == fade) return
        fade = next
        applyVolume()
    }

    private fun applyVolume() {
        player.volume = if (muted) 0f else fade
    }

    /** The current frame at half size, for the closing animation that the video surface cannot follow. */
    fun snapshot(): Bitmap? = attachedView?.takeIf { frameVisible && it.isAvailable && it.width > 1 && it.height > 1 }
        ?.let { it.getBitmap(it.width / 2, it.height / 2) }

    fun changeSpeed(speed: ViewerVideoSpeed) {
        player.setPlaybackSpeed(speed.multiplier)
        this.speed = speed
    }

    fun attach(view: TextureView) {
        attachedView = view
        player.setVideoTextureView(view)
    }

    fun release() {
        checkpointPosition()
        scrubOriginMs = null
        canSeek = false
        player.removeListener(this)
        if (sharedPlayer != null) {
            player.stop()
            player.clearMediaItems()
            attachedView?.let(player::clearVideoTextureView)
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
    savePosition: (Long) -> Unit, sharedPlayer: ExoPlayer? = null): ViewerVideoPlayback? {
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
internal fun ViewerVideoFrame(playback: ViewerVideoPlayback, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val aspectRatio = playback.videoSize.aspectRatio
        val width = minOf(maxWidth, maxHeight * aspectRatio)
        AndroidView(factory = { context ->
            TextureView(context).apply {
                importantForAccessibility = TextureView.IMPORTANT_FOR_ACCESSIBILITY_NO
                isOpaque = true
                playback.attach(this)
            }
        }, modifier = Modifier.size(width, width / aspectRatio))
    }
}

/** Only a paused video shows a button; while it plays, a tap anywhere on the page pauses it. */
@Composable
internal fun ViewerVideoPlayButton(playback: ViewerVideoPlayback, modifier: Modifier = Modifier) {
    if (playback.playing || playback.scrubbing) return
    Box(modifier, contentAlignment = Alignment.Center) {
        IconButton(playback::togglePlaying, videoControl(Modifier).testTag("viewer_video_play"),
            enabled = !playback.failed) {
            Icon(KliszaIcons.Play, stringResource(R.string.viewer_video_play),
                Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
        }
    }
}

private const val SCRUB_SEEK_INTERVAL_MS = 33L

private val VideoSize.aspectRatio: Float
    get() = if (width > 0 && height > 0) width * pixelWidthHeightRatio / height else 1f

@Composable
internal fun ViewerVideoControls(playback: ViewerVideoPlayback, onMuted: ((Boolean) -> Unit)?, bottomBarHeight: Dp,
    modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val scope = rememberCoroutineScope()
    val notice = remember { SnackbarHostState() }
    val volumeMessage = stringResource(R.string.viewer_video_system_muted)
    BoxWithConstraints(modifier) {
        val safe = viewerStableInsets.asPaddingValues()
        val end = safe.calculateEndPadding(LocalLayoutDirection.current)
        val bottom = safe.calculateBottomPadding()
        val aspect = playback.videoSize.aspectRatio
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
                        scope.launch { notice.showSnackbar(volumeMessage) }
                    }
                }
            }
        }
        SnackbarHost(notice, Modifier.align(Alignment.BottomCenter)
            .padding(bottom = bottomChrome + KliszaSpacing.touchTarget)
            .padding(horizontal = KliszaSpacing.screen))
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
    Box {
        IconButton({ expanded = true }, videoControl(Modifier).testTag("viewer_video_speed")) {
            Icon(KliszaIcons.Gauge, stringResource(R.string.viewer_video_speed, stringResource(playback.speed.label)),
                Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
        }
        DropdownMenu(expanded, { expanded = false }) {
            ViewerVideoSpeed.entries.forEach { speed ->
                DropdownMenuItem(text = { Text(stringResource(speed.label)) },
                    onClick = { playback.changeSpeed(speed); expanded = false },
                    modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget)
                        .semantics { selected = speed == playback.speed })
            }
        }
    }
}

private fun videoControl(modifier: Modifier) =
    modifier.size(KliszaSpacing.touchTarget).background(KliszaSpecialColors.viewerScrimBottom, CircleShape)
