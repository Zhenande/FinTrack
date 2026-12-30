package com.lieumanh.fintracking

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.LedgerSnapshot
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.domain.FinanceMath
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinanceRepositoryInstrumentedTest {
    @Test fun failedRestorePreservesExistingRows() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FinanceRepository(db, AppPreferences(context))
            val bank = wallet("bank", 10_000_000)
            val food = category("food")
            val purchase = transaction("purchase", LedgerType.EXPENSE, 500_000,
                bank.id, null, food.id)
            repository.saveWallet(bank)
            repository.saveCategory(food)
            repository.saveTransaction(purchase)
            val before = Triple(db.financeDao().allWallets(), db.financeDao().allCategories(),
                db.financeDao().allTransactions())
            val invalid = LedgerSnapshot(listOf(bank), listOf(food),
                listOf(purchase.copy(sourceWalletId = "missing")), AppSettings())
            var rejected = false
            try {
                repository.restore(invalid)
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(before.first, db.financeDao().allWallets())
            assertEquals(before.second, db.financeDao().allCategories())
            assertEquals(before.third, db.financeDao().allTransactions())
        } finally {
            db.close()
        }
    }

    @Test fun transferEditAndDeleteRecalculatePersistedBalances() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FinanceRepository(db, AppPreferences(context))
            val bank = wallet("bank", 10_000_000)
            val card = wallet("card", 0, "CREDIT")
            val food = category("food")
            repository.saveWallet(bank)
            repository.saveWallet(card)
            repository.saveCategory(food)
            repository.saveTransaction(transaction("purchase", LedgerType.EXPENSE, 500_000,
                card.id, null, food.id))
            val repayment = transaction("repayment", LedgerType.TRANSFER, 500_000,
                bank.id, card.id, null)
            repository.saveTransaction(repayment)
            suspend fun balances(): Pair<Long, Long> {
                val rows = db.financeDao().allTransactions()
                return FinanceMath.balance(bank.toDomain(), rows.map { it.toDomain() }) to
                    FinanceMath.balance(card.toDomain(), rows.map { it.toDomain() })
            }
            assertEquals(9_500_000L to 0L, balances())
            repository.saveTransaction(repayment.copy(amount = 300_000))
            assertEquals(9_700_000L to -200_000L, balances())
            repository.deleteTransaction(repayment)
            assertEquals(10_000_000L to -500_000L, balances())
        } finally {
            db.close()
        }
    }

    private fun wallet(id: String, opening: Long, type: String = "BANK") = WalletEntity(
        id, id, type, "wallet", 0xFF219653, opening, null, true, 0, false, 1, 1
    )

    private fun category(id: String) = CategoryEntity(
        id, id, LedgerType.EXPENSE, null, "more", 0xFF219653, 0, false, null, 1, 1
    )

    private fun transaction(
        id: String, type: String, amount: Long, source: String?, destination: String?,
        category: String?
    ) = TransactionEntity(id, type, amount, source, destination, category, "", 1, 1, 1)
}
