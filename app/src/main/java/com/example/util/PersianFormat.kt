package com.example.util

import com.example.data.CurrencyUnit
import kotlin.math.abs

/**
 * Exact integer currency & Persian numeral formatting helpers.
 * Handles English, Persian (۰-۹), and Arabic-Indic (٠-٩) digits seamlessly.
 */
object PersianFormat {
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(PERSIAN_DIGITS[ch - '0'])
                in '٠'..'٩' -> sb.append(PERSIAN_DIGITS[ch - '٠'])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toPersianDigits(number: Number): String = toPersianDigits(number.toString())

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Formats a positive or negative Long with Persian digits and `٬` thousands separators. */
    fun formatNumber(amount: Long, showPlusSign: Boolean = false): String {
        val negative = amount < 0
        val raw = abs(amount).toString()
        val grouped = StringBuilder(raw.length + raw.length / 3)
        var count = 0
        for (i in raw.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) grouped.append('٬')
            grouped.append(PERSIAN_DIGITS[raw[i] - '0'])
            count++
        }
        val body = grouped.reverse().toString()
        return when {
            negative -> "\u200E−$body"
            showPlusSign && amount > 0 -> "\u200E+$body"
            else -> body
        }
    }

    fun formatMoney(
        amount: Long,
        unit: CurrencyUnit,
        showPlusSign: Boolean = false
    ): String = "${formatNumber(amount, showPlusSign)} ${unit.persianLabel}"

    /** Strips everything except digits and safely parses up to 100 trillion (rule cap). */
    fun parseAmountInput(raw: String, maxAllowed: Long = 100_000_000_000_000L): Long? {
        val digits = toAsciiDigits(raw).filter { it in '0'..'9' }
        if (digits.isEmpty()) return null
        val parsed = digits.toLongOrNull() ?: return null
        return if (parsed in 0L..maxAllowed) parsed else null
    }

    /** Formats live text-field input with thousands separators while preserving only digits. */
    fun sanitizeAmountDigits(raw: String, maxDigits: Int = 14): String {
        val ascii = toAsciiDigits(raw).filter { it in '0'..'9' }
        val trimmed = ascii.trimStart('0')
        return if (ascii.isNotEmpty() && trimmed.isEmpty()) "0" else trimmed.take(maxDigits)
    }

    fun formatInputDisplay(rawDigits: String): String {
        val clean = sanitizeAmountDigits(rawDigits)
        if (clean.isEmpty()) return ""
        val value = clean.toLongOrNull() ?: return toPersianDigits(clean)
        return formatNumber(value)
    }

    fun formatPercent(value: Int): String = "${toPersianDigits(value)}٪"
}
