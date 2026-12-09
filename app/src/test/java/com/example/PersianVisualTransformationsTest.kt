package com.example

import androidx.compose.ui.text.AnnotatedString
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.components.PersianDigitsVisualTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianVisualTransformationsTest {

    @Test
    fun amountTransformationFormatsAndMapsOffsetsSafely() {
        val amountTx = PersianAmountVisualTransformation()
        val cases = listOf(
            "" to "",
            "0" to "۰",
            "5" to "۵",
            "25" to "۲۵",
            "250" to "۲۵۰",
            "1000" to "۱٬۰۰۰",
            "12345" to "۱۲٬۳۴۵",
            "123456" to "۱۲۳٬۴۵۶",
            "1250000" to "۱٬۲۵۰٬۰۰۰",
            "99999999999999" to "۹۹٬۹۹۹٬۹۹۹٬۹۹۹٬۹۹۹"
        )
        for ((raw, expected) in cases) {
            val res = amountTx.filter(AnnotatedString(raw))
            assertEquals("Formatted output mismatch for '$raw'", expected, res.text.text)
            val mapping = res.offsetMapping
            val tLen = res.text.length

            var prevTrans = 0
            for (o in 0..raw.length) {
                val mapped = mapping.originalToTransformed(o)
                assertTrue("origToTrans($o) out of bounds for '$raw': $mapped", mapped in 0..tLen)
                assertTrue("origToTrans not monotonic for '$raw' at $o", mapped >= prevTrans)
                prevTrans = mapped
            }

            var prevOrig = 0
            for (t in 0..tLen) {
                val mapped = mapping.transformedToOriginal(t)
                assertTrue("transToOrig($t) out of bounds for '$raw': $mapped", mapped in 0..raw.length)
                assertTrue("transToOrig not monotonic for '$raw' at $t", mapped >= prevOrig)
                prevOrig = mapped
            }

            // Clamping safety for out-of-range offsets on grouped digit strings
            if (raw.isNotEmpty()) {
                assertEquals(0, mapping.originalToTransformed(-3))
                assertEquals(tLen, mapping.originalToTransformed(raw.length + 5))
                assertEquals(0, mapping.transformedToOriginal(-2))
                assertEquals(raw.length, mapping.transformedToOriginal(tLen + 5))
            }
        }
    }

    @Test
    fun amountTransformationHandlesNonDigitGracefully() {
        val amountTx = PersianAmountVisualTransformation()
        val res = amountTx.filter(AnnotatedString("12-3"))
        assertEquals("۱۲-۳", res.text.text)
        assertEquals(4, res.offsetMapping.originalToTransformed(4))
        assertEquals(2, res.offsetMapping.transformedToOriginal(2))
    }

    @Test
    fun digitsTransformationIsOneToOne() {
        val digitsTx = PersianDigitsVisualTransformation()
        assertEquals("", digitsTx.filter(AnnotatedString("")).text.text)
        val timeRes = digitsTx.filter(AnnotatedString("21:45"))
        assertEquals("۲۱:۴۵", timeRes.text.text)
        assertEquals(5, timeRes.offsetMapping.originalToTransformed(5))
        assertEquals(3, timeRes.offsetMapping.transformedToOriginal(3))

        val dayRes = digitsTx.filter(AnnotatedString("31"))
        assertEquals("۳۱", dayRes.text.text)
        assertEquals(2, dayRes.offsetMapping.originalToTransformed(2))
    }
}
