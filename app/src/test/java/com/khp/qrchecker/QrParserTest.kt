package com.khp.qrchecker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests the KPRSC parser and the QR image decoder against the REAL
 * Hein Htet KBZPay slip QR (sent by the user in chat, Dec 3 2026).
 * Payload: tid 01004354071013373137, ts 3 Dec 2026 00:06:46 Myanmar,
 * exp 2 Jan 2027, v 1.0, typ D.
 */
class QrParserTest {

    private val heinHtetQr =
        "KPRSC.eyJ2IjoiMS4wIiwiZXhwIjoiMTc5ODgyNTAwNjk0OCIsInRpZCI6IjAxMDA0MzU0MDcxMDEzMzczMTM3IiwidHMiOiIxNzk2MjMzMDA2MDAwIiwidHlwIjoiRCJ9" +
        ".goRIhngtuMm6tFB5qopIGCa+jkmRMgk5GuOvekJ+/S5f2+r16ytH1CuwEJzU+JLEEUKrSw1ZRD160oZ2PVavCw=="

    @Test
    fun heinHtetPayload_parsesAllFields() {
        val result = QrParser.parse(heinHtetQr)
        assertTrue(result is QrResult.Kprsc)
        val k = result as QrResult.Kprsc
        assertEquals("01004354071013373137", k.tid)
        assertEquals(1796233006000L, k.tsMs)
        assertEquals(1798825006948L, k.expMs)
        assertEquals("1.0", k.version)
        assertEquals("D", k.type)
        assertEquals(heinHtetQr, k.rawText)
    }

    @Test
    fun timeFormats_matchWhatUserWasTold() {
        // 00:06:46 Myanmar time -> "မနက် ၁၂:၀၆", never 24-hour.
        assertEquals("03/12/2026 မနက် ၁၂:၀၆", TimeFormat.formatDateTime(1796233006000L))
        assertEquals("02/01/2027", TimeFormat.formatDate(1798825006948L))
    }

    @Test
    fun nonKprsc_returnsRaw() {
        val result = QrParser.parse("https://example.com/pay?id=123")
        assertTrue(result is QrResult.Raw)
        assertEquals("https://example.com/pay?id=123", (result as QrResult.Raw).rawText)
    }

    @Test
    fun emptyOrNull_returnsNull() {
        assertNull(QrParser.parse(""))
        assertNull(QrParser.parse("   "))
        assertNull(QrParser.parse(null))
    }

    @Test
    fun realQrPhoto_decodesToExactPayload() {
        // The real Hein Htet QR as a PGM (plain grayscale bytes): Android
        // unit tests run against android.jar stubs, which have no
        // javax.imageio, so the photo is stored pre-decoded as PGM and
        // parsed by hand here.
        val (gray, w, h) = readPgm("/qr_heintet.pgm")
        assertEquals(heinHtetQr, QrImageDecoder.decodeGray(gray, w, h))
        // Same pixels through the ARGB path MainActivity uses for photos.
        val pixels = IntArray(w * h) { i ->
            val g = gray[i].toInt() and 0xFF
            (0xFF shl 24) or (g shl 16) or (g shl 8) or g
        }
        assertEquals(heinHtetQr, QrImageDecoder.decode(pixels, w, h))
    }

    /** Minimal P5 grayscale PGM reader: "P5\n<w> <h>\n255\n" + bytes. */
    private fun readPgm(resource: String): Triple<ByteArray, Int, Int> {
        val stream = javaClass.getResourceAsStream(resource)
            ?: throw AssertionError("test resource $resource missing")
        val bytes = stream.readAllBytes()
        var pos = 0
        fun token(): String {
            while (pos < bytes.size && bytes[pos].toInt().toChar().isWhitespace()) pos++
            val start = pos
            while (pos < bytes.size && !bytes[pos].toInt().toChar().isWhitespace()) pos++
            return String(bytes, start, pos - start, Charsets.US_ASCII)
        }
        require(token() == "P5") { "not a P5 PGM" }
        val w = token().toInt()
        val h = token().toInt()
        require(token() == "255") { "only maxval 255 supported" }
        pos++ // single whitespace byte after maxval
        val gray = bytes.copyOfRange(pos, pos + w * h)
        require(gray.size == w * h) { "truncated PGM" }
        return Triple(gray, w, h)
    }
}
