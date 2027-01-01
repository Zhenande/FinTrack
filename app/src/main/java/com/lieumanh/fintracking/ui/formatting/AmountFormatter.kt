package com.lieumanh.fintracking.ui.formatting

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

internal fun String.normalizeWholeNumberInput(allowZero: Boolean): String {
    val digits = removePrefix("+")
    if (digits.isEmpty() || digits.any { !it.isDigit() }) return this
    return digits.trimStart { it.digitToIntOrNull() == 0 }
        .ifEmpty { if (allowZero) "0" else "" }
}

internal class AmountFormatter(locale: Locale) {
    private val symbols = DecimalFormatSymbols.getInstance(locale)
    private val groupingSize = (NumberFormat.getIntegerInstance(locale) as? DecimalFormat)
        ?.takeIf { it.isGroupingUsed }?.groupingSize ?: 0
    val decimalSeparator: Char get() = symbols.decimalSeparator
    private val segments = Regex("[^+*/-]+|[+*/-]")
    private val groupedOperand = if (groupingSize > 0) {
        val group = Regex.escape(symbols.groupingSeparator.toString())
        val decimal = Regex.escape(decimalSeparator.toString())
        Regex("[0-9]{1,$groupingSize}(?:$group[0-9]{$groupingSize})+(?:$decimal[0-9]*)?")
    } else null

    fun normalize(input: CharSequence): String? {
        if (input.length > 512) return null
        val localized = buildString {
            input.forEach { character ->
                append(when (character) {
                    '−', symbols.minusSign -> '-'
                    '×' -> '*'
                    '÷' -> '/'
                    else -> character.digitToIntOrNull()?.digitToChar() ?: character
                })
            }
        }
        return buildString {
            for (segment in segments.findAll(localized)) {
                val token = segment.value.trim()
                if (symbols.groupingSeparator in token && groupedOperand?.matches(token) != true) return null
                token.forEach { character ->
                    if (character != symbols.groupingSeparator) {
                        append(if (character == decimalSeparator) '.' else character)
                    }
                }
            }
        }
    }

    fun format(input: String): String = StringBuilder(input).apply {
        displayEdits(input) { start, end, text -> replace(start, end, text) }
    }.toString()

    /** Emits edits right to left so inserted separators never shift the remaining indices. */
    fun displayEdits(input: CharSequence, replace: (Int, Int, String) -> Unit) {
        var integerEnd = input.length
        var operandStart = input.length
        for (index in input.indices.reversed()) {
            val character = input[index]
            if (index < operandStart && (character in '0'..'9' || character == '.')) {
                // Locate the integer part before walking this operand from right to left.
                operandStart = index
                while (operandStart > 0 && (input[operandStart - 1] in '0'..'9' || input[operandStart - 1] == '.')) {
                    operandStart--
                }
                integerEnd = operandStart
                while (integerEnd < input.length && input[integerEnd] in '0'..'9') integerEnd++
            }
            val display = when (character) {
                '.' -> decimalSeparator.toString()
                '-', '*', '/', '+' -> {
                    val symbol = when (character) {
                        '-' -> "−"
                        '*' -> "×"
                        '/' -> "÷"
                        else -> "+"
                    }
                    if (index == 0 && character == '-') symbol else " $symbol "
                }
                in '0'..'9' -> {
                    val digitsToRight = integerEnd - index - 1
                    if (groupingSize > 0 && digitsToRight > 0 && digitsToRight % groupingSize == 0) {
                        replace(index + 1, index + 1, symbols.groupingSeparator.toString())
                    }
                    (symbols.zeroDigit + (character - '0')).toString()
                }
                else -> character.toString()
            }
            if (display.length != 1 || display[0] != character) {
                replace(index, index + 1, display)
            }
        }
    }
}
