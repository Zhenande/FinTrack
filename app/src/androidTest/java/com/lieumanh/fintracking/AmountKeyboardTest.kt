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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.AmountInputState
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.transactions.TransactionForm
import org.junit.Assert.assertEquals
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

    @Test fun keypadAndTextReplacementRemoveLeadingZeros() {
        showForm()
        val amount = compose.onNodeWithTag("amount")
        amount.performClick()

        digit("0")
        digit("00")
        assertAmount("")
        digit("1")
        digit("00")
        assertAmount("100")

        amount.performTextReplacement("001,200+00030")
        assertAmount("1,200 + 30")
        key("Equals")
        assertAmount("1,230")

        amount.performTextReplacement("102")
        amount.performTextInputSelection(TextRange(0, 1), relativeToOriginalText = true)
        key("Backspace")
        assertAmount("2")
    }

    @Test fun zeroRemainsAvailableForOpeningBalances() {
        showForm(positiveOnly = false)
        compose.onNodeWithTag("amount").performClick()
        digit("00")
        assertAmount("0")
        compose.onNodeWithText("Done").performClick()
        assertAmount("0")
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
        digit("1")
        key("Subtract")
        digit("1")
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

    @Test fun addTransactionDismissesTheKeypadAndSavesOnlyWithSave() {
        val cash = Wallet("cash", "Cash", "CASH", "cash", 0xFF219653, 0, null, true, 0, false, 1, 1)
        val food = Category("food", "Food", LedgerType.EXPENSE, null, "food", 0xFFD9534F, 0, false, null, 1, 1)
        val submitted = mutableListOf<Transaction>()
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = "EN")) {
                    TransactionForm(
                        existing = null,
                        duplicate = false,
                        wallets = listOf(cash),
                        categories = listOf(food),
                        lastWalletId = cash.id,
                        onSave = { transaction, _ -> submitted.add(transaction) },
                        onAddWallet = {},
                        onBack = {},
                        currencyStyle = "VND",
                    )
                }
            }
        }

        digit("1")
        digit("00")
        key("Add")
        digit("2")
        val save = compose.onNodeWithText("Save")
        save.performClick()
        compose.runOnIdle { assertEquals(0, submitted.size) }

        val category = compose.onNodeWithText("Select category")
        category.performScrollTo().performTouchInput { click() }
        compose.onNodeWithText("Done").assertDoesNotExist()
        compose.onNodeWithText(food.name).performScrollTo().performClick()

        val amount = compose.onNodeWithContentDescription("Amount")
        amount.performScrollTo().performTouchInput { click() }
        val done = compose.onNodeWithText("Done")
        done.assertIsDisplayed()
        done.performClick()
        done.assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, submitted.size) }

        save.performClick().assertIsNotEnabled()

        compose.runOnIdle {
            val saved = submitted.single()
            assertEquals(102L, saved.amount)
            assertEquals(LedgerType.EXPENSE, saved.type)
            assertEquals(cash.id, saved.sourceWalletId)
            assertEquals(food.id, saved.categoryId)
        }
    }

    private fun showForm(language: String = "EN", fractionDigits: Int = 0, positiveOnly: Boolean = true) {
        compose.runOnUiThread {
            compose.activity.setContent {
                FinTheme(AppSettings(language = language)) {
                    val amount = rememberAmountInputState(
                        initialText = "", fractionDigits = fractionDigits, positiveOnly = positiveOnly,
                    )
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
