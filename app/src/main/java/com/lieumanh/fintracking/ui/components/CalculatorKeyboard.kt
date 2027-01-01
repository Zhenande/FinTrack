package com.lieumanh.fintracking.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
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
    onSubmit: (() -> Unit)? = null,
    submitEnabled: Boolean = true,
    submitLabel: String? = null,
    contentModifier: Modifier = Modifier,
    onKeypadDone: (() -> Unit)? = null,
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
            onSubmit != null && maxHeight < 500.dp && maxWidth >= 480.dp -> 8
            onSubmit != null -> 4
            maxHeight < 420.dp && maxWidth >= 392.dp -> 7
            maxHeight < 500.dp && maxWidth >= 290.dp -> 5
            else -> 4
        }
        val pageMargin = if (onSubmit == null) 16.dp else 20.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth().then(contentModifier), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.fillMaxHeight()
                        .then(if (onSubmit == null) Modifier else Modifier.widthIn(max = 560.dp))
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = pageMargin, vertical = if (onSubmit == null) 16.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (onSubmit == null) 12.dp else 16.dp),
                    content = content,
                )
            }
            if (activeAmount != null) {
                CalculatorKeyboard(
                    modifier = if (onSubmit == null) Modifier else Modifier.widthIn(max = 560.dp),
                    columns = columns,
                    decimalSeparator = formatter.decimalSeparator.takeIf { activeAmount.fractionDigits > 0 },
                    onInsert = activeAmount::insert,
                    onBackspace = activeAmount::backspace,
                    onClear = activeAmount::clear,
                    onEquals = activeAmount::evaluate,
                    onDone = onKeypadDone ?: { if (activeAmount.confirm() != null) dismissKeyboard() },
                    showDockDone = onKeypadDone != null,
                    onSubmit = onSubmit,
                    submitEnabled = submitEnabled,
                    submitLabel = submitLabel,
                )
            } else if (onSubmit != null) {
                CalculatorSubmitButton(
                    onSubmit, submitEnabled,
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    submitLabel,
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
    showDockDone: Boolean,
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null,
    submitEnabled: Boolean = true,
    submitLabel: String? = null,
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
        if (onSubmit == null) {
            add(equals)
            add(done)
        }
    }
    val clearLabel = tr(R.string.app_amount_clear)
    val colors = MaterialTheme.colorScheme
    val isSubmitDock = onSubmit != null
    val keyGap = if (isSubmitDock) 8.dp else 4.dp

    Surface(
        modifier = modifier,
        shape = if (isSubmitDock) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            else RectangleShape,
        color = if (isSubmitDock) colors.surface else colors.surfaceContainer,
        border = if (isSubmitDock) BorderStroke(1.dp, colors.outline) else null,
        tonalElevation = if (isSubmitDock) 0.dp else 3.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                horizontal = if (isSubmitDock) 20.dp else 8.dp,
                vertical = if (isSubmitDock) 8.dp else 6.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(keyGap),
        ) {
            keys.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                    row.forEach { key ->
                        val action = when (key) {
                            backspace -> onBackspace
                            equals -> onEquals
                            done -> onDone
                            else -> { { onInsert(key.input) } }
                        }
                        val operator = isSubmitDock && key.input in listOf("/", "*", "-", "+")
                        CalculatorKeyButton(
                            key = key,
                            onClick = action,
                            modifier = Modifier.weight(1f),
                            onLongClick = onClear.takeIf { key == backspace },
                            longClickLabel = clearLabel.takeIf { key == backspace },
                            color = when {
                                key == done -> colors.primaryContainer
                                operator -> colors.secondaryContainer
                                isSubmitDock -> colors.surfaceVariant
                                else -> colors.surface
                            },
                            contentColor = when {
                                key == done -> colors.onPrimaryContainer
                                operator -> colors.onSecondaryContainer
                                else -> colors.onSurface
                            },
                        )
                    }
                }
            }
            if (onSubmit != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                    CalculatorKeyButton(
                        key = equals,
                        onClick = onEquals,
                        modifier = Modifier.weight(1f),
                        color = colors.surfaceVariant,
                        contentColor = colors.onSurface,
                        pill = true,
                    )
                    if (showDockDone) {
                        CalculatorKeyButton(
                            key = done,
                            onClick = onDone,
                            modifier = Modifier.weight(1.5f),
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            pill = true,
                        )
                    }
                    CalculatorSubmitButton(onSubmit, submitEnabled, Modifier.weight(3f), submitLabel)
                }
            }
        }
    }
}

@Composable
private fun CalculatorKeyButton(
    key: CalculatorKey,
    onClick: () -> Unit,
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    pill: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = if (pill) CircleShape else MaterialTheme.shapes.medium,
        color = color,
        contentColor = contentColor,
    ) {
        Box(
            Modifier.heightIn(min = 48.dp)
                .focusProperties { canFocus = false }
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = longClickLabel,
                    onLongClick = onLongClick,
                    onClick = onClick,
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

@Composable
private fun CalculatorSubmitButton(
    onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier, label: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.onPrimaryContainer,
            contentColor = colors.primaryContainer,
        ),
    ) {
        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label ?: tr(R.string.app_save), Modifier.padding(start = 8.dp))
    }
}
