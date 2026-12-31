package com.lieumanh.fintracking

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.lieumanh.fintracking.app.quick.QuickTransactionIntents
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.FinanceRepository
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickTransactionNavigationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun shortcutOpensExistingFormAndWarmShortcutProtectsTheDraft() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        val preferences = AppPreferences(context)
        val repository = FinanceRepository(AppDatabase.get(context), preferences)
        val before = runBlocking { repository.snapshot() }
        val cash = wallet("Shortcut cash")
        val bank = wallet("Shortcut bank")
        try {
            runBlocking {
                repository.saveWallet(cash)
                repository.saveWallet(bank)
                preferences.update(
                    before.settings.copy(
                        language = "EN", quickEnabled = true, quickWalletIds = listOf(cash.id, bank.id)
                    ),
                    restoreQuick = true
                )
            }
            QuickTransactionIntents.pending(context, cash.id).send()
            awaitText(cash.name)
            compose.onNodeWithText("Expense").assertIsSelected()

            QuickTransactionIntents.pending(context, bank.id).send()
            awaitText("Open the wallet shortcut?")
            compose.onNodeWithText("Keep editing").performClick()
            awaitText(cash.name)

            QuickTransactionIntents.pending(context, bank.id).send()
            awaitText("Open the wallet shortcut?")
            compose.onNodeWithText("Discard and open").performClick()
            awaitText(bank.name)
            assertEquals(before.transactions, runBlocking { repository.snapshot().transactions })
        } finally {
            instrumentation.runOnMainSync {
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<MainActivity>().forEach { it.finish() }
            }
            runBlocking { repository.restore(before) }
        }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(timeoutMillis = 12_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun wallet(name: String) = WalletEntity(
        UUID.randomUUID().toString(), name, "BANK", "bank", 0xFF219653,
        0, null, true, 0, false, 1, 1
    )
}
