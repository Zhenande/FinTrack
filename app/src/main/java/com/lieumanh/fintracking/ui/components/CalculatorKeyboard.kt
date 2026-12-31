package com.lieumanh.fintracking.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.ui.formatting.AmountFormatter
import com.lieumanh.fintracking.ui.theme.tr

@Composable
internal fun CalculatorForm(
    focusedAmount: AmountInputState?,
    formatter: AmountFormatter,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val activeAmount = focusedAmount?.takeIf { it.keyboardRequested }
    val dismissKeyboard: () -> Unit = {
        focusManager.clearFocus()
        activeAmount?.keyboardRequested = false
    }
    BackHandler(enabled = activeAmount != null, onBack = dismissKeyboard)

    BoxWithConstraints(modifier.fillMaxSize().imePadding()) {
        val columns = when {
            maxHeight < 420.dp && maxWidth >= 392.dp -> 7
            maxHeight < 500.dp && maxWidth >= 290.dp -> 5
            else -> 4
        }
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
            if (activeAmount != null) {
                CalculatorKeyboard(
                    columns = columns,
                    decimalSeparator = formatter.decimalSeparator.takeIf { activeAmount.fractionDigits > 0 },
                    onInsert = activeAmount::insert,
                    onBackspace = activeAmount::backspace,
                    onClear = activeAmount::clear,
                    onEquals = activeAmount::evaluate,
                    onDone = { if (activeAmount.confirm() != null) dismissKeyboard() },
                )
            }
        }
    }
}

private data class CalculatorKey(val label: String, val input: String = label, val description: String? = null)

@Composable
private fun CalculatorKeyboard(
    columns: Int,
    decimalSeparator: Char?,
    onInsert: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onDone: () -> Unit,
) {
    val backspace = CalculatorKey("⌫", description = tr(R.string.app_amount_backspace))
    val equals = CalculatorKey("=", description = tr(R.string.app_amount_equals))
    val done = CalculatorKey(tr(R.string.app_amount_done))
    val keys = buildList {
        add(CalculatorKey("7"))
        add(CalculatorKey("8"))
        add(CalculatorKey("9"))
        add(CalculatorKey("÷", "/", tr(R.string.app_amount_divide)))
        add(CalculatorKey("4"))
        add(CalculatorKey("5"))
        add(CalculatorKey("6"))
        add(CalculatorKey("×", "*", tr(R.string.app_amount_multiply)))
        add(CalculatorKey("1"))
        add(CalculatorKey("2"))
        add(CalculatorKey("3"))
        add(CalculatorKey("−", "-", tr(R.string.app_amount_subtract)))
        add(CalculatorKey("00"))
        add(CalculatorKey("0"))
        add(backspace)
        add(CalculatorKey("+", description = tr(R.string.app_amount_add)))
        if (decimalSeparator != null) add(CalculatorKey(decimalSeparator.toString(), ".", tr(R.string.app_amount_decimal)))
        add(equals)
        add(done)
    }
    val clearLabel = tr(R.string.app_amount_clear)

    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            keys.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { key ->
                        val action = when (key) {
                            backspace -> onBackspace
                            equals -> onEquals
                            done -> onDone
                            else -> { { onInsert(key.input) } }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                            color = if (key == done) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                            contentColor = if (key == done) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                        ) {
                            Box(
                                Modifier.heightIn(min = 48.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .focusProperties { canFocus = false }
                                    .combinedClickable(
                                        role = Role.Button,
                                        onLongClickLabel = clearLabel.takeIf { key == backspace },
                                        onLongClick = onClear.takeIf { key == backspace },
                                        onClick = action,
                                    )
                                    .semantics { key.description?.let { contentDescription = it } },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    key.label,
                                    modifier = if (key.description == null) Modifier else Modifier.clearAndSetSemantics {},
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
