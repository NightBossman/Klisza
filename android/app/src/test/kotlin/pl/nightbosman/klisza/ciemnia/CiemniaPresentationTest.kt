package pl.nightbosman.klisza.ciemnia

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CiemniaPresentationTest {
    @Test
    fun retryCountdownRoundsUpUntilTheScheduledSecond() {
        assertEquals(2L, retrySeconds(2_001, 1_000))
        assertEquals(1L, retrySeconds(2_001, 2_000))
        assertEquals(0L, retrySeconds(2_001, 2_001))
        assertEquals(0L, retrySeconds(2_001, 3_000))
    }

    @Test
    fun decodesQrFromCameraLuminanceWithRowPadding() {
        val text = "ciemnia://pair"
        val image = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 224, 224)
        val stride = image.width + 13
        val luminance = ByteArray(stride * (image.height - 1) + image.width)
        for (row in 0 until image.height) {
            for (column in 0 until image.width) {
                luminance[row * stride + column] = if (image[column, row]) 0 else 255.toByte()
            }
        }
        assertEquals(text, decodeQr(luminance, image.width, image.height, stride))
        assertNull(decodeQr(ByteArray(32 * 32), 32, 32, 32))
        assertNull(decodeQr(luminance.copyOf(16), image.width, image.height, stride))
    }

    @Test
    fun indicatorCombinesPairingDiscoveryRecentConnectionAndQueueState() {
        assertTrue(CiemniaIndicator.resolve(false, false, false, false).showNew)
        assertFalse(CiemniaIndicator.resolve(false, true, false, false).showNew)
        assertEquals(CiemniaStatus.UNREACHABLE, CiemniaIndicator.resolve(true, true, false, false).status)
        assertEquals(CiemniaStatus.CONNECTED, CiemniaIndicator.resolve(true, true, true, false).status)
        assertEquals(CiemniaStatus.CONNECTED, CiemniaIndicator.resolve(true, true, false, true).status)
        assertEquals(CiemniaIndicator(CiemniaStatus.TRANSFERRING, false, 0.25f),
            CiemniaIndicator.resolve(true, true, true, true, progress = 0.25f))
        assertEquals(CiemniaStatus.ERROR,
            CiemniaIndicator.resolve(true, true, true, true, progress = 0.25f, permanentQueueError = true).status)
    }
}
