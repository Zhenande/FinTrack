package com.lieumanh.fintracking.domain.insights

import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.model.Category
import java.math.BigDecimal
import java.math.BigInteger
import java.security.MessageDigest
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class InsightMonth(
    val month: YearMonth,
    val summary: FinancialSummary,
    val monthToDate: Boolean,
    val review: MonthlyReview?,
    val status: ReviewStatus,
    val signature: String
) {
    val confirmed get() = review?.confirmation == signature
}

internal data class AmountChange(val absolute: BigInteger, val relative: BigDecimal?)

internal data class SliceChange(
    val id: String?,
    val name: String?,
    val change: AmountChange,
    val contribution: BigDecimal?,
    val perDayChange: BigDecimal
)

internal data class HistoricalComparison(
    val offset: Int,
    val periods: Int,
    val baselines: List<FinancialSummary>,
    val income: AmountChange?,
    val expenses: AmountChange?,
    val net: AmountChange?,
    val ratioChanges: Map<String, BigDecimal>,
    val categories: List<SliceChange>,
    val groups: List<SliceChange>,
    val shopee: AmountChange? = null,
    val shopeeSubcategories: List<Pair<Category, AmountChange>> = emptyList()
)

internal data class InsightReport(
    val rules: AnalysisRules,
    val primary: FinancialSummary,
    val selected: InsightMonth,
    val primaryMonths: List<InsightMonth>,
    val history: List<InsightMonth>,
    val comparisons: List<HistoricalComparison>
)

internal object InsightHistory {
    fun report(
        range: DateRange, today: LocalDate, zone: ZoneId, ledger: InsightLedger, includeHistory: Boolean = true
    ): InsightReport {
        val end = minOf(range.endInclusive, today)
        require(range.start <= end)
        val primaryRange = DateRange(range.start, end)
        val firstMonth = YearMonth.from(range.start)
        val endMonth = YearMonth.from(end)
        val count = ChronoUnit.MONTHS.between(firstMonth, endMonth)
        val rules = AnalysisRules(smallThreshold = ledger.settings.smallThreshold)
        val monthly = (0L..count).map { month(firstMonth.plusMonths(it), today, zone, ledger, rules) }
        val selected = monthly.last()
        val history = if (includeHistory) (1L..12L).map { month(firstMonth.minusMonths(it), today, zone, ledger, rules) }
            else emptyList()
        val period = if (selected.summary.range == primaryRange) selected.summary
            else FinancialAnalysisEngine.summarize(primaryRange, zone, ledger.transactions, rules = rules, categoryDefinitions = ledger.categories)
        val comparisons = if (monthly.size == 1 && selected.summary.range == primaryRange && includeHistory) {
            listOf(1 to 1, 1 to 3, 1 to 6, 12 to 1).map { (offset, periods) ->
                compare(selected, offset, periods, history, zone, rules, ledger.categories)
            }
        } else emptyList()
        return InsightReport(rules, period, selected, monthly, history, comparisons)
    }

    fun month(
        month: YearMonth, today: LocalDate, zone: ZoneId, ledger: InsightLedger,
        rules: AnalysisRules = AnalysisRules(smallThreshold = ledger.settings.smallThreshold)
    ): InsightMonth {
        val toDate = month == YearMonth.from(today)
        val range = DateRange(month.atDay(1), minOf(month.atEndOfMonth(), today))
        val budgets = effectiveBudgets(ledger.settings.budgets, month)
        val summary = FinancialAnalysisEngine.summarize(range, zone, ledger.transactions, budgets, rules, ledger.categories)
        val signature = reviewSignature(summary, zone, rules)
        val review = ledger.settings.reviews.firstOrNull { it.month == month }
        val status = when {
            review == null -> ReviewStatus.NOT_REVIEWED
            review.confirmation == null -> ReviewStatus.IN_PROGRESS
            review.confirmation != signature -> ReviewStatus.NEEDS_REVIEW
            toDate -> ReviewStatus.IN_PROGRESS
            else -> ReviewStatus.COMPLETED
        }
        return InsightMonth(month, summary, toDate, review, status, signature)
    }

    private fun compare(
        selected: InsightMonth, offset: Int, periods: Int, history: List<InsightMonth>,
        zone: ZoneId, rules: AnalysisRules, categories: List<Category>
    ): HistoricalComparison {
        val candidates = history.drop(offset - 1).take(periods)
        val day = selected.summary.range.endInclusive.dayOfMonth
        val available = candidates.size == periods && candidates.all {
            it.confirmed && (!selected.monthToDate || it.month.lengthOfMonth() >= day)
        } && (selected.monthToDate || selected.confirmed)
        val baselines = if (available) candidates.map {
            if (!selected.monthToDate) it.summary else FinancialAnalysisEngine.summarize(
                DateRange(it.month.atDay(1), it.month.atDay(day)), zone, it.summary.transactions,
                it.summary.budgets.map(BudgetResult::rule), rules, categories
            )
        } else emptyList()
        val current = selected.summary
        if (baselines.isEmpty()) return HistoricalComparison(
            offset, periods, baselines, null, null, null, emptyMap(), emptyList(), emptyList()
        )
        val baselineExpenses = baselines.map { it.totals.expense }
        val expenseChange = change(current.totals.expense, baselineExpenses)
        val overallChange = scaledChange(current.totals.expense, baselineExpenses)
        val ratios = ratios(current).mapNotNull { (key, currentRatio) ->
            val entries = baselines.map { ratios(it)[key] }
            if (currentRatio == null || entries.any { it == null }) null
            else key to (currentRatio - decimalMean(entries.filterNotNull()))
        }.toMap()
        val currentShopee = current.shopee
        val baselineShopee = baselines.map { it.shopee }
        val allBuckets = currentShopee?.subcategories.orEmpty() + baselineShopee.flatMap { it?.subcategories.orEmpty() }
        val shopeeChange = if (currentShopee != null || baselineShopee.any { it != null }) {
            change(currentShopee?.total ?: BigInteger.ZERO, baselineShopee.map { it?.total ?: BigInteger.ZERO })
        } else null
        val subcategoryChanges = allBuckets.distinctBy { it.category.id }.map { bucket ->
            val id = bucket.category.id
            val currentAmount = currentShopee?.subcategories?.firstOrNull { it.category.id == id }?.amount
            val pastAmounts = baselineShopee.map { past ->
                past?.subcategories?.firstOrNull { it.category.id == id }?.amount ?: BigInteger.ZERO
            }
            bucket.category to change(currentAmount ?: BigInteger.ZERO, pastAmounts)
        }
        return HistoricalComparison(
            offset, periods, baselines,
            change(current.totals.income, baselines.map { it.totals.income }),
            expenseChange, change(current.totals.net, baselines.map { it.totals.net }), ratios,
            sliceChanges(current.categories, baselines.map { it.categories }, overallChange),
            sliceChanges(current.groups, baselines.map { it.groups }, overallChange),
            shopeeChange, subcategoryChanges
        )
    }

    private fun sliceChanges(
        current: List<SpendingSlice>, baseline: List<List<SpendingSlice>>, overall: BigInteger
    ): List<SliceChange> {
        val currentById = current.associateBy { it.id }
        val history = baseline.map { rows -> rows.associateBy { it.id } }
        return (current + baseline.flatten()).distinctBy { it.id }.map { slice ->
            val behavior = currentById[slice.id]?.behavior
            val historical = history.map { it[slice.id]?.behavior }
            val currentAmount = behavior?.amount ?: BigInteger.ZERO
            val historicalAmounts = historical.map { it?.amount ?: BigInteger.ZERO }
            val change = change(currentAmount, historicalAmounts)
            SliceChange(
                slice.id, slice.name, change,
                ratio(scaledChange(currentAmount, historicalAmounts), overall),
                (behavior?.perDay ?: BigDecimal.ZERO) - decimalMean(historical.map { it?.perDay ?: BigDecimal.ZERO })
            )
        }.sortedByDescending { it.change.absolute }
    }

    private fun scaledChange(current: BigInteger, baseline: List<BigInteger>): BigInteger =
        current * BigInteger.valueOf(baseline.size.toLong()) - baseline.fold(BigInteger.ZERO, BigInteger::add)

    private fun change(current: BigInteger, baseline: List<BigInteger>): AmountChange {
        val sum = baseline.fold(BigInteger.ZERO, BigInteger::add)
        val count = BigInteger.valueOf(baseline.size.toLong())
        val scaledDelta = current * count - sum
        return AmountChange(roundedWhole(scaledDelta, count.toLong()), ratio(scaledDelta, sum))
    }

    private fun decimalMean(values: List<BigDecimal>): BigDecimal = values.fold(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(values.size.toLong()), AnalysisRules.RATIO_DECIMALS, java.math.RoundingMode.HALF_UP)

    private fun reviewSignature(summary: FinancialSummary, zone: ZoneId, rules: AnalysisRules): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun add(value: Any?) {
            val bytes = value?.toString()?.toByteArray(Charsets.UTF_8)
            digest.update(((bytes?.size ?: -1).toString() + ":").toByteArray(Charsets.UTF_8))
            if (bytes != null) digest.update(bytes)
        }
        listOf(summary.range.start, summary.range.endInclusive, zone.id, AnalysisRules.VERSION,
            rules.smallThreshold, rules.watchPercent).forEach(::add)
        add(summary.transactions.size)
        summary.transactions.forEach { row ->
            listOf(
                row.id, row.type, row.amount, row.sourceWalletId, row.destinationWalletId, row.categoryId,
                row.note, row.transactionDate, row.createdAt, row.updatedAt, row.expense?.categoryId,
                row.expense?.categoryName, row.expense?.groupId, row.expense?.groupName,
                row.expense?.classification?.nature, row.expense?.classification?.recurrence,
                row.expense?.classification?.intent
            ).forEach(::add)
            row.combinedOrder?.let { order ->
                add("combined")
                add(order.items.size)
                order.items.forEach { item ->
                    listOf(item.id, item.amount, item.subcategoryId, item.description, item.note,
                        item.reference, item.expense).forEach(::add)
                }
            }
        }
        add(summary.budgets.size)
        summary.budgets.forEach {
            listOf(it.rule.categoryId, it.rule.categoryName, it.rule.month, it.rule.kind, it.amount).forEach(::add)
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    internal fun ratios(summary: FinancialSummary): Map<String, BigDecimal?> = linkedMapOf(
        "essential_expense_ratio" to summary.essentialRatio, "discretionary_expense_ratio" to summary.discretionaryRatio,
        "fixed_expense_ratio" to summary.fixedRatio, "variable_expense_ratio" to summary.variableRatio,
        "cash_flow_surplus_rate" to summary.surplusRate, "actual_savings_rate" to summary.actualSavingsRate,
        "impulsive_spending_ratio" to summary.impulsiveRatio, "classification_coverage" to summary.spending.coverage
    )
}
