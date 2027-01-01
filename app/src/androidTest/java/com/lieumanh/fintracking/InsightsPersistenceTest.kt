package com.lieumanh.fintracking

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.mapper.toColumns
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.BackupCodec
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.RoomInsightsRepository
import com.lieumanh.fintracking.domain.insights.*
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InsightsPersistenceTest {
    @Test
    fun defaultsOverridesAndHistoricalIdentitySurviveCategoryChangesAndBackupRestore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val finance = FinanceRepository(db, AppPreferences(context))
            val insights = RoomInsightsRepository(db)
            val card = WalletEntity("card", "Card", "CREDIT", "card", 0, 0, null, true, 0, false, 1, 1)
            val category = CategoryEntity("food", "Dining", "EXPENSE", null, "food", 0, 0, false, null, 1, 1)
            finance.saveWallet(card)
            finance.saveCategory(category)
            finance.saveCategory(category.copy(id = "other", name = "Other"))
            insights.saveGroup(FinancialGroup("life", "Lifestyle", 0))
            insights.saveGroup(FinancialGroup("family", "Family", 1))
            insights.savePolicy(CategoryPolicy("food", SpendingNature.WANT, "life"))
            val entry = TransactionEntity("first", "EXPENSE", 150, "card", null, "food", "", 1, 1, 1)
            finance.saveTransaction(entry)
            finance.saveTransaction(entry.copy(id = "override", expense = ExpenseSnapshot(
                classification = ExpenseClassification(SpendingNature.NEED, ExpenseRecurrence.FIXED, PurchaseIntent.UNPLANNED)
            ).toColumns()))

            finance.saveCategory(category.copy(name = "Restaurants"))
            insights.savePolicy(CategoryPolicy("food", SpendingNature.NEED, "family"))
            finance.saveTransaction(entry.copy(id = "later"))
            val month = YearMonth.of(2026, 12)
            insights.saveBudget(BudgetRule("food", "Restaurants", month, BudgetRuleKind.RECURRING, 500))
            insights.saveReview(MonthlyReview(month, "Family event", "Travel", null))
            finance.deleteCategory("food", "other", 3)
            insights.classify(setOf("first"), ExpenseClassification(intent = PurchaseIntent.IMPULSIVE))

            val rows = insights.ledger.first().transactions.associateBy { it.id }
            assertEquals("other", rows.getValue("first").categoryId)
            assertEquals("Dining", rows.getValue("first").expense?.categoryName)
            assertEquals("life", rows.getValue("first").expense?.groupId)
            assertEquals(SpendingNature.WANT, rows.getValue("first").expense?.classification?.nature)
            assertEquals(PurchaseIntent.IMPULSIVE, rows.getValue("first").expense?.classification?.intent)
            assertEquals(SpendingNature.NEED, rows.getValue("override").expense?.classification?.nature)
            assertEquals(ExpenseRecurrence.FIXED, rows.getValue("override").expense?.classification?.recurrence)
            assertEquals("Restaurants", rows.getValue("later").expense?.categoryName)
            assertEquals("family", rows.getValue("later").expense?.groupId)
            assertNull(db.insightsDao().policy("food"))
            val emptyCategory = category.copy(id = "empty", name = "Unused")
            finance.saveCategory(emptyCategory)
            insights.savePolicy(CategoryPolicy(emptyCategory.id, SpendingNature.NEED, null))
            finance.saveCategory(emptyCategory.copy(type = "INCOME"))
            assertNull(db.insightsDao().policy(emptyCategory.id))

            val snapshot = finance.snapshot()
            val restored = BackupCodec.decode(BackupCodec.encode(snapshot))
            assertEquals(snapshot, restored)
            finance.restore(restored)
            assertEquals(snapshot, finance.snapshot())
        } finally {
            db.close()
        }
    }
}
