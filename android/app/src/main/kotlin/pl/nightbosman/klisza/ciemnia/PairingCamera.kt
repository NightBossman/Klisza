package pl.nightbosman.klisza.ciemnia

import android.os.Process
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun PairingCamera(modifier: Modifier, onCode: (String) -> Unit, onUnavailable: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val reportCode by rememberUpdatedState(onCode)
    val reportUnavailable by rememberUpdatedState(onUnavailable)
    val view = remember(context) { PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FIT_CENTER
        keepScreenOn = true
    } }
    AndroidView(factory = { view }, modifier = modifier)
    DisposableEffect(view, owner) {
        val main = ContextCompat.getMainExecutor(context)
        val worker = Executors.newSingleThreadExecutor { runnable ->
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                runnable.run()
            }, "klisza-qr-scan").apply { isDaemon = true }
        }
        val preview = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        val started = ProcessCameraProvider.getInstance(context)
        val found = AtomicBoolean(false)
        val reader = QRCodeReader()
        var buffer = ByteArray(0)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        analysis.setAnalyzer(worker) { image ->
            image.use {
                if (found.get()) return@setAnalyzer
                val plane = image.planes.firstOrNull() ?: return@setAnalyzer
                if (plane.pixelStride != 1) return@setAnalyzer
                val remaining = plane.buffer.remaining()
                if (buffer.size < remaining) buffer = ByteArray(remaining)
                plane.buffer.get(buffer, 0, remaining)
                val code = decodeQr(buffer, image.width, image.height, plane.rowStride, reader) ?: return@setAnalyzer
                if (found.compareAndSet(false, true)) main.execute { if (!disposed) reportCode(code) }
            }
        }
        started.addListener({
            if (disposed) return@addListener
            // Defer Camera2 bind across initial transition frames so entering scan does not stall UI.
            view.postOnAnimation {
                if (disposed) return@postOnAnimation
                try {
                    val camera = started.get().also { provider = it }
                    val selector = if (camera.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                        CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                    preview.setSurfaceProvider(view.surfaceProvider)
                    camera.bindToLifecycle(owner, selector, preview, analysis)
                } catch (_: Exception) {
                    reportUnavailable()
                }
            }
        }, main)
        onDispose {
            disposed = true
            analysis.clearAnalyzer()
            val bound = provider
            provider = null
            if (bound != null) main.execute { bound.unbind(preview, analysis) }
            worker.shutdown()
        }
    }
}

internal fun decodeQr(luminance: ByteArray, width: Int, height: Int, rowStride: Int,
    reader: QRCodeReader = QRCodeReader()): String? {
    if (width <= 0 || height <= 0 || rowStride < width ||
        luminance.size < (height - 1).toLong() * rowStride + width
    ) return null
    val source = PlanarYUVLuminanceSource(luminance, rowStride, height, 0, 0, width, height, false)
    return try {
        reader.decode(BinaryBitmap(HybridBinarizer(source))).text
    } catch (_: ReaderException) {
        null
    } finally {
        reader.reset()
    }
}
