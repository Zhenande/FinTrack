package com.lieumanh.fintracking.domain.insights

import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ExactTotals
import com.lieumanh.fintracking.domain.ExpenseAttribution
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.ShopeeSpending
import com.lieumanh.fintracking.domain.summarizeShopee
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal enum class BudgetStatus { GOOD, WATCH, EXCEEDED, NOT_APPLICABLE }

internal data class AnalysisRules(
    val smallThreshold: Long = DEFAULT_SMALL_THRESHOLD,
    val watchPercent: Int = 90
) {
    init {
        require(smallThreshold >= 0)
        require(watchPercent in 0..100)
    }

    fun budgetStatus(spent: BigInteger, amount: Long?): BudgetStatus {
        if (amount == null || amount <= 0) return BudgetStatus.NOT_APPLICABLE
        val budget = BigInteger.valueOf(amount)
        return when {
            spent > budget -> BudgetStatus.EXCEEDED
            spent * BigInteger.valueOf(100) > budget * BigInteger.valueOf(watchPercent.toLong()) -> BudgetStatus.WATCH
            else -> BudgetStatus.GOOD
        }
    }

    companion object {
        const val VERSION = "FINTRACK-FINANCIAL-ANALYSIS-1.0"
        const val CURRENCY = "VND"
        const val DEFAULT_SMALL_THRESHOLD = 50_000L
        const val RATIO_DECIMALS = 10
    }
}

internal data class Behavior(
    val count: Int,
    val amount: BigInteger,
    val average: BigInteger,
    val median: BigInteger,
    val largest: BigInteger,
    val activeDays: Int,
    val perDay: BigDecimal?,
    val impulsiveCount: Int,
    val impulsiveAmount: BigInteger,
    val smallAmount: BigInteger,
    val nature: Map<SpendingNature, BigInteger>,
    val recurrence: Map<ExpenseRecurrence, BigInteger>,
    val intent: Map<PurchaseIntent, BigInteger>,
    val coverage: BigDecimal?
)

internal data class SpendingSlice(val id: String?, val name: String?, val behavior: Behavior)

internal data class BudgetResult(val rule: BudgetRule, val actual: BigInteger, val status: BudgetStatus) {
    val amount: BigInteger = BigInteger.valueOf(requireNotNull(rule.amount))
    val remaining: BigInteger = (amount - actual).max(BigInteger.ZERO)
    val exceeded: BigInteger = (actual - amount).max(BigInteger.ZERO)
    val utilization: BigDecimal? = ratio(actual, amount)
}

internal data class FinancialSummary(
    val range: DateRange,
    val totals: ExactTotals,
    val spending: Behavior,
    val categories: List<SpendingSlice>,
    val groups: List<SpendingSlice>,
    val budgets: List<BudgetResult>,
    val transactions: List<Transaction>,
    val shopee: ShopeeSpending? = null
) {
    val essential get() = spending.nature.getValue(SpendingNature.NEED)
    val discretionary get() = spending.nature.getValue(SpendingNature.WANT)
    val unclassifiedNature get() = spending.nature.getValue(SpendingNature.UNCLASSIFIED)
    val fixed get() = spending.recurrence.getValue(ExpenseRecurrence.FIXED)
    val variable get() = spending.recurrence.getValue(ExpenseRecurrence.VARIABLE)
    val planned get() = spending.intent.getValue(PurchaseIntent.PLANNED)
    val unplanned get() = spending.intent.getValue(PurchaseIntent.UNPLANNED)
    val impulsive get() = spending.intent.getValue(PurchaseIntent.IMPULSIVE)
    val disposable get() = (totals.income - essential).takeIf { unclassifiedNature.signum() == 0 }
    val essentialRatio get() = natureRatio(SpendingNature.NEED)
    val discretionaryRatio get() = natureRatio(SpendingNature.WANT)
    val fixedRatio get() = recurrenceRatio(ExpenseRecurrence.FIXED)
    val variableRatio get() = recurrenceRatio(ExpenseRecurrence.VARIABLE)
    val impulsiveRatio get() = ratio(impulsive, totals.expense).takeIf {
        spending.intent.getValue(PurchaseIntent.UNCLASSIFIED) != totals.expense
    }
    val surplusRate get() = ratio(totals.net, totals.income)
    val actualSavingsRate: BigDecimal? get() = null
    val budgetCompliance get() = ratio(
        budgets.count { it.status != BudgetStatus.EXCEEDED }.toBigInteger(), budgets.size.toBigInteger()
    )

    private fun natureRatio(value: SpendingNature) =
        ratio(spending.nature.getValue(value), totals.expense).takeIf { unclassifiedNature != totals.expense }

    private fun recurrenceRatio(value: ExpenseRecurrence) =
        ratio(spending.recurrence.getValue(value), totals.expense).takeIf {
            spending.recurrence.getValue(ExpenseRecurrence.UNCLASSIFIED) != totals.expense
        }
}

internal object FinancialAnalysisEngine {
    fun summarize(
        range: DateRange,
        zone: ZoneId,
        ledger: List<Transaction>,
        budgetRules: List<BudgetRule> = emptyList(),
        rules: AnalysisRules = AnalysisRules(),
        categoryDefinitions: List<Category> = emptyList()
    ): FinancialSummary {
        require(range.start <= range.endInclusive)
        val start = range.fromMillis(zone)
        val end = range.toExclusiveMillis(zone)
        val rows = ledger.filter { it.transactionDate in start until end }
            .sortedWith(compareBy(Transaction::transactionDate, Transaction::id))
        val expenses = rows.filter { it.type == LedgerType.EXPENSE }
        val days = ChronoUnit.DAYS.between(range.start, range.endInclusive) + 1
        fun paymentBehavior(items: List<Transaction>) = behavior(
            items.map { ExpenseAttribution(it.amount, it.categoryId, it.transactionDate, it.expense) },
            days, zone, rules, FinanceMath.expenseAttributions(items)
        )
        val attributions = FinanceMath.expenseAttributions(expenses)
        val shopee = summarizeShopee(rows, categoryDefinitions)
        val categories = expenses.groupBy { it.expense?.categoryId ?: it.categoryId }.map { (id, items) ->
            SpendingSlice(id, items.last().expense?.categoryName, paymentBehavior(items))
        }
        val groups = attributions.groupBy { it.expense?.groupId }.map { (id, items) ->
            SpendingSlice(id, items.last().expense?.groupName, behavior(items, days, zone, rules))
        }
        val categoryTotals = categories.associate { it.id to it.behavior.amount }
        val budgets = budgetRules.sortedBy(BudgetRule::categoryId).mapNotNull { budget ->
            val amount = budget.amount?.takeIf { it > 0 } ?: return@mapNotNull null
            val actual = if (shopee?.category?.id == budget.categoryId) {
                shopee.total
            } else {
                shopee?.subcategories?.firstOrNull { it.category.id == budget.categoryId }?.amount
                    ?: categoryTotals[budget.categoryId] ?: BigInteger.ZERO
            }
            BudgetResult(budget, actual, rules.budgetStatus(actual, amount))
        }
        return FinancialSummary(
            range, FinanceMath.exactTotals(rows), paymentBehavior(expenses), categories, groups, budgets, rows, shopee
        )
    }

    private fun behavior(
        rows: List<ExpenseAttribution>, days: Long, zone: ZoneId, rules: AnalysisRules,
        classifiedRows: List<ExpenseAttribution> = rows
    ): Behavior {
        val amounts = rows.map { BigInteger.valueOf(it.amount) }.sorted()
        val sum = amounts.fold(BigInteger.ZERO, BigInteger::add)
        val median = when {
            amounts.isEmpty() -> BigInteger.ZERO
            amounts.size % 2 == 1 -> amounts[amounts.size / 2]
            else -> roundedWhole(amounts[amounts.size / 2 - 1] + amounts[amounts.size / 2], 2)
        }
        val nature = SpendingNature.entries.associateWith { BigInteger.ZERO }.toMutableMap()
        val recurrence = ExpenseRecurrence.entries.associateWith { BigInteger.ZERO }.toMutableMap()
        val intent = PurchaseIntent.entries.associateWith { BigInteger.ZERO }.toMutableMap()
        var covered = BigInteger.ZERO
        val small = amounts.takeWhile { it <= rules.smallThreshold.toBigInteger() }
            .fold(BigInteger.ZERO, BigInteger::add)
        var impulsiveCount = 0
        classifiedRows.forEach { row ->
            val amount = BigInteger.valueOf(row.amount)
            val classification = row.expense?.classification
            val spendingNature = classification?.nature ?: SpendingNature.UNCLASSIFIED
            val expenseRecurrence = classification?.recurrence ?: ExpenseRecurrence.UNCLASSIFIED
            val purchaseIntent = classification?.intent ?: PurchaseIntent.UNCLASSIFIED
            nature[spendingNature] = nature.getValue(spendingNature) + amount
            recurrence[expenseRecurrence] = recurrence.getValue(expenseRecurrence) + amount
            intent[purchaseIntent] = intent.getValue(purchaseIntent) + amount
            if (spendingNature != SpendingNature.UNCLASSIFIED && expenseRecurrence != ExpenseRecurrence.UNCLASSIFIED &&
                purchaseIntent != PurchaseIntent.UNCLASSIFIED) covered += amount
            if (purchaseIntent == PurchaseIntent.IMPULSIVE) impulsiveCount++
        }
        return Behavior(
            rows.size, sum, if (rows.isEmpty()) BigInteger.ZERO else roundedWhole(sum, rows.size.toLong()),
            median, amounts.lastOrNull() ?: BigInteger.ZERO,
            rows.map { Instant.ofEpochMilli(it.transactionDate).atZone(zone).toLocalDate() }.distinct().size,
            ratio(BigInteger.valueOf(rows.size.toLong()), BigInteger.valueOf(days)),
            impulsiveCount, intent.getValue(PurchaseIntent.IMPULSIVE), small,
            nature.toMap(), recurrence.toMap(), intent.toMap(), ratio(covered, sum)
        )
    }
}

internal fun ratio(numerator: BigInteger, denominator: BigInteger): BigDecimal? =
    if (denominator.signum() <= 0) null else numerator.toBigDecimal()
        .divide(denominator.toBigDecimal(), AnalysisRules.RATIO_DECIMALS, RoundingMode.HALF_UP)

internal fun roundedWhole(numerator: BigInteger, denominator: Long): BigInteger =
    numerator.toBigDecimal().divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP).toBigIntegerExact()
