package pl.nightbosman.klisza.ciemnia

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
        val worker = Executors.newSingleThreadExecutor()
        val preview = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        val started = ProcessCameraProvider.getInstance(context)
        val found = AtomicBoolean(false)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        analysis.setAnalyzer(worker) { image ->
            image.use {
                if (found.get()) return@setAnalyzer
                val plane = image.planes.firstOrNull() ?: return@setAnalyzer
                if (plane.pixelStride != 1) return@setAnalyzer
                val y = ByteArray(plane.buffer.remaining()).also { plane.buffer.get(it) }
                val code = decodeQr(y, image.width, image.height, plane.rowStride) ?: return@setAnalyzer
                if (found.compareAndSet(false, true)) main.execute { if (!disposed) reportCode(code) }
            }
        }
        started.addListener({
            if (!disposed) {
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
            provider?.unbind(preview, analysis)
            worker.shutdown()
        }
    }
}

internal fun decodeQr(luminance: ByteArray, width: Int, height: Int, rowStride: Int): String? {
    if (width <= 0 || height <= 0 || rowStride < width ||
        luminance.size < (height - 1).toLong() * rowStride + width
    ) return null
    val source = PlanarYUVLuminanceSource(luminance, rowStride, height, 0, 0, width, height, false)
    return try {
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    } catch (_: ReaderException) {
        null
    }
}
