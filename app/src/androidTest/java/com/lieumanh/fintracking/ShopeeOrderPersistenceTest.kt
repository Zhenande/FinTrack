package com.lieumanh.fintracking

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.BackupCodec
import com.lieumanh.fintracking.data.repository.FinanceRepository
import com.lieumanh.fintracking.data.repository.RoomLedgerRepository
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.model.AllocationStatus
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.SHOPEE_CATEGORY_KEY
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShopeeOrderPersistenceTest {
    @Test fun conversionAllocationEditsAndRestoreKeepOnePaymentAndStableReferences() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.lieumanh.fintracking.instrumented", context.packageName)
        val prefs = AppPreferences(context)
        val original = prefs.settings.first()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repository = FinanceRepository(db, prefs)
        val ledger = RoomLedgerRepository(repository)
        val card = WalletEntity("card", "Card", "CREDIT", "card", 0, 0, 1_000_000, true, 0, false, 1, 1)
        val shopee = CategoryEntity("shop", "Shopee", "EXPENSE", null, "bag", 0, 0, false, SHOPEE_CATEGORY_KEY, 1, 1)
        val other = shopee.copy(id = "other", systemKey = null)
        val children = listOf("Children", "Pets", "Electronics").mapIndexed { index, name ->
            shopee.copy(id = "sub" + index, name = name, parentId = shopee.id, systemKey = null)
        }
        val payment = TransactionEntity("pay", "EXPENSE", 700_000, card.id, null, shopee.id, "", 1, 1, 1)
        val items = listOf(
            ShopeeOrderItem("a", 350_000, "sub0", "Diapers", "", "one-order"),
            ShopeeOrderItem("b", 200_000, "sub1", "Food", "", "one-order"),
            ShopeeOrderItem("c", 150_000, "sub2", "Accessories", "")
        )
        suspend fun current() = ledger.transactions.first().single()
        try {
            repository.saveWallet(card)
            repository.saveCategory(shopee)
            repository.saveCategory(other)
            children.forEach { repository.saveCategory(it) }
            repository.reorderCategories("sub2", "sub0")
            assertEquals("sub2", db.financeDao().allCategories().filter { it.parentId == shopee.id }.first().id)
            repository.saveTransaction(payment)
            assertNull(current().combinedOrder)
            rejected { repository.saveTransaction(payment.copy(categoryId = other.id), CombinedOrder()) }
            repository.saveTransaction(payment, CombinedOrder())
            assertEquals(AllocationStatus.PENDING, current().combinedOrder!!.allocation(700_000).status)
            repository.saveTransaction(payment, CombinedOrder(items.take(2)))
            assertEquals(150_000.toBigInteger(), current().combinedOrder!!.allocation(700_000).remaining)
            rejected { repository.saveTransaction(payment.copy(amount = 549_999), CombinedOrder(items.take(2))) }
            rejected { repository.saveTransaction(payment, CombinedOrder(items + items[0].copy(id = "too-much"))) }
            rejected { repository.saveTransaction(payment, CombinedOrder(items.map { it.copy(subcategoryId = other.id) })) }
            repository.saveTransaction(payment, CombinedOrder(items))
            assertEquals(-700_000L, FinanceMath.balance(card.toDomain(), ledger.transactions.first()))
            assertEquals(700_000L, FinanceMath.totals(ledger.transactions.first()).expense)
            repository.saveCategory(shopee.copy(name = "Market"))
            repository.saveCategory(children[0].copy(name = "Family", isArchived = true))
            rejected { repository.deleteCategory("sub0", null, 0) }
            val edited = items.reversed().map { if (it.id == "a") it.copy(description = "Diapers, small size") else it }
            repository.saveTransaction(payment.copy(note = "Updated", transactionDate = 2), CombinedOrder(edited))
            val row = current()
            assertEquals(2L, row.transactionDate)
            assertEquals(listOf("c", "b", "a"), row.combinedOrder!!.items.map { it.id })
            assertEquals("Children", row.combinedOrder!!.items.last().expense?.categoryName)
            val snapshot = repository.snapshot()
            val encoded = BackupCodec.encode(snapshot)
            assertEquals(4, JSONObject(encoded).getInt("version"))
            val roundTrip = BackupCodec.decode(encoded)
            assertEquals(snapshot, roundTrip)
            repository.restore(roundTrip)
            assertEquals(snapshot, repository.snapshot())
            rejected { repository.saveTransaction(payment.copy(categoryId = other.id)) }
            repository.saveTransaction(payment, CombinedOrder(edited.dropLast(1)))
            assertEquals(350_000.toBigInteger(), current().combinedOrder!!.allocation(700_000).remaining)
            rejected { repository.saveTransaction(payment) }
            repository.saveTransaction(payment, confirmAllocationRemoval = true)
            assertNull(current().combinedOrder)
            assertEquals(700_000L, current().amount)
            repository.saveTransaction(payment, CombinedOrder(items.drop(1)))
            repository.saveTransaction(payment.copy(categoryId = other.id), confirmAllocationRemoval = true)
            assertNull(current().combinedOrder)
            repository.saveTransaction(payment, CombinedOrder(items.drop(1)))
            repository.deleteTransaction(payment)
            assertTrue(ledger.transactions.first().isEmpty())
            assertTrue(db.combinedOrderDao().items().isEmpty())
            assertTrue(db.combinedOrderDao().orders().isEmpty())
        } finally {
            prefs.update(original, restoreGrouping = true, restoreQuick = true)
            db.close()
        }
    }

    private suspend fun rejected(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected an invalid write to be rejected")
        } catch (_: IllegalArgumentException) {
        }
    }
}
