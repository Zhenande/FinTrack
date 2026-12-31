package com.lieumanh.fintracking

import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.ui.components.AmountInputState
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.theme.FinTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AmountKeyboardTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun keypadFormatsEvaluatesAndConfirmsWithoutShowingTheSystemKeyboard() {
        showForm()
        val amount = compose.onNodeWithTag("amount")
        amount.performClick().assertIsFocused()
        compose.onNodeWithText("Done").assertIsDisplayed()
        compose.runOnIdle {
            val insets = ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
            assertFalse(insets?.isVisible(WindowInsetsCompat.Type.ime()) == true)
        }

        digit("1")
        digit("00")
        digit("0")
        assertAmount("1,000")
        key("Add")
        digit("5")
        digit("00")
        assertAmount("1,000 + 500")
        key("Equals")
        assertAmount("1,500")
        key("Multiply")
        digit("2")
        compose.onNodeWithText("Done").performClick()
        assertAmount("3,000")
        compose.onNodeWithText("Done").assertDoesNotExist()
    }

    @Test fun invalidExpressionsKeepTheKeyboardOpenAndBackOrAnotherFieldDismissesIt() {
        showForm()
        val amount = compose.onNodeWithTag("amount")
        amount.performClick()
        digit("5")
        key("Divide")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Enter a complete amount or calculation.").assertIsDisplayed()
        digit("0")
        key("Equals")
        compose.onNodeWithText("Cannot divide by zero.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Backspace").performTouchInput { longClick() }
        assertAmount("")
        digit("0")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Enter an amount greater than zero.").assertIsDisplayed()

        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.onNodeWithText("Done").assertDoesNotExist()
        amount.performClick()
        compose.onNodeWithTag("note").performClick().assertIsFocused()
        compose.onNodeWithText("Done").assertDoesNotExist()
    }

    @Test fun replacingASelectionAndDeletingAcrossGroupingUseRawDigits() {
        showForm()
        val amount = compose.onNodeWithTag("amount")
        amount.performClick()
        digit("1")
        digit("00")
        digit("00")
        assertAmount("10,000")
        amount.performTextInputSelection(TextRange(1, 4), relativeToOriginalText = false)
        digit("2")
        assertAmount("1,200")
        key("Backspace")
        assertAmount("100")
    }

    @Test fun hardwareKeysEnterLocalizedDecimalsAndConfirm() {
        showForm(language = "VI", fractionDigits = 2)
        compose.onNodeWithTag("amount").performClick().assertIsFocused()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_1)
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_PERIOD)
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_5)
        assertAmount("1,5")
        compose.onNodeWithContentDescription("Cộng").performClick()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_2)
        assertAmount("1,5 + 2")
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        assertAmount("3,5")
        compose.onNodeWithText("Xong").assertDoesNotExist()
    }

    private fun showForm(language: String = "EN", fractionDigits: Int = 0) {
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = language)) {
                    val amount = rememberAmountInputState(initialText = "", fractionDigits = fractionDigits, positiveOnly = true)
                    val formatter = rememberAmountFormatter()
                    var active by remember { mutableStateOf<AmountInputState?>(null) }
                    var note by remember { mutableStateOf("") }
                    CalculatorForm(active, formatter) {
                        AmountTextField(
                            amount, formatter, "Amount", "VND",
                            onFocus = { active = if (it) amount else null },
                            modifier = Modifier.testTag("amount"),
                        )
                        OutlinedTextField(
                            note, { note = it }, label = { Text("Note") }, modifier = Modifier.testTag("note"),
                        )
                    }
                }
            }
        }
    }

    private fun digit(value: String) = compose.onNodeWithText(value).performClick()

    private fun key(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun assertAmount(display: String) {
        compose.onNodeWithTag("amount").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(display)),
        )
    }
}
