package com.lieumanh.fintracking.ui.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.ArithmeticExpressionEvaluator
import com.lieumanh.fintracking.domain.CalculationResult
import java.math.BigDecimal

internal class AmountInputState(
    val textField: TextFieldState,
    private val evaluator: ArithmeticExpressionEvaluator,
    private val optional: Boolean,
    private val positiveOnly: Boolean,
    keyboardVisibility: MutableState<Boolean>,
) {
    val focusRequester = FocusRequester()
    var keyboardRequested by keyboardVisibility
    private var failure by mutableStateOf<Pair<String, Int>?>(null)

    val fractionDigits: Int get() = evaluator.fractionDigits
    val error: Int? get() = failure?.takeIf { it.first == textField.text.toString() }?.second

    fun acceptsDraft(value: CharSequence): Boolean = evaluator.acceptsDraft(value)

    fun insert(value: String) = textField.edit {
        val start = selection.min
        val end = selection.max
        if (acceptsDraft(asCharSequence().toString().replaceRange(start, end, value))) {
            replace(start, end, value)
            selection = TextRange(start + value.length)
            failure = null
        }
    }

    fun backspace() {
        val selection = textField.selection
        val start = if (selection.collapsed) (selection.min - 1).coerceAtLeast(0) else selection.min
        textField.edit {
            if (acceptsDraft(asCharSequence().toString().removeRange(start, selection.max))) {
                replace(start, selection.max, "")
                this.selection = TextRange(start)
                failure = null
            }
        }
    }

    fun clear() {
        textField.setTextAndPlaceCursorAtEnd("")
        failure = null
    }

    fun evaluate() {
        resolve(validate = false)
    }

    /** Finalizes the draft for Done or form submission. A null result indicates a validation error. */
    fun confirm(): ConfirmedAmount? = resolve(validate = true)

    private fun resolve(validate: Boolean): ConfirmedAmount? {
        val expression = textField.text.toString()
        if (validate && optional && expression.isEmpty()) {
            failure = null
            return ConfirmedAmount(null)
        }
        return when (val result = evaluator.evaluate(expression)) {
            is CalculationResult.Value -> {
                val amount = result.amount
                if (validate && positiveOnly && amount.signum() <= 0) {
                    fail(expression, R.string.app_amount_must_be_positive)
                } else {
                    textField.setTextAndPlaceCursorAtEnd(amount.stripTrailingZeros().toPlainString())
                    failure = null
                    ConfirmedAmount(amount)
                }
            }
            CalculationResult.Error.INVALID,
            CalculationResult.Error.INCOMPLETE -> fail(expression, R.string.app_amount_expression_incomplete)
            CalculationResult.Error.DIVISION_BY_ZERO -> fail(expression, R.string.app_amount_division_by_zero)
            CalculationResult.Error.OVERFLOW -> fail(expression, R.string.app_amount_out_of_range)
        }
    }

    private fun fail(expression: String, message: Int): Nothing? {
        failure = expression to message
        return null
    }
}

internal data class ConfirmedAmount(val value: BigDecimal?)

@Composable
internal fun rememberAmountInputState(
    vararg identity: Any?,
    initialText: String,
    fractionDigits: Int = 0,
    optional: Boolean = false,
    positiveOnly: Boolean = false,
    autoFocus: Boolean = false,
): AmountInputState {
    val textField = rememberSaveable(*identity, saver = TextFieldState.Saver) { TextFieldState(initialText) }
    val keyboardVisibility = rememberSaveable(*identity) { mutableStateOf(autoFocus) }
    return remember(textField, fractionDigits, optional, positiveOnly, keyboardVisibility) {
        AmountInputState(textField, ArithmeticExpressionEvaluator(fractionDigits), optional, positiveOnly, keyboardVisibility)
    }
}
