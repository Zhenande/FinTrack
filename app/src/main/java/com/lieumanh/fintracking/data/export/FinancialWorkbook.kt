package com.lieumanh.fintracking.data.export

import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.amount
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.count
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.date
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.percent
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.text
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.time
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.timestamp
import com.lieumanh.fintracking.domain.ExcelReport
import com.lieumanh.fintracking.domain.ReportExportRequest
import com.lieumanh.fintracking.domain.ReportSection
import com.lieumanh.fintracking.domain.TrendInterval
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import java.io.OutputStream
import java.math.BigInteger
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

internal class FinancialWorkbook(
    private val request: ReportExportRequest,
    private val report: ExcelReport,
    private val label: (Int) -> String,
    private val categoryName: (Category) -> String,
    private val generatedAt: Instant,
    private val privacy: AiWorkbookPrivacy? = null
) {
    fun write(output: OutputStream, checkCancelled: () -> Unit = {}) {
        XlsxWriter.write(output, sheets(), checkCancelled)
    }

    private val hasOrders = report.transactions.any { it.combinedOrder != null }

    fun sheets(): List<SheetSpec> = buildList {
        ReportSection.entries.filter { it in request.sections }.forEach { section ->
            add(when (section) {
                ReportSection.SUMMARY -> summary()
                ReportSection.TRANSACTIONS -> transactions()
                ReportSection.CATEGORIES -> categories()
                ReportSection.WALLETS -> wallets()
                ReportSection.TIMELINE -> timeline()
                ReportSection.TRANSFERS -> transfers()
            })
        }
        if (hasOrders && ReportSection.TRANSACTIONS in request.sections) {
            add(shopeeItemsSheet(report.transactions, report.categoryById, request.zone, ::walletName, privacy))
        }
        if (privacy == null && (ReportSection.SUMMARY in request.sections || ReportSection.CATEGORIES in request.sections)) {
            report.shopee?.let { add(shopeeSpendingSheet(listOf(request.range.start.toString() to it))) }
        }
    }

    private fun summary() = SheetSpec(label(R.string.xlsx_summary), listOf(42, 34), 1) {
        row(text(label(R.string.xlsx_report), CellStyle.TITLE))
        row(text(label(R.string.xlsx_wallet_scope)), text(report.scope?.let { walletName(it.id) } ?: label(R.string.app_total_wallet)))
        row(text(label(R.string.xlsx_start)), date(request.range.start))
        row(text(label(R.string.xlsx_end)), date(request.range.endInclusive))
        row(text(label(R.string.xlsx_generated)), timestamp(generatedAt.atZone(request.zone).toLocalDateTime()))
        row(text(label(R.string.xlsx_timezone)), text(request.zone.id))
        row(text(label(R.string.xlsx_currency)), currency())
        row(text(label(R.string.xlsx_transfers_option)),
            text(label(if (ReportSection.TRANSFERS in request.sections) R.string.xlsx_yes else R.string.xlsx_no)))
        header(R.string.xlsx_metric, R.string.xlsx_value)
        row(text(label(R.string.app_period_income)), amount(report.totals.income, CellStyle.INCOME))
        row(text(label(R.string.app_period_expenses)), amount(report.totals.expense, CellStyle.EXPENSE))
        row(totalLabel(R.string.app_net_cash_flow), amount(report.totals.net, CellStyle.TOTAL_MONEY, "B10-B11"))
        row(text(label(R.string.xlsx_income_count)), count(report.incomeCount))
        row(text(label(R.string.xlsx_expense_count)), count(report.expenseCount))
        row(text(label(R.string.xlsx_transaction_count)), count(report.transactions.size))
        val days = ChronoUnit.DAYS.between(request.range.start, request.range.endInclusive) + 1
        row(text(label(R.string.xlsx_daily_average)), amount(average(report.totals.expense, days)))
        row(text(label(R.string.xlsx_expense_average)),
            amount(average(report.totals.expense, report.expenseCount.toLong())))
        if (report.transactions.isEmpty()) row(text(label(R.string.xlsx_empty)))
        if (privacy == null) report.shopee?.let {
            row(text(categoryName(it.category)), amount(it.total))
            row(text(label(R.string.shopee_unallocated)), amount(it.unallocated))
            row(text(label(R.string.shopee_payments)), count(it.payments))
            row(text(label(R.string.shopee_child_count)), count(it.childCount))
            row(text(label(R.string.shopee_pending)), count(it.pendingOrders))
        }
    }

    private fun transactions() = SheetSpec(
        label(R.string.app_transactions),
        listOf(40, 16, 17, 18, 26, 40, 26, 25, 40, 19, 23, 23, 23, 12, 58, 29, 29) +
            if (hasOrders) listOf(22, 24) else emptyList(),
        2
    ) {
        title(R.string.app_transactions)
        header(R.string.xlsx_transaction_id, R.string.xlsx_date, R.string.xlsx_time, R.string.app_type,
            R.string.app_category, R.string.xlsx_category_id, R.string.xlsx_parent_category,
            R.string.app_wallet_name, R.string.xlsx_wallet_id, R.string.app_wallet_type,
            R.string.xlsx_signed_amount, R.string.app_income, R.string.app_expense, R.string.xlsx_currency,
            R.string.xlsx_note, R.string.xlsx_created, R.string.xlsx_updated,
            extra = if (hasOrders) listOf("Transaction Role", "Allocation Status") else emptyList())
        report.transactions.forEach { transaction ->
            val category = report.categoryById[transaction.categoryId]
            val income = transaction.type == LedgerType.INCOME
            val walletId = if (income) transaction.destinationWalletId else transaction.sourceWalletId
            val wallet = report.walletById[walletId]
            val local = localTime(transaction.transactionDate)
            val order = transaction.combinedOrder
            val transactionId = if (order == null) transaction.id.takeIf { privacy?.includeIds != false }
                else orderExportId(transaction.id, privacy)
            row(listOf(
                text(transactionId), date(local.toLocalDate()), time(local.toLocalTime()),
                text(if (privacy != null) transaction.type else label(if (income) R.string.app_income else R.string.app_expense)),
                text(category?.let(categoryName) ?: label(R.string.app_uncategorized)),
                text(categoryId(transaction.categoryId)), text(report.categoryById[category?.parentId]?.let(categoryName)),
                text(walletId?.let(::walletName)), text(walletId.takeIf { privacy?.includeIds != false }),
                wallet?.let { text(walletType(it.type)) },
                if (income) amount(transaction.amount, CellStyle.INCOME) else amount(-transaction.amount, CellStyle.EXPENSE),
                amount(if (income) transaction.amount else 0, CellStyle.INCOME),
                amount(if (income) 0 else transaction.amount, CellStyle.EXPENSE),
                currency(), text(transaction.note.takeIf { privacy?.includeNotes != false }, CellStyle.NOTE),
                timestamp(localTime(transaction.createdAt)), timestamp(localTime(transaction.updatedAt))
            ) + if (hasOrders) listOf(
                text(if (order != null) "COMBINED_PARENT" else "REGULAR"),
                text(order?.allocation(transaction.amount)?.status?.name)
            ) else emptyList())
        }
        filter = "A2:" + (if (hasOrders) "S" else "Q") + rowNumber
        if (report.transactions.isEmpty()) row(text(label(R.string.xlsx_empty)))
        row(List(17) { column ->
            when (column) {
                0 -> totalLabel()
                10 -> totalAmount(report.totals.net)
                11 -> totalAmount(report.totals.income)
                12 -> totalAmount(report.totals.expense)
                13 -> currency()
                else -> null
            }
        })
    }

    private fun categories() = SheetSpec(
        label(R.string.xlsx_categories), listOf(32, 40, 20, 23, 23, 23, 29, 30), 2
    ) {
        title(R.string.xlsx_categories)
        header(R.string.app_category_name, R.string.xlsx_category_id, R.string.xlsx_category_type,
            R.string.xlsx_transaction_count, R.string.app_income, R.string.app_expense,
            R.string.xlsx_share_percent, R.string.xlsx_average)
        report.categories.forEach { entry ->
            val income = entry.type == LedgerType.INCOME
            val slice = entry.slice
            row(text(slice.category?.let(categoryName) ?: label(R.string.app_uncategorized)),
                text(categoryId(slice.category?.id)),
                text(if (privacy != null) entry.type else label(if (income) R.string.app_income else R.string.app_expense)),
                count(entry.count),
                amount(if (income) slice.amount else BigInteger.ZERO, CellStyle.INCOME),
                amount(if (income) BigInteger.ZERO else slice.amount, CellStyle.EXPENSE),
                percent(slice.fraction), amount(average(slice.amount, entry.count.toLong())))
        }
        if (report.categories.isEmpty()) row(text(label(R.string.xlsx_empty)))
        row(totalLabel(), null, null, count(report.transactions.size, total = true),
            totalAmount(report.totals.income), totalAmount(report.totals.expense))
    }

    private fun wallets() = SheetSpec(
        label(R.string.app_wallets), listOf(32, 40, 22, 12, 24, 24, 23, 23, 23), 3
    ) {
        title(R.string.app_wallets)
        row(text(label(R.string.xlsx_wallet_explanation)))
        header(R.string.app_wallet_name, R.string.xlsx_wallet_id, R.string.app_wallet_type, R.string.xlsx_currency,
            R.string.xlsx_income_count, R.string.xlsx_expense_count, R.string.app_income, R.string.app_expense,
            R.string.app_net_cash_flow)
        report.wallets.forEach { entry ->
            row(text(walletName(entry.wallet.id)), text(entry.wallet.id.takeIf { privacy?.includeIds != false }),
                text(walletType(entry.wallet.type)), currency(),
                count(entry.incomeCount), count(entry.expenseCount), amount(entry.totals.income, CellStyle.INCOME),
                amount(entry.totals.expense, CellStyle.EXPENSE), amount(entry.totals.net))
        }
        if (report.wallets.isEmpty()) row(text(label(R.string.xlsx_empty)))
        row(totalLabel(), null, null, currency(), count(report.incomeCount, total = true),
            count(report.expenseCount, total = true), totalAmount(report.totals.income),
            totalAmount(report.totals.expense), totalAmount(report.totals.net))
    }

    private fun timeline() = SheetSpec(
        label(R.string.xlsx_timeline), listOf(30, 31, 24, 24, 23, 23, 23, 31), 2
    ) {
        title(R.string.xlsx_timeline)
        header(R.string.xlsx_period_start, R.string.xlsx_period_end, R.string.xlsx_income_count,
            R.string.xlsx_expense_count, R.string.app_income, R.string.app_expense, R.string.app_net_cash_flow,
            R.string.xlsx_cumulative)
        val buckets = report.trend.buckets
        val reportEnd = request.range.endInclusive.plusDays(1).atStartOfDay()
        var cumulative = BigInteger.ZERO
        buckets.forEachIndexed { index, bucket ->
            val start = if (bucket.hour == null) maxOf(bucket.start, request.range.start).atStartOfDay()
                else bucket.start.atTime(bucket.hour, 0)
            val end = when (report.trend.interval) {
                TrendInterval.HOUR -> start.plusHours(1)
                TrendInterval.DAY -> start.plusDays(1)
                TrendInterval.MONTH -> buckets.getOrNull(index + 1)?.start?.atStartOfDay() ?: reportEnd
            }
            val hourly = report.trend.interval == TrendInterval.HOUR
            cumulative += bucket.totals.net
            row(if (hourly) timestamp(start) else date(start.toLocalDate()),
                if (hourly) timestamp(end) else date(end.toLocalDate()),
                count(bucket.incomeCount), count(bucket.expenseCount), amount(bucket.totals.income, CellStyle.INCOME),
                amount(bucket.totals.expense, CellStyle.EXPENSE), amount(bucket.totals.net), amount(cumulative))
        }
        row(totalLabel(), null, count(report.incomeCount, total = true), count(report.expenseCount, total = true),
            totalAmount(report.totals.income), totalAmount(report.totals.expense),
            totalAmount(report.totals.net), totalAmount(cumulative))
    }

    private fun transfers() = SheetSpec(
        label(R.string.xlsx_transfers),
        listOf(40, 16, 17, 28, 40, 28, 40, 23, 12, 58, 29, 29), 3
    ) {
        title(R.string.xlsx_transfers)
        row(text(label(R.string.xlsx_transfer_explanation)))
        header(R.string.xlsx_transfer_id, R.string.xlsx_date, R.string.xlsx_time, R.string.app_from_wallet,
            R.string.xlsx_source_id, R.string.app_to_wallet, R.string.xlsx_destination_id, R.string.app_amount,
            R.string.xlsx_currency, R.string.xlsx_note, R.string.xlsx_created, R.string.xlsx_updated)
        report.transfers.forEach { transfer ->
            val local = localTime(transfer.transactionDate)
            row(text(transfer.id), date(local.toLocalDate()), time(local.toLocalTime()),
                text(report.walletById[transfer.sourceWalletId]?.name), text(transfer.sourceWalletId),
                text(report.walletById[transfer.destinationWalletId]?.name), text(transfer.destinationWalletId),
                amount(transfer.amount), currency(), text(transfer.note, CellStyle.NOTE),
                timestamp(localTime(transfer.createdAt)), timestamp(localTime(transfer.updatedAt)))
        }
        filter = "A3:L$rowNumber"
        if (report.transfers.isEmpty()) row(text(label(R.string.xlsx_no_transfers)))
    }

    private fun XlsxSheet.title(id: Int) = row(text(label(id), CellStyle.TITLE))

    private fun XlsxSheet.header(vararg ids: Int, extra: List<String> = emptyList()) =
        row((ids.map(label) + extra).map { text(it, CellStyle.HEADER) })

    private fun localTime(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(request.zone).toLocalDateTime()

    private fun walletName(id: String): String? =
        if (privacy == null) report.walletById[id]?.name else privacy.walletName(id)

    private fun categoryId(id: String?): String? = id?.let { privacy?.categoryId(it) ?: it }

    private fun currency() = text("VND")

    private fun totalLabel(id: Int = R.string.xlsx_totals) = text(label(id), CellStyle.TOTAL_LABEL)

    private fun totalAmount(value: BigInteger) = amount(value, CellStyle.TOTAL_MONEY)

    private fun average(total: BigInteger, count: Long): BigInteger =
        if (count == 0L) BigInteger.ZERO
        else total.toBigDecimal().divide(count.toBigDecimal(), 0, RoundingMode.HALF_UP).toBigIntegerExact()

    private fun walletType(value: String): String = label(when (value) {
        "CASH" -> R.string.app_cash
        "BANK" -> R.string.app_bank_account
        "CREDIT" -> R.string.app_credit_card
        "EWALLET" -> R.string.app_e_wallet
        else -> R.string.app_other
    })
}
