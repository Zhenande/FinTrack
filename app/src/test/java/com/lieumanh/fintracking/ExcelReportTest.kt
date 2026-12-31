package com.lieumanh.fintracking

import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.domain.ReportSnapshot
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExcelReportTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val day = LocalDate.of(2026, 12, 31)
    private val request = ReportExportRequest(null, DateRange(day, day), CalendarPeriod.DAY, zone)
    private val start = request.range.fromMillis(zone)
    private val end = request.range.toExclusiveMillis(zone)
    private val cash = Wallet("cash", "Tiền mặt", "CASH", "", 0, 100_000, null, true, 0, true, 0, 0)
    private val card = cash.copy(id = "card", type = "CREDIT", initialBalance = 0)
    private val excluded = cash.copy(id = "excluded", includeInTotal = false)
    private val parent = Category("food", "Ăn uống", LedgerType.EXPENSE, null, "", 0, 0, true, null, 0, 0)
    private val child = parent.copy(id = "coffee", parentId = parent.id)
    private val transfer = row("repay", LedgerType.TRANSFER, 5_000, "cash", "card", null, start)
    private val ledger = ReportSnapshot(listOf(cash, card, excluded), listOf(parent, child), listOf(
        row("salary", LedgerType.INCOME, 100_000, null, "cash", null, start),
        row("coffee", LedgerType.EXPENSE, 20_000, "card", null, "coffee", end - 1),
        row("uncategorized", LedgerType.EXPENSE, 2_000, "cash", null, null, end - 2),
        row("outside", LedgerType.INCOME, 1, null, "cash", null, end),
        row("before", LedgerType.INCOME, 2, null, "cash", null, start - 1),
        row("excluded", LedgerType.EXPENSE, 120_000, "excluded", null, null, start),
        transfer, transfer,
        transfer.copy(id = "second-repayment")
    ))

    @Test
    fun aggregatesIncludedArchivesAndCreditSpendingAcrossLocalDateBoundaries() {
        val report = ExcelReport.calculate(request, ledger)
        assertEquals(listOf("coffee", "uncategorized", "salary"), report.transactions.map { it.id })
        assertEquals(100_000.toBigInteger(), report.totals.income)
        assertEquals(22_000.toBigInteger(), report.totals.expense)
        assertEquals(78_000.toBigInteger(), report.totals.net)
        assertEquals(1, report.incomeCount)
        assertEquals(2, report.expenseCount)
        assertEquals(listOf("food", null, null), report.categories.map { it.slice.category?.id })
        assertEquals(1, report.categories.first().count)
        assertEquals(20_000.toBigInteger(), report.wallets.first { it.wallet.id == "card" }.totals.expense)
        assertEquals(24, report.trend.buckets.size)
        assertEquals(2, report.trend.buckets.last().expenseCount)
        assertEquals(report.totals.net, report.trend.buckets.fold(0.toBigInteger()) { sum, b -> sum + b.totals.net })
        assertTrue(report.transfers.isEmpty())
    }

    @Test
    fun optionalTransfersAreUniqueAndPreserveAllFinancialTotals() {
        val normal = ExcelReport.calculate(request, ledger)
        val full = ExcelReport.calculate(request.copy(sections = request.sections + ReportSection.TRANSFERS), ledger)
        assertEquals(listOf("repay", "second-repayment"), full.transfers.map { it.id })
        assertEquals(normal, full.copy(transfers = emptyList()))
        val credit = ExcelReport.calculate(request.copy(walletId = "card", sections = ReportSection.entries.toSet()), ledger)
        assertEquals(full.transfers, credit.transfers)
        assertEquals(0.toBigInteger(), credit.totals.income)
        assertEquals(20_000.toBigInteger(), credit.totals.expense)
        val excludedWallet = ExcelReport.calculate(request.copy(walletId = "excluded"), ledger)
        assertEquals(120_000.toBigInteger(), excludedWallet.totals.expense)
    }

    @Test
    fun emptyRangesRetainZeroBucketsAndTotals() {
        val empty = ExcelReport.calculate(request, ledger.copy(transactions = emptyList()))
        assertEquals(0.toBigInteger(), empty.totals.net)
        assertTrue(empty.categories.isEmpty())
        assertEquals(24, empty.trend.buckets.count { it.totals.net.signum() == 0 })
    }

    private fun row(id: String, type: String, amount: Long, source: String?, destination: String?,
                    category: String?, time: Long) =
        Transaction(id, type, amount, source, destination, category, "", time, time, time)
}
