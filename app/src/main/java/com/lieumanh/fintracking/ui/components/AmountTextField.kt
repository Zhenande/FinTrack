package com.lieumanh.fintracking.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
            if (!state.acceptsDraft(asCharSequence())) revertAllChanges()
        }
    }
    val output = remember(formatter) {
        OutputTransformation {
            formatter.displayEdits(asCharSequence().toString(), ::replace)
        }
    }
    val error = state.error

    InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
        OutlinedTextField(
            state = state.textField,
            label = { Text(label) },
            suffix = { Text(currencyLabel) },
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
            inputTransformation = input,
            outputTransformation = output,
            isError = error != null,
            supportingText = error?.let { id -> { Text(tr(id)) } },
            modifier = modifier.fillMaxWidth()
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
                },
        )
    }
}
