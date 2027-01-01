package com.lieumanh.fintracking.data.export

import com.lieumanh.fintracking.data.export.XlsxCell.Companion.amount
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.count
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.date
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.percent
import com.lieumanh.fintracking.data.export.XlsxCell.Companion.text
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.LedgerType
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId

internal class InsightsWorkbook(
    private val report: InsightReport,
    private val ledger: InsightLedger,
    private val zone: ZoneId,
    private val appVersion: String,
    private val generatedAt: Instant,
    private val vietnamese: Boolean
) {
    private val months = report.primaryMonths.map { "PRIMARY_MONTH_CONTEXT" to it } +
        report.history.map { "HISTORICAL" to it }

    fun write(output: OutputStream, checkCancelled: () -> Unit = {}) {
        XlsxWriter.write(output, listOf(
            sheet("Report Metadata", "Field", "Value") {
                field("Application version", appVersion)
                field("Analysis version", AnalysisRules.VERSION)
                field("Exported at", generatedAt.toString())
                field("Time zone", zone.id)
                field("Currency", AnalysisRules.CURRENCY)
                row(text("Primary start"), date(report.primary.range.start))
                row(text("Primary end inclusive"), date(report.primary.range.endInclusive))
                field("Review status (last primary month)", report.selected.status.name)
                field("Data entry (last primary month)", if (report.selected.confirmed) "USER_CONFIRMED" else "UNCONFIRMED")
                field("Calendar coverage (last primary month)", if (report.selected.monthToDate) "MONTH_TO_DATE" else "CLOSED")
                row(text("Classification coverage"), report.primary.spending.coverage?.let(::percent))
                field("Limitations", report.rules.definitions().getValue("Other ledger movements"))
                field("Scope", report.rules.definitions().getValue("Scope"))
            },
            transactions(), monthlySummary(), categories(), groups(), budgets(), behavior(), comparisons(),
            sheet("Monthly Review Notes", "Scope", "Month", "Review status", "Data entry confirmed", "Notes", "Exceptional expenses") {
                months.forEach { (scope, month) ->
                    row(text(scope), text(month.month.toString()), text(month.status.name), text(month.confirmed.toString()),
                        text(month.review?.notes), text(month.review?.exceptions))
                }
            },
            sheet("Analysis Rules", "Rule", "Definition") {
                report.rules.definitions().forEach { (key, value) -> field(key, value) }
            },
            sheet("AI Instructions", "Prompt") {
                insightPrompt(vietnamese).lines().forEach { row(text(it)) }
            }
        ) + orderSheets(), checkCancelled)
    }

    private fun orderSheets(): List<SheetSpec> = buildList {
        val period = report.primary
        val wallets = ledger.wallets.associate { it.id to it.name }
        if (period.transactions.any { it.combinedOrder != null }) {
            add(shopeeItemsSheet(period.transactions, ledger.categories.associateBy { it.id }, zone, wallets::get))
        }
        val summaries = listOfNotNull(period.shopee?.let { "PRIMARY" to it }) +
            months.mapNotNull { (_, month) -> month.summary.shopee?.let { month.month.toString() to it } }
        if (summaries.isNotEmpty()) add(shopeeSpendingSheet(summaries))
    }

    private fun transactions() = sheet(
        "Transactions", "ID", "Date and time", "Type", "Amount", "Currency", "From wallet", "To wallet",
        "Category", "Financial group", "Nature", "Recurrence", "Intent", "Notes", "Transfer reference",
        "Transaction Role", "Allocation Status"
    ) {
        val wallets = ledger.wallets.associate { it.id to it.name }
        val categories = ledger.categories.associate { it.id to it.name }
        report.primary.transactions.forEach { row ->
            val expense = row.expense?.classification
            fun classification(value: Enum<*>?) =
                text(if (row.type == LedgerType.EXPENSE) value?.name ?: "UNCLASSIFIED" else null)
            row(
                text(row.id), XlsxCell.timestamp(Instant.ofEpochMilli(row.transactionDate).atZone(zone).toLocalDateTime()),
                text(row.type), amount(row.amount), text(AnalysisRules.CURRENCY),
                text(wallets[row.sourceWalletId]), text(wallets[row.destinationWalletId]),
                text(row.expense?.categoryName ?: categories[row.categoryId]), text(row.expense?.groupName),
                classification(expense?.nature), classification(expense?.recurrence), classification(expense?.intent),
                text(row.note), text(row.id.takeIf { row.type == LedgerType.TRANSFER }),
                text(if (row.combinedOrder != null) "COMBINED_PARENT" else "REGULAR"),
                text(row.combinedOrder?.allocation(row.amount)?.status?.name)
            )
        }
    }

    private fun monthlySummary(): SheetSpec {
        val ratioNames = InsightHistory.ratios(report.primary).keys.toTypedArray()
        return sheet("Monthly Summary", "Scope", "Start", "End inclusive", "Income", "Expense", "Net cash flow",
            "Income after essentials", "Essential", "Discretionary", "Unclassified nature", "Fixed", "Variable",
            "Unclassified recurrence", "Planned", "Unplanned", "Impulsive", "Unclassified intent", "Budget compliance", *ratioNames) {
            fun summary(scope: String, value: FinancialSummary) {
                row(listOf(
                    text(scope), date(value.range.start), date(value.range.endInclusive), amount(value.totals.income),
                    amount(value.totals.expense), amount(value.totals.net), value.disposable?.let { amount(it) },
                    amount(value.essential), amount(value.discretionary), amount(value.unclassifiedNature),
                    amount(value.fixed), amount(value.variable), amount(value.spending.recurrence.getValue(ExpenseRecurrence.UNCLASSIFIED)),
                    amount(value.planned), amount(value.unplanned), amount(value.impulsive),
                    amount(value.spending.intent.getValue(PurchaseIntent.UNCLASSIFIED)), value.budgetCompliance?.let(::percent)
                ) + InsightHistory.ratios(value).values.map { it?.let(::percent) })
            }
            summary("PRIMARY", report.primary)
            months.forEach { (scope, month) -> summary(scope, month.summary) }
        }
    }

    private fun categories() = sheet("Category Breakdown", "Scope", "Start", "End inclusive", "Category ID", "Category",
        "Spend", "Count", "Average", "Previous comparable change", "Expense growth contribution") {
        fun slices(scope: String, summary: FinancialSummary) {
            val changes = if (scope == "PRIMARY") report.comparisons.firstOrNull()?.categories.orEmpty() else emptyList()
            summary.categories.forEach {
                val change = changes.firstOrNull { change -> change.id == it.id }
                row(text(scope), date(summary.range.start), date(summary.range.endInclusive), text(it.id), text(it.name),
                    amount(it.behavior.amount), count(it.behavior.count), amount(it.behavior.average),
                    change?.change?.absolute?.let { value -> amount(value) }, change?.contribution?.let(::percent))
            }
        }
        slices("PRIMARY", report.primary)
        months.forEach { (scope, month) -> slices(scope, month.summary) }
    }

    private fun groups() = sheet("Financial Groups", "Scope", "Start", "End inclusive", "Group ID", "Financial group",
        "Spend", "Need", "Want", "Unclassified nature", "Count", "Average", "Median", "Largest",
        "Transactions/day", "Impulsive count", "Impulsive amount", "Small spend", "Coverage", "Expense growth contribution") {
        fun slices(scope: String, summary: FinancialSummary) {
            val changes = if (scope == "PRIMARY") report.comparisons.firstOrNull()?.groups.orEmpty() else emptyList()
            summary.groups.forEach {
                val b = it.behavior
                row(text(scope), date(summary.range.start), date(summary.range.endInclusive), text(it.id),
                    text(it.name ?: "UNMAPPED"), amount(b.amount), amount(b.nature.getValue(SpendingNature.NEED)),
                    amount(b.nature.getValue(SpendingNature.WANT)), amount(b.nature.getValue(SpendingNature.UNCLASSIFIED)),
                    count(b.count), amount(b.average), amount(b.median), amount(b.largest), number(b.perDay),
                    count(b.impulsiveCount), amount(b.impulsiveAmount), amount(b.smallAmount), b.coverage?.let(::percent),
                    changes.firstOrNull { change -> change.id == it.id }?.contribution?.let(::percent))
            }
        }
        slices("PRIMARY", report.primary)
        months.forEach { (scope, month) -> slices(scope, month.summary) }
    }

    private fun budgets() = sheet("Budget Analysis", "Scope", "Month", "Status context", "Category ID", "Category",
        "Rule month", "Rule kind", "Budget", "Actual", "Remaining", "Exceeded", "Utilization", "Status") {
        months.forEach { (scope, month) ->
            val budgetIds = month.summary.budgets.mapTo(HashSet()) { it.rule.categoryId }
            val provisional = if (month.monthToDate || !month.confirmed) "PROVISIONAL" else "CONFIRMED"
            month.summary.budgets.forEach { b ->
                row(text(scope), text(month.month.toString()), text(provisional), text(b.rule.categoryId), text(b.rule.categoryName),
                    text(b.rule.month.toString()), text(b.rule.kind.name), amount(b.amount), amount(b.actual), amount(b.remaining),
                    amount(b.exceeded), b.utilization?.let(::percent), text(b.status.name))
            }
            month.summary.categories.filter { it.id !in budgetIds }.forEach {
                row(text(scope), text(month.month.toString()), text(provisional), text(it.id), text(it.name), null, null,
                    null, amount(it.behavior.amount), null, null, null, text(BudgetStatus.NOT_APPLICABLE.name))
            }
        }
    }

    private fun behavior() = sheet("Spending Behavior", "Scope", "Start", "End inclusive", "Category ID", "Category",
        "Count", "Spend", "Average", "Median", "Largest", "Active days", "Transactions per day", "Impulsive count",
        "Impulsive amount", "Small transactions", "Classification coverage") {
        fun slices(scope: String, summary: FinancialSummary) {
            (listOf(SpendingSlice(null, "ALL_EXPENSES", summary.spending)) + summary.categories).forEach {
                val b = it.behavior
                row(text(scope), date(summary.range.start), date(summary.range.endInclusive), text(it.id), text(it.name),
                    count(b.count), amount(b.amount), amount(b.average), amount(b.median), amount(b.largest), count(b.activeDays),
                    number(b.perDay), count(b.impulsiveCount), amount(b.impulsiveAmount), amount(b.smallAmount),
                    b.coverage?.let(::percent))
            }
        }
        slices("PRIMARY", report.primary)
        months.forEach { (scope, month) -> slices(scope, month.summary) }
    }

    private fun comparisons() = sheet("Historical Comparison", "Offset months", "Baseline periods", "Status", "Record",
        "Start", "End inclusive", "Category or group ID", "Name or metric", "Amount or change", "Relative or ratio change",
        "Growth contribution", "Frequency change") {
        report.comparisons.forEach { c ->
            val prefix = listOf(count(c.offset), count(c.periods), text(if (c.baselines.isEmpty()) "INSUFFICIENT" else "COMPARABLE"))
            if (c.baselines.isEmpty()) row(prefix)
            c.baselines.forEach {
                val start = date(it.range.start)
                val end = date(it.range.endInclusive)
                listOf("Income" to it.totals.income, "Expense" to it.totals.expense, "Net" to it.totals.net).forEach { (metric, value) ->
                    row(prefix + listOf(text("BASELINE"), start, end, null, text(metric), amount(value)))
                }
            }
            listOf("Income" to c.income, "Expense" to c.expenses, "Net" to c.net).forEach { (name, delta) ->
                if (delta != null) row(prefix + listOf(text("DELTA"), null, null, null, text(name),
                    amount(delta.absolute), delta.relative?.let(::percent)))
            }
            c.shopee?.let { delta ->
                row(prefix + listOf(text("SHOPEE"), null, null, null, text("Shopee"),
                    amount(delta.absolute), delta.relative?.let(::percent)))
            }
            c.shopeeSubcategories.forEach { (category, delta) ->
                row(prefix + listOf(text("SHOPEE_SUBCATEGORY"), null, null, text(category.id), text(category.name),
                    amount(delta.absolute), delta.relative?.let(::percent)))
            }
            c.ratioChanges.forEach { (name, delta) ->
                row(prefix + listOf(text("RATIO_POINT_DELTA"), null, null, null, text(name), null, percent(delta)))
            }
            for ((kind, slices) in listOf("CATEGORY" to c.categories, "GROUP" to c.groups)) {
                slices.forEach {
                    row(prefix + listOf(text(kind), null, null, text(it.id), text(it.name),
                        amount(it.change.absolute), it.change.relative?.let(::percent), it.contribution?.let(::percent),
                        number(it.perDayChange)))
                }
            }
        }
    }

    private fun sheet(name: String, vararg headers: String, rows: XlsxSheet.() -> Unit) =
        SheetSpec(name, headers.map { maxOf(it.length + 2, 22).coerceAtMost(36) }, 1) {
            row(headers.map { text(it, CellStyle.HEADER) })
            rows()
        }

    private fun XlsxSheet.field(key: String, value: String) = row(text(key), text(value))
    private fun number(value: java.math.BigDecimal?) =
        value?.let { XlsxCell(it.stripTrailingZeros().toPlainString(), CellStyle.DEFAULT, numeric = true) }
}
