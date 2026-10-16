package pl.nightbosman.klisza.core.model

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class FormatDetectorTest {
    private fun detect(vararg bytes: Int) = FormatDetector.detect(ByteArray(bytes.size) { bytes[it].toByte() }.inputStream())
    private fun box(major: String, vararg compatible: String) =
        byteArrayOf(0, 0, 0, (16 + compatible.size * 4).toByte()) + "ftyp$major".toByteArray() + ByteArray(4) + compatible.joinToString("").toByteArray()

    @Test fun signaturesCoverAllSimpleFamiliesAndRejectTruncation() {
        assertEquals(DetectedFormat.JPEG, detect(255, 216, 255))
        assertEquals(DetectedFormat.PNG, detect(137, 80, 78, 71, 13, 10, 26, 10))
        for (magic in listOf("GIF87a", "GIF89a")) assertEquals(DetectedFormat.GIF, FormatDetector.detect(magic.byteInputStream()))
        assertEquals(DetectedFormat.WEBP, FormatDetector.detect(("RIFF".toByteArray() + ByteArray(4) + "WEBP".toByteArray()).inputStream()))
        assertEquals(DetectedFormat.BMP, detect(66, 77))
        assertEquals(DetectedFormat.TIFF, detect(73, 73, 42, 0))
        assertEquals(DetectedFormat.TIFF, detect(77, 77, 0, 42))
        assertEquals(DetectedFormat.JXL, detect(255, 10))
        assertEquals(DetectedFormat.JXL, detect(0, 0, 0, 12, 74, 88, 76, 32))
        for (bad in listOf(byteArrayOf(), byteArrayOf(255.toByte(), 216.toByte()), "RIFFxxxxFAKE".toByteArray(), "MZexecutable.jpg".toByteArray())) {
            assertNull(FormatDetector.detect(bad.inputStream()))
        }
    }

    @Test fun isoBrandsStayInsideTheirBoxAndPreferSpecificImageBrands() {
        for ((brand, type) in mapOf("isom" to DetectedFormat.MP4, "qt  " to DetectedFormat.MOV,
            "3gp6" to DetectedFormat.THREE_GP, "heic" to DetectedFormat.HEIF, "avif" to DetectedFormat.AVIF)) {
            assertEquals(type, FormatDetector.detect(box(brand).inputStream()))
            assertEquals(type, FormatDetector.detect(box("xxxx", brand).inputStream()))
        }
        assertEquals(DetectedFormat.AVIF, FormatDetector.detect(box("mif1", "avif").inputStream()))
        assertEquals(DetectedFormat.HEIF, FormatDetector.detect(box("isom", "heix").inputStream()))
        assertNull(FormatDetector.detect((box("xxxx") + "avif".toByteArray()).inputStream()))
        assertNull(FormatDetector.detect(box("isom", "iso2").dropLast(1).toByteArray().inputStream()))
        val extended = byteArrayOf(0, 0, 0, 1) + "ftyp".toByteArray() + ByteArray(7) + byteArrayOf(24) + "qt  ".toByteArray() + ByteArray(4)
        assertEquals(DetectedFormat.MOV, FormatDetector.detect(extended.inputStream()))
        val toEnd = box("xxxx", "avif").also { it[3] = 0 }
        assertEquals(DetectedFormat.AVIF, FormatDetector.detect(toEnd.inputStream()))
    }

    @Test fun ebmlReadsDocTypeInsteadOfSearchingPayload() {
        val magic = byteArrayOf(0x1a, 0x45, 0xdf.toByte(), 0xa3.toByte())
        fun doc(text: String) = byteArrayOf(0x42, 0x82.toByte(), (0x80 + text.length).toByte()) + text.toByteArray()
        fun header(bytes: ByteArray) = magic + byteArrayOf((0x80 + bytes.size).toByte()) + bytes
        for ((name, type) in mapOf("webm" to DetectedFormat.WEBM, "matroska" to DetectedFormat.MKV)) {
            assertEquals(type, FormatDetector.detect(header(doc(name)).inputStream()))
        }
        assertNull(FormatDetector.detect(header(doc("webm") + doc("webm")).inputStream()))
        assertNull(FormatDetector.detect(header(doc("unknown")).inputStream()))
        assertNull(FormatDetector.detect(header(byteArrayOf(0xec.toByte(), 0x84.toByte()) + "webm".toByteArray()).inputStream()))
        assertNull(FormatDetector.detect(header(doc("webm")).dropLast(1).toByteArray().inputStream()))
        val bytes = header(doc("webm"))
        val shortReads = object : ByteArrayInputStream(bytes) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(1, len))
            override fun skip(n: Long) = 0L
        }
        assertEquals(DetectedFormat.WEBM, FormatDetector.detect(shortReads))
    }

    @Test fun dimensionsPreserveAreaAndOnlyFillIncompleteSizes() {
        val header = MediaDimensions(4000, 3000, 90)
        assertEquals(12_000_000L, header.pixelArea)
        assertEquals(3000, header.displayWidth)
        assertEquals(4000, header.displayHeight)
        assertEquals(header, MediaDimensions(0, 0).fillMissing(header))
        assertEquals(header, MediaDimensions(20, 0).fillMissing(header))
        val known = MediaDimensions(640, 480)
        assertEquals(known, known.fillMissing(header))
        assertEquals(10_000_000_000L, MediaDimensions(100_000, 100_000).pixelArea)
    }

    @Test fun screenshotSourceNeverFallsBackToTheCapturingApp() {
        assertEquals("com.instagram.android", SourceAppPolicy.sourceApp(
            "Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg", "com.miui.screenshot"))
        assertNull(SourceAppPolicy.sourceApp("Screenshot_bad.jpg", "com.miui.screenshot"))
        assertNull(SourceAppPolicy.sourceApp("Screenshot_2026-10-03-03-50-09-785_com.1bad.jpg", "com.miui.screenshot"))
        assertEquals("com.example.app", SourceAppPolicy.sourceApp("photo.jpg", "com.example.app"))
        assertNull(SourceAppPolicy.sourceApp("photo.jpg", "invalid"))
        assertNull(SourceAppPolicy.sourceApp("photo.jpg", null))
    }
}
