package com.lieumanh.fintracking.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lieumanh.fintracking.ui.formatting.AmountFormatter
import com.lieumanh.fintracking.ui.theme.LocalLanguage
import com.lieumanh.fintracking.ui.theme.tr
import java.util.Locale
import kotlinx.coroutines.awaitCancellation

@Composable
internal fun rememberAmountFormatter(): AmountFormatter {
    val language = LocalLanguage.current
    return remember(language) {
        AmountFormatter(if (language == "VI") Locale.forLanguageTag("vi-VN") else Locale.US)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AmountTextField(
    state: AmountInputState,
    formatter: AmountFormatter,
    label: String,
    currencyLabel: String,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    displayColor: Color? = null,
) {
    val bringIntoView = remember { BringIntoViewRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state.keyboardRequested) state.focusRequester.requestFocus()
    }
    LaunchedEffect(focused) {
        if (focused) bringIntoView.bringIntoView()
    }

    val input = remember(state, formatter) {
        InputTransformation {
            for (index in changes.changeCount - 1 downTo 0) {
                val range = changes.getRange(index)
                val entered = asCharSequence().subSequence(range.min, range.max).toString()
                val normalized = formatter.normalize(entered)
                if (normalized == null || (normalized.isEmpty() && entered.isNotEmpty())) {
                    revertAllChanges()
                    return@InputTransformation
                }
                if (entered != normalized) replace(range.min, range.max, normalized)
            }
            state.validateEdit(this)
        }
    }
    val output = remember(formatter) {
        OutputTransformation {
            formatter.displayEdits(asCharSequence().toString(), ::replace)
        }
    }
    val errorId = state.error
    val fieldModifier = Modifier.fillMaxWidth()
        .focusRequester(state.focusRequester)
        .bringIntoViewRequester(bringIntoView)
        .onFocusChanged {
            if (focused != it.isFocused) {
                focused = it.isFocused
                state.keyboardRequested = focused
                if (focused) keyboard?.hide()
                onFocus(focused)
            }
        }
        .pointerInput(state) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (focused) state.keyboardRequested = true
            }
        }
        .onPreviewKeyEvent { event ->
            if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                if (event.type == KeyEventType.KeyUp && state.confirm() != null) {
                    focusManager.clearFocus()
                    // Android can restore input focus immediately in hardware-keyboard mode.
                    state.keyboardRequested = false
                }
                return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                event.utf16CodePoint == '='.code -> {
                    state.evaluate()
                    true
                }
                state.fractionDigits > 0 && (event.utf16CodePoint == '.'.code ||
                    event.utf16CodePoint == formatter.decimalSeparator.code) -> {
                    state.insert(".")
                    true
                }
                else -> false
            }
        }
    val keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false)
    InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
        if (displayColor == null) {
            OutlinedTextField(
                state = state.textField,
                label = { Text(label) },
                suffix = { Text(currencyLabel) },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = keyboardOptions,
                inputTransformation = input,
                outputTransformation = output,
                isError = errorId != null,
                supportingText = errorId?.let { id -> { Text(tr(id)) } },
                modifier = modifier.then(fieldModifier),
            )
        } else {
            val colors = MaterialTheme.colorScheme
            val errorMessage = errorId?.let { tr(it) }
            val amountStyle = MaterialTheme.typography.headlineLarge.copy(
                color = displayColor,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            )
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, if (errorId != null) colors.error else colors.outline),
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        label,
                        Modifier.clearAndSetSemantics {},
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            state = state.textField,
                            modifier = Modifier.weight(1f).then(fieldModifier).semantics {
                                contentDescription = label
                                errorMessage?.let { error(it) }
                            },
                            textStyle = amountStyle,
                            cursorBrush = SolidColor(displayColor),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = keyboardOptions,
                            inputTransformation = input,
                            outputTransformation = output,
                            decorator = { innerTextField ->
                                Box {
                                    if (state.textField.text.isEmpty()) {
                                        Text("0", Modifier.clearAndSetSemantics {}, style = amountStyle)
                                    }
                                    innerTextField()
                                }
                            },
                        )
                        Surface(shape = CircleShape, color = colors.surfaceVariant) {
                            Text(
                                currencyLabel, Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (errorMessage != null) {
                        Text(errorMessage, color = colors.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
