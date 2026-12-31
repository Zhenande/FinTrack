package com.lieumanh.fintracking

import androidx.lifecycle.SavedStateHandle
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.FinanceMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.lieumanh.fintracking.ui.transactions.TransactionFilters
import com.lieumanh.fintracking.ui.transactions.TransactionsViewModel
import java.math.BigInteger
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TransactionsViewModelTest {
    private val day = LocalDate.of(2026, 12, 29)
    private val time = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val bank = Wallet("bank", "Bank", "BANK", "bank", 0, 1_000, null,
        true, 0, false, 1, 1)
    private val food = Category("food", "Food", LedgerType.EXPENSE, null,
        "cart", 0, 0, false, null, 1, 1)
    private val child = food.copy(id = "child", name = "Groceries", parentId = "food")
    private val purchase = Transaction("expense", LedgerType.EXPENSE, 100, "bank",
        null, "child", "lunch", time, 1, 1)
    private val salary = Transaction("income", LedgerType.INCOME, 500, null,
        "bank", "salary", "pay", time, 1, 1)
    private val incomeCategory = food.copy(id = "salary", type = LedgerType.INCOME)

    @Test fun filtersAndTotalsFollowVisibleRows() {
        val model = model()
        model.setSources(listOf(bank), listOf(food, child, incomeCategory),
            listOf(purchase, salary), null, "SYMBOL", "EN", null, DateRange(day, day))
        assertEquals(BigInteger.valueOf(500), FinanceMath.exactTotals(model.uiState.value.rows).income)
        assertEquals(BigInteger.valueOf(100), FinanceMath.exactTotals(model.uiState.value.rows).expense)
        assertEquals(1_400L, FinanceMath.balance(bank, listOf(purchase, salary)))

        model.applyFilters(TransactionFilters(categoryId = "food", customRange = DateRange(day, day)))
        assertEquals(listOf("expense"), model.uiState.value.rows.map { it.id })
        model.setSearch("pay")
        assertEquals(emptyList<Transaction>(), model.uiState.value.rows)
        model.applyFilters(TransactionFilters(type = LedgerType.INCOME, customRange = DateRange(day, day)))
        assertEquals(listOf("income"), model.uiState.value.rows.map { it.id })
        assertEquals(BigInteger.valueOf(500), FinanceMath.exactTotals(model.uiState.value.rows).income)
        assertEquals(BigInteger.valueOf(0), FinanceMath.exactTotals(model.uiState.value.rows).expense)
    }

    @Test fun clearedInitialCategoryStaysClearedAfterStateRestore() {
        val saved = SavedStateHandle()
        val first = model(saved)
        first.setSources(listOf(bank), listOf(food, child), listOf(purchase),
            null, "SYMBOL", "EN", "food", DateRange(day, day))
        assertEquals("food", first.uiState.value.categoryId)
        first.applyFilters(TransactionFilters(customRange = DateRange(day, day)))
        val restored = model(saved)
        restored.setSources(listOf(bank), listOf(food, child), listOf(purchase),
            null, "SYMBOL", "EN", "food", DateRange(day, day))
        assertEquals(null, restored.uiState.value.categoryId)
        assertFalse(restored.uiState.value.rows.isEmpty())
    }

    @Test fun groupsSortByLocalDateAndCategoryAmountWithStableIds() {
        val other = child.copy(id = "other", name = child.name)
        val otherWallet = bank.copy(id = "other-wallet", includeInTotal = false)
        val earlier = purchase.copy(id = "earlier", transactionDate = time - 1)
        val latest = purchase.copy(id = "latest", transactionDate = time + 200, amount = 250)
        val sameNamed = purchase.copy(id = "same-name", categoryId = other.id, amount = 500)
        val transfer = purchase.copy(id = "transfer", type = LedgerType.TRANSFER,
            destinationWalletId = otherWallet.id, categoryId = null)
        val uncategorized = purchase.copy(id = "uncategorized", amount = 1, categoryId = null)
        val model = model()
        model.setSources(listOf(bank, otherWallet), listOf(food, child, other, incomeCategory),
            listOf(earlier, purchase, salary, transfer, sameNamed, latest, uncategorized),
            null, "CODE", "EN", null, DateRange(day.minusDays(1), day))

        val state = model.uiState.value
        assertEquals(listOf(day, day.minusDays(1)), state.days.map { it.date })
        assertEquals("latest", state.days.first().rows.first().id)
        assertEquals(BigInteger.valueOf(-351), state.days.first().net)
        assertEquals(listOf(other.id, child.id, null, incomeCategory.id, null),
            state.categoryGroups.map { it.key.categoryId })
        assertEquals(listOf("500", "450", "1", "500", "100"),
            state.categoryGroups.map { it.total.toString() })
        assertEquals(listOf("latest", "expense", "earlier"), state.categoryGroups[1].rows.map { it.id })
        assertEquals(LedgerType.TRANSFER, state.categoryGroups.last().key.type)
    }

    @Test fun combinesWalletRangeParentCategoryAndLocalizedSearch() {
        val excluded = bank.copy(id = "excluded", name = "Excluded", includeInTotal = false)
        val archived = bank.copy(id = "archive", name = "Archive", isArchived = true)
        val localized = child.copy(systemKey = "groceries")
        val rows = listOf(
            purchase,
            purchase.copy(id = "archive", sourceWalletId = archived.id),
            purchase.copy(id = "excluded", sourceWalletId = excluded.id),
            purchase.copy(id = "past", transactionDate = time - 1),
            salary
        )
        val model = model()
        model.setSources(listOf(bank, excluded, archived), listOf(food, localized, incomeCategory),
            rows, null, "SYMBOL", "VI", "food", DateRange(day, day), LedgerType.EXPENSE)
        model.setSearch("Tạp hóa")
        assertEquals(listOf("archive", "expense"), model.uiState.value.rows.map { it.id })
        model.setSearch("bank")
        assertEquals(listOf("expense"), model.uiState.value.rows.map { it.id })
        model.setSources(listOf(bank, excluded, archived), listOf(food, localized, incomeCategory),
            rows, excluded.id, "SYMBOL", "VI", "food", DateRange(day, day), LedgerType.EXPENSE)
        model.setSearch("Excluded")
        assertEquals(listOf("excluded"), model.uiState.value.rows.map { it.id })
    }

    private fun model(saved: SavedStateHandle = SavedStateHandle()) =
        TransactionsViewModel(saved, Dispatchers.Unconfined, CoroutineScope(Dispatchers.Unconfined))
}
