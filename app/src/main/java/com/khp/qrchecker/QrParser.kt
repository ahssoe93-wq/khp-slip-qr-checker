package com.khp.qrchecker

import java.util.Base64

/**
 * Parses the text decoded from a payment-slip QR code.
 *
 * KBZPay receipts use the format `KPRSC.<base64url JSON>.<signature>`,
 * where the JSON payload holds:
 *   v   - format version, e.g. "1.0"
 *   exp - QR expiry, epoch milliseconds
 *   tid - transaction id, e.g. "01004354071013373137"
 *   ts  - transaction time, epoch milliseconds
 *   typ - transaction type, e.g. "D"
 *
 * Any other QR text is returned as [QrResult.Raw].
 * This file uses only java.* APIs so plain JVM unit tests can run it.
 */
sealed class QrResult {
    data class Kprsc(
        val tid: String,
        val tsMs: Long,
        val expMs: Long,
        val version: String,
        val type: String,
        val rawText: String,
    ) : QrResult()

    data class Raw(val rawText: String) : QrResult()
}

object QrParser {

    fun parse(text: String?): QrResult? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val parts = raw.split(".")
        if (parts.size >= 2 && parts[0] == "KPRSC") {
            val json = decodeBase64Url(parts[1]) ?: return QrResult.Raw(raw)
            val tid = stringField(json, "tid")
            val ts = longField(json, "ts")
            val exp = longField(json, "exp")
            if (tid != null && ts != null && exp != null) {
                return QrResult.Kprsc(
                    tid = tid,
                    tsMs = ts,
                    expMs = exp,
                    version = stringField(json, "v") ?: "",
                    type = stringField(json, "typ") ?: "",
                    rawText = raw,
                )
            }
        }
        return QrResult.Raw(raw)
    }

    /** Base64 URL-safe decode with missing padding restored. */
    internal fun decodeBase64Url(input: String): String? {
        return try {
            val padded = input + "=".repeat((4 - input.length % 4) % 4)
            String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** Extracts "key":"value" from a flat JSON object. */
    internal fun stringField(json: String, key: String): String? {
        val regex = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"([^\"]*)\"")
        return regex.find(json)?.groupValues?.getOrNull(1)
    }

    /** Extracts "key":123 (quoted or bare number) from a flat JSON object. */
    internal fun longField(json: String, key: String): Long? {
        val regex = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"?(\\d+)\"?")
        return regex.find(json)?.groupValues?.getOrNull(1)?.toLongOrNull()
    }
}
