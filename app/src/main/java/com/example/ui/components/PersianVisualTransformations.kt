package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

private fun toPersianDigitChar(ch: Char): Char = when (ch) {
    in '0'..'9' -> PERSIAN_DIGITS[ch - '0']
    in '٠'..'٩' -> PERSIAN_DIGITS[ch - '٠']
    else -> ch
}

/**
 * Displays pure ASCII digit strings (e.g. "1250000") as Persian numerals with `٬` thousands
 * separators ("۱٬۲۵۰٬۰۰۰") WITHOUT mutating the underlying TextField value string.
 * Prevents IME restarts, cursor jumps, and stuck backspace on separators.
 */
class PersianAmountVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val len = raw.length
        if (len == 0) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }

        // Only apply thousands grouping when every character is a digit; otherwise 1:1 digit display.
        val allDigits = raw.all { it in '0'..'9' || it in '۰'..'۹' || it in '٠'..'٩' }
        if (!allDigits) {
            val mapped = buildString(len) {
                for (ch in raw) append(toPersianDigitChar(ch))
            }
            return TransformedText(AnnotatedString(mapped), OffsetMapping.Identity)
        }

        val sepCount = (len - 1) / 3
        val transformedLen = len + sepCount
        val out = StringBuilder(transformedLen)
        val origToTrans = IntArray(len + 1)
        val transToOrig = IntArray(transformedLen + 1)

        var tIdx = 0
        origToTrans[0] = 0
        transToOrig[0] = 0

        for (i in 0 until len) {
            out.append(toPersianDigitChar(raw[i]))
            tIdx++
            origToTrans[i + 1] = tIdx
            transToOrig[tIdx] = i + 1

            val remaining = len - 1 - i
            if (remaining > 0 && remaining % 3 == 0) {
                out.append('٬')
                tIdx++
                transToOrig[tIdx] = i + 1
            }
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToTrans[offset.coerceIn(0, len)]

            override fun transformedToOriginal(offset: Int): Int =
                transToOrig[offset.coerceIn(0, transformedLen)]
        }
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}

/**
 * 1:1 visual conversion of ASCII/Arabic-Indic digits to Persian digits (`۰-۹`).
 * Keeps cursor & IME state completely stable for day-of-month and HH:mm time inputs.
 */
class PersianDigitsVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val out = StringBuilder(raw.length)
        for (ch in raw) out.append(toPersianDigitChar(ch))
        return TransformedText(AnnotatedString(out.toString()), OffsetMapping.Identity)
    }
}
