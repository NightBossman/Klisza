package pl.nightbosman.klisza.viewer

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import java.io.IOException
import pl.nightbosman.klisza.core.media.MotionPhoto

internal class MotionPhotoView(context: Context, private val uri: Uri, private val photo: MotionPhoto,
    private val onFrame: () -> Unit, private val onEnd: () -> Unit) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var videoSurface: Surface? = null
    private var videoWidth = 0
    private var videoHeight = 0

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        val surface = Surface(texture).also { videoSurface = it }
        val playback = MediaPlayer().also { player = it }
        try {
            val asset = context.contentResolver.openAssetFileDescriptor(uri, "r") ?: throw IOException("Media unavailable")
            asset.use {
                if (it.length < photo.offset + photo.length) throw IOException("Motion photo changed")
                playback.setDataSource(it.fileDescriptor, it.startOffset + photo.offset, photo.length)
            }
            playback.setSurface(surface)
            playback.setVolume(0f, 0f)
            playback.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                fitVideo(this.width, this.height)
            }
            playback.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onFrame()
                false
            }
            playback.setOnPreparedListener { it.start() }
            playback.setOnCompletionListener { onEnd() }
            playback.setOnErrorListener { _, _, _ -> onEnd(); true }
            playback.prepareAsync()
        } catch (_: IOException) {
            fail()
        } catch (_: IllegalArgumentException) {
            fail()
        } catch (_: IllegalStateException) {
            fail()
        } catch (_: SecurityException) {
            fail()
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = fitVideo(width, height)
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    private fun fitVideo(width: Int, height: Int) {
        if (videoWidth <= 0 || videoHeight <= 0 || width <= 0 || height <= 0) return
        val fit = minOf(width.toFloat() / videoWidth, height.toFloat() / videoHeight)
        setTransform(Matrix().apply {
            setScale(videoWidth * fit / width, videoHeight * fit / height, width / 2f, height / 2f)
        })
    }

    private fun fail() {
        release()
        onEnd()
    }

    fun release() {
        player?.release()
        player = null
        videoSurface?.release()
        videoSurface = null
    }
}
