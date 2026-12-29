package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.LedgerType
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.BackupCodec
import com.lieumanh.fintracking.data.repository.LedgerSnapshot
import com.lieumanh.fintracking.domain.FinanceMath
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {
    private val bank = wallet("bank", 10_000_000)
    private val card = wallet("card", 0, "CREDIT")
    private val food = category("food", LedgerType.EXPENSE)
    private val groceries = category("groceries", LedgerType.EXPENSE, food.id)
    private val salary = category("salary", LedgerType.INCOME)
    private val original = LedgerSnapshot(
        listOf(bank, card),
        listOf(food, groceries, salary),
        listOf(
            transaction("income", LedgerType.INCOME, 1_000_000, null, bank.id, salary.id),
            transaction("purchase", LedgerType.EXPENSE, 500_000, card.id, null, groceries.id),
            transaction("repayment", LedgerType.TRANSFER, 300_000, bank.id, card.id, null)
        ),
        AppSettings("DARK", "VI", "CODE", bank.id)
    )

    @Test fun roundTripPreservesLedgerSettingsBalancesHistoryAndReports() {
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(original, decoded)
        assertEquals(
            FinanceMath.totalBalance(original.wallets, original.transactions),
            FinanceMath.totalBalance(decoded.wallets, decoded.transactions)
        )
        original.wallets.forEach { wallet ->
            assertEquals(
                FinanceMath.balance(wallet, original.transactions),
                FinanceMath.balance(decoded.wallets.first { it.id == wallet.id }, decoded.transactions)
            )
        }
        val included = original.wallets.map { it.id }.toSet()
        val originalHistory = FinanceMath.filtered(original.transactions, null, included, 0, 10)
        val restoredHistory = FinanceMath.filtered(decoded.transactions, null, included, 0, 10)
        assertEquals(originalHistory, restoredHistory)
        assertEquals(FinanceMath.totals(originalHistory), FinanceMath.totals(restoredHistory))
        val parents = original.categories.associate { it.id to it.parentId }
        assertEquals(
            FinanceMath.categoryTotals(originalHistory, LedgerType.EXPENSE, parents),
            FinanceMath.categoryTotals(restoredHistory, LedgerType.EXPENSE, parents)
        )
    }

    @Test fun corruptedVersionReferencesAmountsAndIdsAreRejected() {
        val encoded = BackupCodec.encode(original)
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(JSONObject(encoded).put("version", 2).toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            val root = JSONObject(encoded)
            root.getJSONArray("transactions").getJSONObject(0).put("destinationWalletId", "missing")
            BackupCodec.decode(root.toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            val root = JSONObject(encoded)
            root.getJSONArray("transactions").getJSONObject(1).put("amount", -1)
            BackupCodec.decode(root.toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            val root = JSONObject(encoded)
            root.getJSONArray("transactions").getJSONObject(1).put("amount", "500000")
            BackupCodec.decode(root.toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            val root = JSONObject(encoded)
            root.getJSONArray("wallets").getJSONObject(1).put("id", "bank")
            BackupCodec.decode(root.toString())
        }
    }

    private fun wallet(id: String, opening: Long, type: String = "BANK") = WalletEntity(
        id, id, type, "wallet", 0xFF219653, opening, null, true, 0, false, 1, 1
    )

    private fun category(id: String, type: String, parentId: String? = null) = CategoryEntity(
        id, id, type, parentId, "more", 0xFF219653, 0, false, null, 1, 1
    )

    private fun transaction(
        id: String, type: String, amount: Long, source: String?, destination: String?,
        category: String?
    ) = TransactionEntity(id, type, amount, source, destination, category, "", 1, 1, 1)
}
