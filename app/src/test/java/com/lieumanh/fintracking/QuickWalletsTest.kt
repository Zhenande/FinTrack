package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.model.selectedQuickWallets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QuickWalletsTest {
    @Test fun defaultsLeaveShortcutsAndNotificationDisabled() {
        val settings = AppSettings()
        assertFalse(settings.quickEnabled)
        assertEquals(emptyList<String>(), settings.quickWalletIds)
    }

    @Test fun onlySelectedExistingActiveRealWalletsAppearInConfiguredOrder() {
        val bank = wallet("bank")
        val cash = wallet("cash").copy(type = "CASH")
        val archived = wallet("archived").copy(isArchived = true)
        val aggregate = wallet("all").copy(type = "AGGREGATE")
        val rows = listOf(bank, aggregate, archived, cash)
        val ids = listOf("cash", "archived", "all", "deleted", "bank", "cash")
        assertEquals(listOf(cash, bank), selectedQuickWallets(rows, ids))
        assertEquals(listOf(bank), selectedQuickWallets(rows, listOf(bank.id)))
        assertEquals(emptyList<Wallet>(), selectedQuickWallets(rows, listOf("archived", "deleted")))
    }

    private fun wallet(id: String) = Wallet(
        id, id, "BANK", "bank", 0, 0, null, true, 0, false, 1, 1
    )
}
