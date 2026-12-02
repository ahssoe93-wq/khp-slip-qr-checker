package com.khp.qrchecker

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.NotFoundException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * Decodes a QR code from raw ARGB pixels. Pure JVM/Android code (no
 * android.* imports) so plain unit tests can run it against real photos.
 *
 * Tries the image as-is, then rotated 90/180/270 degrees, because a
 * photo of a receipt is often sideways. Each rotation is tried at full
 * size and at half size (large photos decode better downscaled).
 */
object QrImageDecoder {

    fun decode(pixels: IntArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        return decodeGray(toGray(pixels, width, height), width, height)
    }

    /** Decodes from a raw grayscale plane (e.g. a CameraX Y plane). */
    fun decodeGray(gray: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || gray.size < width * height) return null
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        val reader = QRCodeReader()
        var current = gray
        var w = width
        var h = height
        for (rotation in 0..3) {
            for (scaled in listOf(current to (w to h), downscale(current, w, h))) {
                val (data, dims) = scaled
                val (sw, sh) = dims
                if (sw < 40 || sh < 40) continue
                try {
                    val bitmap = BinaryBitmap(
                        HybridBinarizer(GrayLuminanceSource(data, sw, sh)),
                    )
                    return reader.decode(bitmap, hints).text
                } catch (e: NotFoundException) {
                    // Try the next rotation / scale.
                }
            }
            val rotated = rotate90(current, w, h)
            current = rotated
            w = h.also { h = w }
        }
        return null
    }

    private fun toGray(pixels: IntArray, width: Int, height: Int): ByteArray {
        val out = ByteArray(width * height)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            out[i] = ((r * 77 + g * 150 + b * 29) shr 8).toByte()
        }
        return out
    }

    private fun downscale(data: ByteArray, width: Int, height: Int): Pair<ByteArray, Pair<Int, Int>> {
        val sw = width / 2
        val sh = height / 2
        if (sw < 1 || sh < 1) return data to (width to height)
        val out = ByteArray(sw * sh)
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                out[y * sw + x] = data[(y * 2) * width + (x * 2)]
            }
        }
        return out to (sw to sh)
    }

    private fun rotate90(data: ByteArray, width: Int, height: Int): ByteArray {
        val out = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                out[x * height + (height - 1 - y)] = data[y * width + x]
            }
        }
        return out
    }

    private class GrayLuminanceSource(
        private val data: ByteArray,
        private val width: Int,
        private val height: Int,
    ) : LuminanceSource(width, height) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = row?.takeIf { it.size >= width } ?: ByteArray(width)
            System.arraycopy(data, y * width, out, 0, width)
            return out
        }

        override fun getMatrix(): ByteArray = data
    }
}
