package com.lieumanh.fintracking

import androidx.lifecycle.SavedStateHandle
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.DateRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.lieumanh.fintracking.domain.CalendarPeriod
import java.math.BigDecimal
import java.math.BigInteger
import com.lieumanh.fintracking.ui.reports.ReportsViewModel
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportsViewModelTest {
    @Test fun transferIsExcludedAndChildExpenseIsGroupedUnderParent() {
        val day = LocalDate.of(2026, 12, 29)
        val time = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val bank = Wallet("bank", "Bank", "BANK", "bank", 0, 1_000, null,
            true, 0, false, 1, 1)
        val card = bank.copy(id = "card", name = "Card", type = "CREDIT")
        val food = Category("food", "Food", LedgerType.EXPENSE, null, "cart",
            0, 0, false, null, 1, 1)
        val groceries = food.copy(id = "groceries", parentId = "food")
        val salary = food.copy(id = "salary", type = LedgerType.INCOME)
        val rows = listOf(
            Transaction("expense", LedgerType.EXPENSE, 200, "card", null, "groceries",
                "", time, 1, 1),
            Transaction("income", LedgerType.INCOME, 500, null, "bank", "salary",
                "", time, 1, 1),
            Transaction("repayment", LedgerType.TRANSFER, 200, "bank", "card", null,
                "", time, 1, 1)
        )
        val model = model()
        model.setSources(listOf(bank, card), listOf(food, groceries, salary), rows, null, "SYMBOL")
        model.setRange(DateRange(day, day))

        assertEquals(BigInteger.valueOf(500), model.uiState.value.totals.income)
        assertEquals(BigInteger.valueOf(200), model.uiState.value.totals.expense)
        assertEquals(listOf("food"), model.uiState.value.breakdown.map { it.category?.id })
        assertEquals(BigInteger.valueOf(200), model.uiState.value.trend.buckets.first().totals.expense)
        assertEquals(2_300L, model.uiState.value.currentBalance)
        model.setBreakdownType(LedgerType.INCOME)
        assertEquals(listOf("salary"), model.uiState.value.breakdown.map { it.category?.id })
        model.setSources(listOf(bank, card), listOf(food, groceries, salary), rows, card.id, "SYMBOL")
        assertEquals(1_000L, model.uiState.value.currentBalance)
        assertEquals(BigInteger.valueOf(0), model.uiState.value.totals.income)
        assertEquals(BigInteger.valueOf(200), model.uiState.value.totals.expense)
        assertEquals(BigInteger.valueOf(0), model.uiState.value.trend.buckets.first().totals.income)
    }

    @Test fun exactChartFractionsEmptyBucketsAndPeriodRestoration() {
        val date = LocalDate.of(2024, 2, 29)
        val saved = SavedStateHandle()
        val wallet = Wallet("bank", "Bank", "BANK", "bank", 0, 1_000, null, true, 0, false, 1, 1)
        val food = Category("food", "Food", LedgerType.EXPENSE, null, "cart", 0, 0, false, null, 1, 1)
        val misc = food.copy(id = "misc")
        val time = date.atTime(13, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val rows = listOf(
            Transaction("small", LedgerType.EXPENSE, 1, wallet.id, null, food.id, "", time, 1, 1),
            Transaction("large", LedgerType.EXPENSE, 3, wallet.id, null, misc.id, "", time, 1, 1),
            Transaction("next", LedgerType.EXPENSE, 5, wallet.id, null, food.id, "",
                DateRange(date, date).toExclusiveMillis(), 1, 1)
        )
        val model = model(saved)
        model.setSources(listOf(wallet), listOf(food, misc), rows, wallet.id, "CODE")
        assertEquals(CalendarPeriod.MONTH, model.uiState.value.period)
        model.setRange(DateRange(date, date))
        assertEquals(listOf("misc", "food"), model.uiState.value.breakdown.map { it.category?.id })
        assertEquals(0, BigDecimal("0.75").compareTo(model.uiState.value.breakdown.first().fraction))
        assertEquals(991L, model.uiState.value.currentBalance)
        assertEquals(24, model.uiState.value.trend.buckets.size)
        assertEquals(BigInteger.valueOf(4), model.uiState.value.trend.buckets[13].totals.expense)
        assertEquals(BigInteger.valueOf(0), model.uiState.value.trend.buckets[12].totals.expense)
        val restored = model(saved)
        restored.setSources(listOf(wallet), listOf(food, misc), emptyList(), wallet.id, "CODE")
        assertEquals(DateRange(date, date), restored.uiState.value.range)
        assertEquals(CalendarPeriod.CUSTOM, restored.uiState.value.period)
        assertEquals(BigInteger.valueOf(0), restored.uiState.value.trend.maximum)
        assertEquals(emptyList<Any>(), restored.uiState.value.breakdown)
    }

    @Test fun reportTotalsStayExactWhenPeriodFlowsExceedLong() {
        val date = LocalDate.of(2026, 12, 29)
        val time = DateRange(date, date).fromMillis()
        val category = Category("food", "Food", LedgerType.EXPENSE, null, "cart", 0, 0, false, null, 1, 1)
        val first = Transaction("first", LedgerType.EXPENSE, Long.MAX_VALUE, "bank", null, category.id, "", time, 1, 1)
        val range = DateRange(date, date)
        val data = com.lieumanh.fintracking.domain.ReportData.calculate(
            listOf(first, first.copy(id = "second")), listOf(category), range, CalendarPeriod.DAY,
            ZoneId.systemDefault()
        )
        val total = BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO)
        assertEquals(total, data.totals.expense)
        assertEquals(total, data.expenses.single().amount)
        assertEquals(total, data.trend.maximum)
    }

    private fun model(saved: SavedStateHandle = SavedStateHandle()) =
        ReportsViewModel(saved, Dispatchers.Unconfined, CoroutineScope(Dispatchers.Unconfined))
}
