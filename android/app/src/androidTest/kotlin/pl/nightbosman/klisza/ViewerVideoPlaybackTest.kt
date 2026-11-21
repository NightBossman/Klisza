package pl.nightbosman.klisza

import android.net.Uri
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.viewer.AudioIndicator
import pl.nightbosman.klisza.viewer.ViewerVideoPlayback
import pl.nightbosman.klisza.viewer.ViewerVideoSpeed

class ViewerVideoPlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun shortVideoPreparesSilentlyWithoutAutoplayAndLoopsAfterPlay() = withVideo("landscape.mp4") { video ->
        waitFor { video.audioIndicator == AudioIndicator.MUTED && video.durationMs in 1_950L..2_050L }
        instrumentation.runOnMainSync {
            assertFalse(video.playing)
            assertEquals(0L, video.positionMs)
            video.changeMuted(false)
            assertEquals(AudioIndicator.ON, video.audioIndicator)
            video.changeMuted(true)
            ViewerVideoSpeed.entries.forEach { speed ->
                video.changeSpeed(speed)
                assertEquals(speed, video.speed)
            }
            video.togglePlaying()
        }
        waitFor { video.playing && video.positionMs > 500L }
        waitFor { video.playing && video.positionMs < 400L }
        instrumentation.runOnMainSync { video.togglePlaying() }
        waitFor { !video.playing }
    }

    @Test fun videoWithoutAudioKeepsTheNoTrackStateWhenMuteChanges() = withVideo("portrait.webm") { video ->
        waitFor { video.audioIndicator == AudioIndicator.NO_TRACK }
        instrumentation.runOnMainSync {
            video.changeMuted(false)
            assertEquals(AudioIndicator.NO_TRACK, video.audioIndicator)
            assertFalse(video.playing)
        }
    }

    @Test fun scrubbingPausesPlaybackAndReleaseSeeksToTheRequestedPosition() = withVideo("landscape.mp4") { video ->
        waitFor { video.canSeek && video.audioIndicator == AudioIndicator.MUTED }
        instrumentation.runOnMainSync { video.togglePlaying() }
        waitFor { video.playing && video.positionMs > 150L }
        instrumentation.runOnMainSync {
            assertTrue(video.beginScrub())
            video.previewScrub(1_100L)
            assertEquals(1_100L, video.playheadMs)
            video.finishScrub(1_350L)
        }
        waitFor { !video.playing && video.positionMs == 1_350L }
        SystemClock.sleep(200)
        instrumentation.runOnMainSync {
            assertEquals(1_350L, video.positionMs)
            assertEquals(AudioIndicator.MUTED, video.audioIndicator)
            assertTrue(video.beginScrub())
            video.previewScrub(150L)
            video.cancelScrub()
        }
        waitFor { !video.playing && video.positionMs == 1_350L }
    }

    private fun withVideo(name: String, test: (ViewerVideoPlayback) -> Unit) {
        val file = File.createTempFile("viewer-video-", "-$name", context.cacheDir)
        try {
            context.assets.open("demo-media/$name").use { input -> file.outputStream().use(input::copyTo) }
            lateinit var video: ViewerVideoPlayback
            instrumentation.runOnMainSync { video = ViewerVideoPlayback(context, Uri.fromFile(file), initiallyMuted = true) }
            try {
                test(video)
            } finally {
                instrumentation.runOnMainSync { video.release() }
            }
        } finally {
            check(file.delete())
        }
    }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        do {
            var reached = false
            instrumentation.runOnMainSync { reached = condition() }
            if (reached) return
            SystemClock.sleep(20)
        } while (SystemClock.elapsedRealtime() < deadline)
        fail("Playback state did not reach the expected value")
    }
}
