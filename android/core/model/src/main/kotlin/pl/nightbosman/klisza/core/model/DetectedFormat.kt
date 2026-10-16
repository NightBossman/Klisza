package pl.nightbosman.klisza.core.model

import java.io.EOFException
import java.io.InputStream

enum class DetectedFormat {
    JPEG, PNG, GIF, WEBP, BMP, HEIF, AVIF, TIFF, JXL, MP4, MOV, THREE_GP, MKV, WEBM;
}

object FormatDetector {
    fun detect(input: InputStream): DetectedFormat? = try {
        val prefix = input.readUpTo(12)
        when {
            prefix.starts(0xff, 0xd8, 0xff) -> DetectedFormat.JPEG
            prefix.starts(0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10) -> DetectedFormat.PNG
            prefix.text(0, 6) in listOf("GIF87a", "GIF89a") -> DetectedFormat.GIF
            prefix.text(0, 4) == "RIFF" && prefix.text(8, 4) == "WEBP" -> DetectedFormat.WEBP
            prefix.text(0, 2) == "BM" -> DetectedFormat.BMP
            prefix.starts(0x49, 0x49, 42, 0) || prefix.starts(0x4d, 0x4d, 0, 42) -> DetectedFormat.TIFF
            prefix.starts(0xff, 10) || prefix.starts(0, 0, 0, 12, 0x4a, 0x58, 0x4c, 0x20) -> DetectedFormat.JXL
            prefix.text(4, 4) == "ftyp" && prefix.size == 12 -> ftyp(prefix, input)
            prefix.starts(0x1a, 0x45, 0xdf, 0xa3) -> ebml((prefix.inputStream() + input).also { it.skipExactly(4) })
            else -> null
        }
    } catch (_: EOFException) { null }

    private fun ftyp(prefix: ByteArray, input: InputStream): DetectedFormat? {
        val size = prefix.uint32(0)
        var remaining: Long
        val major: String
        when (size) {
            1L -> {
                val extra = input.readExactly(12)
                if (prefix[8].toInt() < 0) return null
                val extended = (prefix.uint32(8) shl 32) or extra.uint32(0)
                if (extended < 24) return null
                remaining = extended - 24
                major = extra.text(4, 4)
            }
            0L -> { remaining = Long.MAX_VALUE; major = prefix.text(8, 4); input.readExactly(4) }
            else -> {
                if (size < 16 || size % 4 != 0L) return null
                remaining = size - 16
                major = prefix.text(8, 4)
                input.readExactly(4)
            }
        }
        var result = brand(major)
        // Image brands are more specific than the generic ISO media brands.
        while (remaining >= 4) {
            val bytes = input.readUpTo(4)
            if (bytes.isEmpty() && size == 0L) return result
            if (bytes.size != 4) return null
            val candidate = brand(bytes.text(0, 4))
            if (candidate != null && (result == null || rank(candidate) > rank(result))) result = candidate
            remaining -= 4
        }
        return result.takeIf { remaining == 0L }
    }

    private fun rank(format: DetectedFormat) = when (format) {
        DetectedFormat.AVIF -> 4
        DetectedFormat.HEIF -> 3
        DetectedFormat.MOV, DetectedFormat.THREE_GP -> 2
        else -> 1
    }

    private fun brand(value: String) = when (value) {
        "avif", "avis" -> DetectedFormat.AVIF
        "heic", "heix", "mif1", "msf1" -> DetectedFormat.HEIF
        "qt  " -> DetectedFormat.MOV
        "3gp4", "3gp5", "3gp6" -> DetectedFormat.THREE_GP
        "isom", "iso2", "mp41", "mp42", "avc1", "M4V " -> DetectedFormat.MP4
        else -> null
    }

    private fun ebml(input: InputStream): DetectedFormat? {
        val length = input.vint(false)?.second ?: return null
        var remaining = length
        var result: DetectedFormat? = null
        while (remaining > 0) {
            val (idBytes, id) = input.vint(true) ?: return null
            val (sizeBytes, size) = input.vint(false) ?: return null
            remaining -= idBytes + sizeBytes
            if (size > remaining) return null
            if (id == 0x4282L) {
                if (result != null || size !in 1..16) return null
                result = when (input.readExactly(size.toInt()).toString(Charsets.US_ASCII).trimEnd('\u0000')) {
                    "matroska" -> DetectedFormat.MKV
                    "webm" -> DetectedFormat.WEBM
                    else -> return null
                }
            } else input.skipExactly(size)
            remaining -= size
        }
        return result
    }

    private fun InputStream.vint(keepMarker: Boolean): Pair<Int, Long>? {
        val first = read()
        if (first <= 0) return null
        val count = Integer.numberOfLeadingZeros(first) - 23
        if (count > if (keepMarker) 4 else 8) return null
        val mask = 0xff ushr count
        var value = (if (keepMarker) first else first and mask).toLong()
        var unknown = first and mask == mask
        repeat(count - 1) {
            val next = read()
            if (next < 0) throw EOFException()
            unknown = unknown && next == 255
            value = (value shl 8) or next.toLong()
        }
        return if (!keepMarker && unknown) null else count to value
    }

    private fun ByteArray.starts(vararg bytes: Int) = size >= bytes.size && bytes.indices.all { (this[it].toInt() and 255) == bytes[it] }
    private fun ByteArray.text(start: Int, count: Int) = if (size < start + count) "" else String(this, start, count, Charsets.US_ASCII)
    private fun ByteArray.uint32(start: Int) = (start until start + 4).fold(0L) { value, i -> (value shl 8) or (this[i].toLong() and 255) }
    private operator fun InputStream.plus(other: InputStream) = java.io.SequenceInputStream(this, other)
    private fun InputStream.readUpTo(count: Int): ByteArray {
        val bytes = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = read(bytes, offset, count - offset)
            if (read < 0) break
            if (read == 0) { val one = read(); if (one < 0) break; bytes[offset++] = one.toByte() }
            else offset += read
        }
        return bytes.copyOf(offset)
    }
    private fun InputStream.readExactly(count: Int) = readUpTo(count).also { if (it.size != count) throw EOFException() }
    private fun InputStream.skipExactly(count: Long) {
        var left = count
        while (left > 0) {
            val skipped = skip(left)
            if (skipped > 0) left -= skipped else { if (read() < 0) throw EOFException(); left-- }
        }
    }
}
