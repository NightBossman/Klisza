package pl.nightbosman.klisza.viewer

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import java.io.IOException
import java.util.concurrent.Executors
import pl.nightbosman.klisza.core.media.MotionPhoto

// One executor serializes MediaPlayer setup and release so surface teardown cannot race preparation.
private val motionPhotoExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "klisza-motion-photo").apply { isDaemon = true }
}

internal class MotionPhotoView(context: Context, private val uri: Uri, private val photo: MotionPhoto,
    private val onFrame: () -> Unit, private val onEnd: () -> Unit) : TextureView(context), TextureView.SurfaceTextureListener {
    private val lock = Any()
    private var released = false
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
        val surface = Surface(texture)
        synchronized(lock) {
            if (released) {
                surface.release()
                return
            }
            videoSurface = surface
        }
        val resolver = context.applicationContext.contentResolver
        motionPhotoExecutor.execute {
            val playback = MediaPlayer()
            val attached = synchronized(lock) {
                if (released) false else {
                    player = playback
                    true
                }
            }
            if (!attached) {
                playback.release()
                return@execute
            }
            try {
                val asset = resolver.openAssetFileDescriptor(uri, "r") ?: throw IOException("Media unavailable")
                asset.use {
                    if (it.length < photo.offset + photo.length) throw IOException("Motion photo changed")
                    playback.setDataSource(it.fileDescriptor, it.startOffset + photo.offset, photo.length)
                }
                if (synchronized(lock) { released }) {
                    playback.release()
                    return@execute
                }
                playback.setSurface(surface)
                playback.setVolume(0f, 0f)
                playback.setOnVideoSizeChangedListener { _, w, h ->
                    post {
                        videoWidth = w
                        videoHeight = h
                        fitVideo(this.width, this.height)
                    }
                }
                playback.setOnInfoListener { _, what, _ ->
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) post { onFrame() }
                    false
                }
                playback.setOnPreparedListener { prepared ->
                    try {
                        synchronized(lock) { if (!released && player === prepared) prepared.start() }
                    } catch (_: IllegalStateException) {
                        fail()
                    }
                }
                playback.setOnCompletionListener { post { onEnd() } }
                playback.setOnErrorListener { _, _, _ -> post { onEnd() }; true }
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
        post { onEnd() }
    }

    fun release() {
        val (oldPlayer, oldSurface) = synchronized(lock) {
            released = true
            val p = player
            val s = videoSurface
            player = null
            videoSurface = null
            p to s
        }
        if (oldPlayer != null || oldSurface != null) {
            motionPhotoExecutor.execute {
                oldPlayer?.release()
                oldSurface?.release()
            }
        }
    }
}
