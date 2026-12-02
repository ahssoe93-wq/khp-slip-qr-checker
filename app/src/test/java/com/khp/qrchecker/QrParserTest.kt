package com.khp.qrchecker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.imageio.ImageIO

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
        val stream = javaClass.getResourceAsStream("/qr_heintet.jpg")
            ?: throw AssertionError("test resource qr_heintet.jpg missing")
        val image = ImageIO.read(stream)
        val w = image.width
        val h = image.height
        val pixels = IntArray(w * h)
        image.getRGB(0, 0, w, h, pixels, 0, w)
        val decoded = QrImageDecoder.decode(pixels, w, h)
        assertEquals(heinHtetQr, decoded)
    }
}
