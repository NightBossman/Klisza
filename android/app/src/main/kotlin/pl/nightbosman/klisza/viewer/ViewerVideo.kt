package pl.nightbosman.klisza.viewer

import android.content.Context
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Pause
import pl.nightbosman.klisza.core.designsystem.icons.Play
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource

internal const val SHORT_VIDEO_LIMIT_MS = 30_000L

internal class ViewerVideoPlayback(context: Context, uri: Uri) : Player.Listener {
    private val player = ExoPlayer.Builder(context).setAudioAttributes(AudioAttributes.DEFAULT, true).build()
    var videoSize by mutableStateOf(VideoSize.UNKNOWN)
        private set
    var frameVisible by mutableStateOf(false)
        private set
    var playing by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    init {
        player.addListener(this)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
            player.repeatMode = if (player.duration in 1..SHORT_VIDEO_LIMIT_MS) Player.REPEAT_MODE_ONE
                else Player.REPEAT_MODE_OFF
        }
        playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        failed = player.playerError != null
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        this.videoSize = videoSize
    }

    override fun onRenderedFirstFrame() {
        frameVisible = true
    }

    fun togglePlaying() {
        if (playing) player.pause()
        else {
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
        }
    }

    fun attach(view: TextureView) {
        player.setVideoTextureView(view)
    }

    fun release() {
        player.removeListener(this)
        player.release()
    }
}

@Composable
internal fun rememberViewerVideo(uri: Uri): ViewerVideoPlayback? {
    val context = LocalContext.current
    var playback by remember(context, uri) { mutableStateOf<ViewerVideoPlayback?>(null) }
    DisposableEffect(context, uri) {
        val player = ViewerVideoPlayback(context, uri)
        playback = player
        onDispose {
            playback = null
            player.release()
        }
    }
    return playback
}

@Composable
internal fun ViewerVideoFrame(playback: ViewerVideoPlayback, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val videoSize = playback.videoSize
        val aspectRatio = if (videoSize.height > 0 && videoSize.width > 0)
            videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height else 1f
        val width = minOf(maxWidth, maxHeight * aspectRatio)
        AndroidView(factory = { context ->
            TextureView(context).apply {
                importantForAccessibility = TextureView.IMPORTANT_FOR_ACCESSIBILITY_NO
                isOpaque = false
                playback.attach(this)
            }
        }, modifier = Modifier.size(width, width / aspectRatio))
    }
}

@Composable
internal fun ViewerVideoPlayButton(playback: ViewerVideoPlayback, modifier: Modifier = Modifier) {
    IconButton(playback::togglePlaying, modifier.size(KliszaSpacing.touchTarget)
        .background(KliszaSpecialColors.viewerScrimBottom, CircleShape).testTag("viewer_video_play")) {
        Icon(if (playback.playing) KliszaIcons.Pause else KliszaIcons.Play,
            stringResource(if (playback.playing) R.string.viewer_video_pause else R.string.viewer_video_play),
            Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
    }
}
