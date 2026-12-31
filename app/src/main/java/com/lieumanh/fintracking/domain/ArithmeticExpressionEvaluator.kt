package com.lieumanh.fintracking.domain

import java.math.BigDecimal
import java.math.RoundingMode

internal sealed interface CalculationResult {
    data class Value(val amount: BigDecimal) : CalculationResult

    enum class Error : CalculationResult {
        INVALID, INCOMPLETE, DIVISION_BY_ZERO, OVERFLOW
    }
}

/** Evaluates a bounded, unformatted expression and checks the result in signed Long minor units. */
internal class ArithmeticExpressionEvaluator(val fractionDigits: Int) {
    init {
        require(fractionDigits in 0..19)
    }

    private val number = if (fractionDigits == 0) {
        "[0-9]{1,19}"
    } else {
        "(?:[0-9]{1,19}(?:\\.[0-9]{1,$fractionDigits})?|\\.[0-9]{1,$fractionDigits})"
    }
    private val complete = Regex("-?$number(?:[+*/-]$number)*")
    private val draft = Regex(
        "-?(?:$number[+*/-])*" + if (fractionDigits == 0) "[0-9]{0,19}"
        else "[0-9]{0,19}(?:\\.[0-9]{0,$fractionDigits})?"
    )

    fun acceptsDraft(input: CharSequence): Boolean =
        input.length <= 160 && draft.matches(input)

    fun evaluate(input: String): CalculationResult {
        if (!acceptsDraft(input)) return CalculationResult.Error.INVALID
        if (!complete.matches(input)) return CalculationResult.Error.INCOMPLETE

        var total = Fraction(BigDecimal.ZERO)
        var term = Fraction(BigDecimal.ZERO)
        var operator = '+'
        var end = 0
        for (match in Regex(number).findAll(input)) {
            val operand = match.value.toBigDecimal().let {
                if (end == 0 && input.startsWith('-')) it.negate() else it
            }
            if (!fitsMinorUnits(operand)) return CalculationResult.Error.OVERFLOW
            when (operator) {
                '*' -> term = term.copy(numerator = term.numerator * operand)
                '/' -> {
                    if (operand.signum() == 0) return CalculationResult.Error.DIVISION_BY_ZERO
                    term = term.copy(denominator = term.denominator * operand)
                }
                else -> {
                    total += term
                    term = Fraction(if (operator == '-') operand.negate() else operand)
                }
            }
            end = match.range.last + 1
            operator = input.getOrNull(end) ?: '+'
        }

        val result = total + term
        val amount = result.numerator.divide(result.denominator, fractionDigits, RoundingMode.HALF_UP)
        return if (fitsMinorUnits(amount)) CalculationResult.Value(amount)
        else CalculationResult.Error.OVERFLOW
    }

    private fun fitsMinorUnits(amount: BigDecimal): Boolean =
        try {
            amount.movePointRight(fractionDigits).longValueExact()
            true
        } catch (_: ArithmeticException) {
            false
        }

    // Keeping division exact until evaluation avoids premature rounding in expressions such as 1/3*3.
    private data class Fraction(
        val numerator: BigDecimal,
        val denominator: BigDecimal = BigDecimal.ONE,
    ) {
        operator fun plus(other: Fraction): Fraction = Fraction(
            numerator * other.denominator + other.numerator * denominator,
            denominator * other.denominator,
        )
    }
}
