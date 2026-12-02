package com.khp.qrchecker

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Myanmar-time formatting. The user reads times in 12-hour form with a
 * Burmese day-part (မနက် / နေ့လယ် / ညနေ / ည) — never 24-hour.
 * Digits are Myanmar digits, matching the sales reports.
 */
object TimeFormat {

    private val YANGON: ZoneId = ZoneId.of("Asia/Yangon")

    private val MYANMAR_DIGITS = arrayOf("၀", "၁", "၂", "၃", "၄", "၅", "၆", "၇", "၈", "၉")

    fun toMyanmarDigits(value: String): String {
        val out = StringBuilder()
        for (ch in value) {
            if (ch in '0'..'9') out.append(MYANMAR_DIGITS[ch - '0']) else out.append(ch)
        }
        return out.toString()
    }

    /** "03/12/2026 ည ၁၂:၀၆" — date + Burmese day-part + 12-hour time. */
    fun formatDateTime(epochMs: Long): String {
        val dt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(epochMs), YANGON)
        val hour24 = dt.hour
        val hour12 = when (hour24 % 12) {
            0 -> 12
            else -> hour24 % 12
        }
        val part = when (hour24) {
            in 0..11 -> "မနက်"
            in 12..16 -> "နေ့လယ်"
            in 17..18 -> "ညနေ"
            else -> "ည"
        }
        val date = "%02d/%02d/%04d".format(dt.dayOfMonth, dt.monthValue, dt.year)
        val time = "%d:%02d".format(hour12, dt.minute)
        return "$date $part ${toMyanmarDigits(time)}"
    }

    /** "02/01/2027" — date only, for the QR expiry. */
    fun formatDate(epochMs: Long): String {
        val dt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(epochMs), YANGON)
        return "%02d/%02d/%04d".format(dt.dayOfMonth, dt.monthValue, dt.year)
    }
}
