package com.lieumanh.fintracking

import com.lieumanh.fintracking.domain.ArithmeticExpressionEvaluator
import com.lieumanh.fintracking.domain.CalculationResult
import com.lieumanh.fintracking.domain.CalculationResult.Error
import com.lieumanh.fintracking.ui.formatting.AmountFormatter
import com.lieumanh.fintracking.ui.formatting.normalizeWholeNumberInput
import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountInputTest {
    private val vnd = ArithmeticExpressionEvaluator(0)
    private val decimal = ArithmeticExpressionEvaluator(2)

    @Test fun groupsEveryOperandWhileTyping() {
        val vi = AmountFormatter(Locale.forLanguageTag("vi-VN"))
        assertEquals("999", vi.format("999"))
        assertEquals("1.000", vi.format("1000"))
        assertEquals("1.250.000", vi.format("1250000"))
        assertEquals("10.000.000", vi.format("10000000"))
        assertEquals("1.000.000 ÷ 250.000 − 3 × 1.000 + ", vi.format("1000000/250000-3*1000+"))
        assertEquals("−1.000", vi.format("-1000"))
    }

    @Test fun usesLocaleGroupingAndDecimalSeparatorsWithoutLosingDraftDigits() {
        val vi = AmountFormatter(Locale.forLanguageTag("vi-VN"))
        val us = AmountFormatter(Locale.US)
        assertEquals("001.250,00 + 0,", vi.format("001250.00+0."))
        assertEquals("001,250.00 + 0.", us.format("001250.00+0."))
        assertEquals("1250.00+0.5", vi.normalize("1.250,00 + 0,5"))
        assertEquals("1250.00+0.5", us.normalize("1,250.00 + 0.5"))
        assertEquals(null, us.normalize("12,50.00"))
        assertEquals(null, vi.normalize("1.25"))
        assertFalse(vnd.acceptsDraft(us.normalize("1 2").orEmpty()))
        val arabic = AmountFormatter(Locale.forLanguageTag("ar-EG"))
        assertEquals("١٬٢٥٠٫٥٠", arabic.format("1250.50"))
        assertEquals("1250.50", arabic.normalize("١٬٢٥٠٫٥٠"))
    }

    @Test fun wholeNumberInputDropsLeadingZerosAndKeepsAnAllowedZero() {
        assertEquals("1200", "0001200".normalizeWholeNumberInput(allowZero = false))
        assertEquals("12", "+0012".normalizeWholeNumberInput(allowZero = false))
        assertEquals("12", "٠٠12".normalizeWholeNumberInput(allowZero = false))
        assertEquals("", "00".normalizeWholeNumberInput(allowZero = false))
        assertEquals("0", "00".normalizeWholeNumberInput(allowZero = true))
        assertEquals("", "".normalizeWholeNumberInput(allowZero = true))
        assertEquals("-001", "-001".normalizeWholeNumberInput(allowZero = false))
    }

    @Test fun evaluatesAllOperatorsAndUsesStandardPrecedence() {
        assertEquals("150000", value(vnd, "100000+50000"))
        assertEquals("750000", value(vnd, "250000*3"))
        assertEquals("375000", value(vnd, "500000-125000"))
        assertEquals("250000", value(vnd, "1000000/4"))
        assertEquals("14", value(vnd, "2+3*4"))
        assertEquals("2", value(vnd, "20/5/2"))
        assertEquals("5", value(vnd, "12-4-3"))
        assertEquals("2", value(vnd, "-10+12"))
        val previous = value(vnd, "120000+30000")
        assertEquals("300000", value(vnd, "${previous}*2"))
    }

    @Test fun roundsOnceAtTheCurrencyPrecisionAndConvertsExactly() {
        assertEquals("3", value(vnd, "5/2"))
        assertEquals("-3", value(vnd, "-5/2"))
        assertEquals("1", value(vnd, "1/3*3"))
        assertEquals("0.17", value(decimal, "1.00/6"))
        assertEquals("1.01", value(decimal, "1.01+0.00"))
        assertEquals(1250000L, (vnd.evaluate("1250000") as CalculationResult.Value).amount.longValueExact())
        assertEquals(125L, (decimal.evaluate("1.25") as CalculationResult.Value).amount.movePointRight(2).longValueExact())
    }

    @Test fun permitsEditableDraftsAndRejectsInvalidOrIncompleteCommits() {
        listOf("", "-", "1+", "1.", "1+.", ".5").forEach { assertTrue(it, decimal.acceptsDraft(it)) }
        listOf("1++2", "1+*2", "1//2", "1.234", "1.2.3", "1e3", "a").forEach {
            assertFalse(it, decimal.acceptsDraft(it))
            assertEquals(Error.INVALID, decimal.evaluate(it))
        }
        listOf("", "-", "1+", "1.", "1+.").forEach {
            assertEquals(Error.INCOMPLETE, decimal.evaluate(it))
        }
        assertFalse(vnd.acceptsDraft("1.1"))
        assertEquals(Error.DIVISION_BY_ZERO, vnd.evaluate("5/0+2"))
        assertEquals(Error.DIVISION_BY_ZERO, decimal.evaluate("5/0.00"))
    }

    @Test fun checksOperandAndResultRangesIncludingSignedLongBoundaries() {
        assertEquals(CalculationResult.Value(BigDecimal(Long.MIN_VALUE)), vnd.evaluate(Long.MIN_VALUE.toString()))
        assertEquals(Long.MAX_VALUE.toString(), value(vnd, Long.MAX_VALUE.toString()))
        assertEquals(Error.OVERFLOW, vnd.evaluate("${Long.MAX_VALUE}+1"))
        assertEquals(Error.OVERFLOW, vnd.evaluate("9223372036854775808"))
        assertEquals(Error.OVERFLOW, vnd.evaluate("${Long.MIN_VALUE}-1"))
        assertEquals(Error.OVERFLOW, decimal.evaluate("92233720368547758.08"))
        assertEquals("92233720368547758.07", value(decimal, "92233720368547758.07"))
    }

    private fun value(evaluator: ArithmeticExpressionEvaluator, input: String): String =
        (evaluator.evaluate(input) as CalculationResult.Value).amount.stripTrailingZeros().toPlainString()
}
