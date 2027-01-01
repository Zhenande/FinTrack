package com.lieumanh.fintracking

import com.lieumanh.fintracking.domain.CategoryExpenseReport
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.TransactionHistory
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.CombinedOrder
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.domain.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CategoryExpenseReportTest {
    private val parent = Category("shop", "Shopee", LedgerType.EXPENSE, null, "bag",
        0xFFF15B39, 0, false, "shopee", 1, 1)
    private val kids = parent.copy(id = "kids", parentId = parent.id, systemKey = null)
    private val pets = kids.copy(id = "pets", isArchived = true)
    private val home = kids.copy(id = "home")
    private val categories = listOf(parent, kids, pets, home).associateBy { it.id }
    private val date = LocalDate.of(2026, 12, 31)
    private val range = DateRange(date, date)
    private val zone = ZoneOffset.UTC
    private val start = range.fromMillis(zone)

    @Test fun completeOrderReconcilesAndCountsMatchingPaymentsOnce() {
        val payment = expense("pay", parent.id, 600_000).copy(combinedOrder = CombinedOrder(listOf(
            item("one", kids.id, 200_000), item("two", kids.id, 100_000),
            item("three", pets.id, 200_000), item("four", home.id, 100_000)
        )))
        val report = calculate(listOf(payment))
        assertEquals(600_000.toBigInteger(), report.total)
        assertEquals(1, report.transactionCount)
        assertEquals(listOf("kids", "pets", "home"), report.slices.map { it.key })
        assertEquals(listOf("50.0", "33.3", "16.7"), report.slices.map { it.percentage.toPlainString() })
        assertEquals(report.total, report.slices.sumOf { it.amount })
        val selection = report.slices.first().selection(zone)
        assertEquals(listOf(payment), selection.days.single().rows)
        assertEquals((-300_000).toBigInteger(), selection.days.single().net)
        assertEquals(mapOf("pay" to 300_000.toBigInteger()), selection.amounts)
        assertEquals(1, report.slices.first().transactionCount)
        assertTrue(report.slices[1].category!!.isArchived)
    }

    @Test fun scopedRowsUseTheExistingWalletDateAndTypeRules() {
        val regular = expense("regular", kids.id, 200)
        val last = range.toExclusiveMillis(zone) - 1
        val partial = expense("partial", parent.id, 500).copy(
            transactionDate = last, combinedOrder = CombinedOrder(listOf(item("a", pets.id, 350)))
        )
        val posted = listOf(regular, partial, expense("direct", parent.id, 50))
        val excluded = listOf(
            regular.copy(id = "before", transactionDate = start - 1),
            regular.copy(id = "end", transactionDate = last + 1),
            regular.copy(id = "other-wallet", sourceWalletId = "other"),
            regular.copy(id = "income", type = LedgerType.INCOME),
            regular.copy(id = "transfer", type = LedgerType.TRANSFER),
            expense("wrong-parent", "another", 700)
        )
        val rows = TransactionHistory.filter(posted + excluded, "cash", emptySet(), range, zone,
            categories, emptyMap(), LedgerType.EXPENSE, parent.id, false, "", Category::name)
        val report = calculate(rows)
        assertEquals(FinanceMath.exactCategoryTotals(posted, LedgerType.EXPENSE,
            categories.mapValues { it.value.parentId }).getValue(parent.id), report.total)
        assertEquals(listOf("pets", "", "kids"), report.slices.map { it.key })
        assertEquals(200.toBigInteger(), report.slices[1].amount)
        assertEquals(2, report.slices[1].transactionCount)
        assertEquals(setOf("partial", "direct"), report.slices[1].selection(zone).amounts.keys)
    }

    @Test fun noMeaningfulBreakdownHidesZeroAndUncategorizedOnlySlices() {
        assertTrue(calculate(emptyList()).slices.isEmpty())
        assertTrue(calculate(listOf(expense("zero", kids.id, 0))).slices.isEmpty())
        assertTrue(calculate(listOf(expense("direct", parent.id, 50))).slices.isEmpty())
        assertEquals(listOf("kids"), calculate(listOf(expense("one", kids.id, 50))).slices.map { it.key })
    }

    @Test fun tieOrderUsesStableIdsAndLargeAmountsStayExact() {
        val rows = listOf(expense("pets", pets.id, Long.MAX_VALUE), expense("kids", kids.id, Long.MAX_VALUE))
        val report = calculate(rows)
        assertEquals(listOf("kids", "pets"), report.slices.map { it.key })
        assertEquals(Long.MAX_VALUE.toBigInteger() * 2.toBigInteger(), report.total)
        assertEquals(report.slices.map { it.key }, calculate(rows.reversed()).slices.map { it.key })
    }

    @Test fun unresolvedItemUsesUncategorizedAndIncomeDoesNotOffsetExpenses() {
        val payment = expense("pay", parent.id, 700).copy(combinedOrder = CombinedOrder(listOf(
            item("old", "missing", 200), item("valid", kids.id, 300)
        )))
        val report = calculate(listOf(payment, expense("refund", parent.id, 100).copy(type = LedgerType.INCOME)))
        assertEquals(700.toBigInteger(), report.total)
        assertEquals(400.toBigInteger(), report.slices.first { it.key.isEmpty() }.amount)
    }

    private fun calculate(rows: List<Transaction>) = CategoryExpenseReport.calculate(rows, parent.id, categories)

    private fun expense(id: String, category: String, amount: Long) =
        Transaction(id, LedgerType.EXPENSE, amount, "cash", null, category, "", start, start, start)

    private fun item(id: String, category: String, amount: Long) = ShopeeOrderItem(id, amount, category, "", "")
}
