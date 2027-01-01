package com.lieumanh.fintracking

import com.lieumanh.fintracking.data.export.FinancialWorkbook
import com.lieumanh.fintracking.domain.*
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
import org.junit.Assert.*
import org.junit.Test

class ShopeeCombinedOrderTest {
    private val range = CalendarPeriod.MONTH.containing(LocalDate.of(2026, 12, 15))
    private val time = range.fromMillis(ZoneOffset.UTC)
    private val card = Wallet("card", "Card", "CREDIT", "card", 0, 0, 1_000_000, true, 0, false, time, time)
    private val shopee = Category("shop", "Renamed store", LedgerType.EXPENSE, null, "bag", 0, 0,
        false, SHOPEE_CATEGORY_KEY, time, time)
    private val children = listOf("Children", "Pets", "Electronics").mapIndexed { index, name ->
        shopee.copy(id = "sub" + index, name = name, parentId = shopee.id, sortOrder = index, systemKey = null)
    }
    private val categories = listOf(shopee) + children
    private val items = listOf(
        ShopeeOrderItem("diapers", 350_000, "sub0", "Baby diapers", "Bulk pack",
            "SPX-42", ExpenseSnapshot("sub0", "Children", classification = ExpenseClassification(SpendingNature.NEED))),
        ShopeeOrderItem("food", 200_000, "sub1", "Aquarium food", "Weekend", "SPX-42"),
        ShopeeOrderItem("accessory", 150_000, "sub2", "Phone accessories", "")
    )
    private val payment = Transaction("payment", LedgerType.EXPENSE, 700_000, card.id, null, shopee.id,
        "December order", time, time, time, combinedOrder = CombinedOrder(items))

    @Test fun postsExactlySevenHundredThousandToWalletCreditDebtAndMonthlyExpenses() {
        assertEquals(-700_000L, FinanceMath.balance(card, listOf(payment)))
        assertEquals(700_000L, -FinanceMath.effect(card.id, payment))
        assertEquals(700_000L, FinanceMath.totals(listOf(payment)).expense)
        val data = ReportData.calculate(listOf(payment), categories, range, CalendarPeriod.MONTH, ZoneOffset.UTC)
        assertEquals(700_000.toBigInteger(), data.totals.expense)
        assertEquals(700_000.toBigInteger(), data.expenses.single().amount)
        val spending = requireNotNull(data.shopee)
        assertEquals(1, spending.payments)
        assertEquals(1, spending.combinedPayments)
        assertEquals(3, spending.childCount)
        assertEquals(0.toBigInteger(), spending.unallocated)
        assertEquals(listOf(350_000, 200_000, 150_000).map { it.toBigInteger() },
            spending.subcategories.map { it.amount })
        assertEquals(1, data.trend.buckets.sumOf { it.expenseCount })
    }

    @Test fun allocationsAreExactAndPartialAndRegularPaymentsReconcile() {
        assertTrue(shopee.supportsCombinedOrders)
        assertFalse(shopee.copy(name = "Shopee", systemKey = null).supportsCombinedOrders)
        assertFalse(shopee.copy(type = LedgerType.INCOME).supportsCombinedOrders)
        assertEquals(AllocationStatus.PENDING, CombinedOrder().allocation(700_000).status)
        assertEquals(AllocationStatus.COMPLETE, CombinedOrder(items).allocation(700_000).status)
        assertEquals(AllocationStatus.INVALID, CombinedOrder(items).allocation(699_999).status)
        assertEquals(AllocationStatus.INVALID, CombinedOrder(items.map { it.copy(amount = Long.MAX_VALUE) })
            .allocation(Long.MAX_VALUE).status)
        val partial = payment.copy(combinedOrder = CombinedOrder(items.take(2)))
        assertEquals(AllocationStatus.PARTIAL, partial.combinedOrder!!.allocation(partial.amount).status)
        val regular = payment.copy(id = "ordinary", amount = 10_000, combinedOrder = null)
        val result = requireNotNull(summarizeShopee(listOf(partial, regular), categories))
        assertEquals(710_000.toBigInteger(), result.total)
        assertEquals(160_000.toBigInteger(), result.unallocated)
        assertEquals(1, result.pendingOrders)
        assertEquals(result.total, result.unallocated + result.subcategories.sumOf { it.amount })
    }

    @Test fun budgetConsumptionAndClassificationUseTheirRespectiveAmounts() {
        val month = YearMonth.from(range.start)
        val rules = listOf(
            BudgetRule(shopee.id, shopee.name, month, BudgetRuleKind.RECURRING, 800_000),
            BudgetRule("sub0", "Children", month, BudgetRuleKind.RECURRING, 300_000)
        )
        val summary = FinancialAnalysisEngine.summarize(range, ZoneOffset.UTC, listOf(payment), rules,
            categoryDefinitions = categories)
        assertEquals(700_000.toBigInteger(), summary.budgets.first { it.rule.categoryId == "shop" }.actual)
        assertEquals(350_000.toBigInteger(), summary.budgets.first { it.rule.categoryId == "sub0" }.actual)
        assertEquals(350_000.toBigInteger(), summary.essential)
        assertEquals(350_000.toBigInteger(), summary.unclassifiedNature)
        assertEquals(1, summary.spending.count)
    }

    @Test fun childSearchFindsOnePaymentAndRespectsDateWalletAndSubcategoryFilters() {
        fun matches(query: String, wallet: String = card.id, category: String? = null, scope: DateRange = range) =
            TransactionHistory.filter(listOf(payment), wallet, setOf(card.id), scope, ZoneOffset.UTC,
                categories.associateBy { it.id }, mapOf(card.id to card), "ALL", category, false, query) { it.name }
        listOf("December order", "Aquarium", "Bulk pack", "SPX-42", "Children").forEach {
            assertEquals(listOf(payment), matches(it))
        }
        assertEquals(listOf(payment), matches("Aquarium", category = "sub1"))
        assertTrue(matches("Aquarium", wallet = "elsewhere").isEmpty())
        assertTrue(matches("Aquarium", scope = CalendarPeriod.MONTH.shift(range, -1)).isEmpty())
    }

    @Test fun exportLinksItemsAndKeepsWalletPostingZeroInChildRows() {
        val request = ReportExportRequest(card.id, range, CalendarPeriod.MONTH, ZoneOffset.UTC)
        val report = ExcelReport.calculate(request, ReportSnapshot(listOf(card), categories, listOf(payment)))
        val workbook = ByteArrayOutputStream()
        FinancialWorkbook(request, report, { "Field " + it }, Category::name, Instant.ofEpochMilli(time)).write(workbook)
        val zip = ZipInputStream(ByteArrayInputStream(workbook.toByteArray()))
        val files = zip.use {
            generateSequence { it.nextEntry }.associate { entry -> entry.name to it.readBytes().decodeToString() }
        }
        val childSheet = files.values.single { it.contains("Wallet posting VND") }
        assertTrue(childSheet.contains("COMBINED_CHILD"))
        assertTrue(childSheet.contains("SPX-42"))
        assertTrue(childSheet.contains("Parent Transaction ID"))
        assertTrue(childSheet.contains("payment"))
        assertTrue(Regex("<c r=\"I[234]\"[^>]*><v>0</v>").findAll(childSheet).count() == 3)
        assertEquals(700_000.toBigInteger(), report.totals.expense)
    }
}
