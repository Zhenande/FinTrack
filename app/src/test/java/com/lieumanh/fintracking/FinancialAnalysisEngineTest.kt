package com.lieumanh.fintracking

import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.data.export.InsightsWorkbook
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.YearMonth
import java.util.zip.ZipInputStream
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import java.math.BigInteger
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinancialAnalysisEngineTest {
    private val date = LocalDate.of(2026, 12, 8)
    private val zone = ZoneOffset.UTC
    private val range = DateRange(date.withDayOfMonth(1), date.withDayOfMonth(31))

    @Test
    fun cardRepaymentAndSavingsTransfersAreExcludedAndLegacyExpensesStayUnclassified() {
        val time = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val ledger = listOf(
            Transaction("purchase", LedgerType.EXPENSE, 160_000, "card", null, "food", "", time, time, time),
            Transaction("repayment", LedgerType.TRANSFER, 160_000, "bank", "card", null, "", time, time, time),
            Transaction("savings", LedgerType.TRANSFER, 500_000, "bank", "savings", null, "", time, time, time)
        )
        val result = FinancialAnalysisEngine.summarize(range, zone, ledger)
        assertEquals(BigInteger.valueOf(160_000), result.totals.expense)
        assertEquals(BigInteger.valueOf(160_000), result.unclassifiedNature)
        assertEquals(BigInteger.ZERO, result.impulsive)
        assertNull(result.surplusRate)
        assertNull(result.actualSavingsRate)
        assertEquals(result, FinancialAnalysisEngine.summarize(range, zone, ledger.reversed()))
    }

    @Test
    fun budgetStatusUsesExactAmountsBeforeDisplayRounding() {
        val rules = AnalysisRules()
        assertEquals(BudgetStatus.GOOD, rules.budgetStatus(BigInteger.valueOf(900), 1_000))
        assertEquals(BudgetStatus.WATCH, rules.budgetStatus(BigInteger.valueOf(901), 1_000))
        assertEquals(BudgetStatus.WATCH, rules.budgetStatus(BigInteger.valueOf(1_000), 1_000))
        assertEquals(BudgetStatus.EXCEEDED, rules.budgetStatus(BigInteger.valueOf(1_001), 1_000))
        assertEquals(BudgetStatus.NOT_APPLICABLE, rules.budgetStatus(BigInteger.ZERO, null))
    }

    @Test
    fun behaviorDimensionsRemainIndependentAndAmountsStayExact() {
        val entries = listOf(
            expense("a", range.start, 9, SpendingNature.NEED, ExpenseRecurrence.VARIABLE, PurchaseIntent.UNPLANNED),
            expense("b", range.start.plusDays(2), 10, SpendingNature.WANT, ExpenseRecurrence.FIXED, PurchaseIntent.PLANNED),
            expense("c", date, 40, SpendingNature.WANT, ExpenseRecurrence.UNCLASSIFIED, PurchaseIntent.IMPULSIVE),
            expense("d", date, 41)
        )
        val summary = FinancialAnalysisEngine.summarize(range, zone, entries, rules = AnalysisRules(smallThreshold = 10))
        assertEquals(100.toBigInteger(), summary.totals.expense)
        assertEquals(9.toBigInteger(), summary.essential)
        assertEquals(50.toBigInteger(), summary.discretionary)
        assertEquals(9.toBigInteger(), summary.unplanned)
        assertEquals(10.toBigInteger(), summary.planned)
        assertEquals(40.toBigInteger(), summary.impulsive)
        assertEquals(41.toBigInteger(), summary.unclassifiedNature)
        assertEquals(25.toBigInteger(), summary.spending.median)
        assertEquals(19.toBigInteger(), summary.spending.smallAmount)
        assertEquals(1, summary.spending.impulsiveCount)
        assertEquals("0.1900000000", summary.spending.coverage.toString())
        assertNull(summary.disposable)
        assertEquals(summary.totals.expense, summary.groups.single().behavior.amount)
    }

    @Test
    fun recurringBudgetPreservesPriorAmountsAndSupportsAnExplicitMonthOverride() {
        val jan = YearMonth.of(2026, 1)
        val recurring = BudgetRule("food", "Dining", jan, BudgetRuleKind.RECURRING, 500)
        val override = recurring.copy(month = jan.plusMonths(1), kind = BudgetRuleKind.MONTH_ONLY, amount = 220)
        val revision = recurring.copy(month = jan.plusMonths(3), amount = 600)
        val stop = recurring.copy(month = jan.plusMonths(4), amount = null)
        val rules = listOf(recurring, override, revision, stop)
        assertEquals(500L, effectiveBudgets(rules, jan).single().amount)
        assertEquals(220L, effectiveBudgets(rules, jan.plusMonths(1)).single().amount)
        assertEquals(500L, effectiveBudgets(rules, jan.plusMonths(2)).single().amount)
        assertEquals(600L, effectiveBudgets(rules, jan.plusMonths(3)).single().amount)
        assertEquals(emptyList<BudgetRule>(), effectiveBudgets(rules, jan.plusMonths(4)))
    }

    @Test
    fun monthlyComparisonUsesConfirmedMonthsAndMatchesElapsedDays() {
        val today = LocalDate.of(2026, 12, 8)
        val november = YearMonth.of(2026, 11)
        val december = YearMonth.from(today)
        val ledger = InsightLedger(listOf(
            expense("current", today, 120),
            expense("prior", november.atDay(8), 100),
            expense("afterCutoff", november.atDay(9), 500)
        ), emptyList(), emptyList())
        val previous = InsightHistory.month(november, today, zone, ledger)
        val withReview = ledger.copy(settings = InsightSettings(reviews = listOf(
            MonthlyReview(november, "Family event", "", previous.signature)
        )))
        val report = InsightHistory.report(DateRange(december.atDay(1), today), today, zone, withReview)
        assertEquals(true, report.selected.monthToDate)
        assertEquals(false, report.selected.confirmed)
        assertEquals(20.toBigInteger(), report.comparisons[0].expenses?.absolute)
        assertEquals(november.atDay(8), report.comparisons[0].baselines.single().range.endInclusive)
        assertNull(report.comparisons[1].expenses)
        assertNull(report.comparisons[2].expenses)
        assertNull(report.comparisons[3].expenses)

        val revised = withReview.copy(transactions = withReview.transactions.dropLast(1))
        val invalidated = InsightHistory.month(november, today, zone, revised)
        assertEquals(ReviewStatus.NEEDS_REVIEW, invalidated.status)
        assertEquals(false, invalidated.confirmed)
        assertNull(InsightHistory.report(DateRange(december.atDay(1), today), today, zone, revised).comparisons[0].expenses)
    }

    @Test
    fun customRangeHistoryStaysOutsideThePrimaryMonths() {
        val primary = DateRange(LocalDate.of(2026, 10, 15), LocalDate.of(2026, 12, 5))
        val ledger = InsightLedger(emptyList(), emptyList(), emptyList())
        val report = InsightHistory.report(primary, LocalDate.of(2027, 1, 1), zone, ledger)
        assertEquals(primary, report.primary.range)
        assertEquals(listOf("2026-10", "2026-11", "2026-12"), report.primaryMonths.map { it.month.toString() })
        assertEquals("2026-09", report.history.first().month.toString())
        assertEquals(emptyList<HistoricalComparison>(), report.comparisons)
    }

    @Test
    fun workbookUsesEngineTotalsAndContainsEveryRequestedSheet() {
        val ledger = InsightLedger(listOf(expense("expense", date, 123_456, SpendingNature.NEED)),
            emptyList(), emptyList())
        val today = LocalDate.of(2027, 1, 1)
        val report = InsightHistory.report(range, today, zone, ledger)
        val output = ByteArrayOutputStream()
        InsightsWorkbook(report, ledger, zone, "test", Instant.EPOCH, false).write(output)
        val parts = ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            buildMap {
                while (true) {
                    val entry = zip.nextEntry ?: break
                    put(entry.name, zip.readBytes().decodeToString())
                }
            }
        }
        val book = parts.getValue("xl/workbook.xml")
        listOf("Report Metadata", "Transactions", "Monthly Summary", "Category Breakdown", "Financial Groups",
            "Budget Analysis", "Spending Behavior", "Historical Comparison", "Monthly Review Notes",
            "Analysis Rules", "AI Instructions").forEach { org.junit.Assert.assertTrue(book.contains(it)) }
        val summary = parts.getValue("xl/worksheets/sheet3.xml")
        val expected = report.primary.totals.expense.toString()
        org.junit.Assert.assertTrue(summary.contains("<v>" + expected + "</v>"))
        org.junit.Assert.assertTrue(summary.contains("<v>-" + expected + "</v>"))
        org.junit.Assert.assertFalse(summary.contains("<f>"))
        org.junit.Assert.assertTrue(parts.getValue("xl/worksheets/sheet1.xml").contains(AnalysisRules.VERSION))
        org.junit.Assert.assertTrue(parts.getValue("xl/worksheets/sheet11.xml").contains("12. Data Quality"))
    }

    private fun expense(
        id: String, day: LocalDate, amount: Long,
        nature: SpendingNature? = null,
        recurrence: ExpenseRecurrence = ExpenseRecurrence.UNCLASSIFIED,
        intent: PurchaseIntent = PurchaseIntent.UNCLASSIFIED
    ): Transaction {
        val time = day.atStartOfDay(zone).toInstant().toEpochMilli()
        return Transaction(id, LedgerType.EXPENSE, amount, "card", null, "food", "", time, time, time,
            ExpenseSnapshot("food", "Dining", "lifestyle", "Lifestyle", ExpenseClassification(nature, recurrence, intent)))
    }
}
