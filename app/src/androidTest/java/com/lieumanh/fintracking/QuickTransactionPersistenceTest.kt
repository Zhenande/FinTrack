package com.lieumanh.fintracking

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.app.quick.QuickTransactionIntents
import com.lieumanh.fintracking.data.repository.AppPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickTransactionPersistenceTest {
    @Test fun walletActionsHaveDistinctImmutablePendingIntents() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bank = QuickTransactionIntents.pending(context, "bank")
        assertEquals(bank, QuickTransactionIntents.pending(context, "bank"))
        assertNotEquals(bank, QuickTransactionIntents.pending(context, "cash"))
        assertNotEquals(bank, QuickTransactionIntents.pending(context))
        if (android.os.Build.VERSION.SDK_INT >= 31) assertTrue(bank.isImmutable)
    }

    @Test fun configurationPersistsAndDisablingKeepsWalletOrder() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        val preferences = AppPreferences(context)
        val original = preferences.settings.first()
        try {
            preferences.update(original.copy(quickEnabled = false, quickWalletIds = emptyList()), restoreQuick = true)
            preferences.setQuickWallet("cash", true)
            preferences.setQuickWallet("bank", true)
            preferences.setQuickWallet("cash", true)
            preferences.moveQuickWallet("bank", "cash")
            preferences.setQuickEnabled(true)
            val reopened = AppPreferences(context)
            assertTrue(reopened.settings.first().quickEnabled)
            assertEquals(listOf("bank", "cash"), reopened.settings.first().quickWalletIds)
            reopened.setQuickEnabled(false)
            assertFalse(preferences.settings.first().quickEnabled)
            assertEquals(listOf("bank", "cash"), preferences.settings.first().quickWalletIds)
        } finally {
            preferences.update(original, restoreQuick = true)
        }
    }
}
