package com.lieumanh.fintracking.ui.insights

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.insights.*
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigDecimal
import java.text.NumberFormat

@Composable
internal fun InsightOverview(month: InsightMonth, style: String) {
    val summary = month.summary
    val locale = appLocale()
    InsightPanel(R.string.insights_overview) {
        if (summary.transactions.isEmpty()) Text(tr(R.string.insights_no_activity))
        InsightMetric(R.string.app_income, money(summary.totals.income, style, locale))
        InsightMetric(R.string.app_expense, money(summary.totals.expense, style, locale))
        InsightMetric(R.string.app_net_cash_flow, money(summary.totals.net, style, locale))
        InsightMetric(R.string.insights_surplus, insightPercent(summary.surplusRate))
        HorizontalDivider()
        InsightMetric(R.string.insights_need, money(summary.essential, style, locale))
        InsightMetric(R.string.insights_want, money(summary.discretionary, style, locale))
        InsightMetric(R.string.insights_disposable,
            summary.disposable?.let { money(it, style, locale) } ?: tr(R.string.insights_unavailable))
        InsightMetric(R.string.insights_coverage, insightPercent(summary.spending.coverage))
        InsightMetric(R.string.insights_review, tr(reviewLabel(month.status)))
        Text(tr(if (month.confirmed) R.string.insights_confirmed else R.string.insights_not_confirmed),
            style = MaterialTheme.typography.bodySmall)
        Text(tr(R.string.insights_no_savings), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun BudgetCard(budget: BudgetResult, style: String, edit: () -> Unit) {
    val locale = appLocale()
    val color = when (budget.status) {
        BudgetStatus.EXCEEDED -> MaterialTheme.colorScheme.error
        BudgetStatus.WATCH -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val status = when (budget.status) {
        BudgetStatus.GOOD -> R.string.insights_good
        BudgetStatus.WATCH -> R.string.insights_watch
        BudgetStatus.EXCEEDED -> R.string.insights_exceeded
        BudgetStatus.NOT_APPLICABLE -> R.string.insights_no_budget
    }
    InsightPanel(budget.rule.categoryName) {
        Text(money(budget.actual, style, locale) + " / " + money(budget.amount, style, locale))
        LinearProgressIndicator(
            progress = { budget.utilization?.toFloat()?.coerceIn(0f, 1f) ?: 0f },
            modifier = Modifier.fillMaxWidth(), color = color
        )
        Text(tr(status) + " · " + insightPercent(budget.utilization), color = color)
        if (budget.exceeded.signum() > 0) InsightMetric(R.string.insights_exceeded, money(budget.exceeded, style, locale))
        else InsightMetric(R.string.insights_remaining, money(budget.remaining, style, locale))
        TextButton(onClick = edit) { Text(tr(R.string.app_edit)) }
    }
}

@Composable
internal fun BehaviorOverview(summary: FinancialSummary, style: String) {
    val locale = appLocale()
    InsightPanel(R.string.insights_behavior) {
        InsightMetric(R.string.insights_planned, money(summary.planned, style, locale))
        InsightMetric(R.string.insights_unplanned, money(summary.unplanned, style, locale))
        InsightMetric(R.string.insights_impulsive, money(summary.impulsive, style, locale))
        InsightMetric(R.string.insights_need, money(summary.essential, style, locale))
        InsightMetric(R.string.insights_want, money(summary.discretionary, style, locale))
        InsightMetric(R.string.insights_fixed, money(summary.fixed, style, locale))
        InsightMetric(R.string.insights_variable, money(summary.variable, style, locale))
        InsightMetric(R.string.insights_unclassified, money(summary.unclassifiedNature, style, locale))
        InsightMetric(R.string.insights_small, money(summary.spending.smallAmount, style, locale))
    }
}

@Composable
internal fun SpendingCard(slice: SpendingSlice, fallback: Int, style: String) {
    val locale = appLocale()
    val b = slice.behavior
    InsightPanel(slice.name ?: tr(fallback)) {
        InsightMetric(R.string.insights_spent, money(b.amount, style, locale))
        InsightMetric(R.string.insights_frequency, NumberFormat.getIntegerInstance(locale).format(b.count))
        InsightMetric(R.string.insights_average, money(b.average, style, locale))
        InsightMetric(R.string.insights_median, money(b.median, style, locale))
        InsightMetric(R.string.insights_largest, money(b.largest, style, locale))
        InsightMetric(R.string.insights_small, money(b.smallAmount, style, locale))
        InsightMetric(R.string.insights_impulsive, money(b.impulsiveAmount, style, locale) + " · " + b.impulsiveCount)
    }
}

private enum class TrendMetric(val label: Int) {
    INCOME(R.string.app_income), EXPENSE(R.string.app_expense), NEED(R.string.insights_need),
    WANT(R.string.insights_want), SURPLUS(R.string.insights_surplus), FREQUENCY(R.string.insights_frequency_rate),
    BUDGET(R.string.insights_budgets), CATEGORY(R.string.insights_category_trend)
}

@Composable
internal fun HistoryContent(report: InsightReport, ledger: InsightLedger, style: String) {
    val locale = appLocale()
    var metric by rememberSaveable { mutableStateOf(TrendMetric.EXPENSE) }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val months = (listOf(report.selected) + report.history.take(11)).asReversed()
    val categories = months.flatMap { it.summary.categories }.distinctBy { it.id }
    val category = categories.firstOrNull { it.id == categoryId } ?: categories.firstOrNull()
    val nameById = ledger.categories.filter { it.type == LedgerType.EXPENSE }.associate { it.id to it.name }
    InsightPanel(R.string.insights_all_months) {
        ChoiceField(tr(R.string.insights_history), metric, TrendMetric.entries, { tr(it.label) }, { metric = it }, Modifier.fillMaxWidth())
        if (metric == TrendMetric.CATEGORY) ChoiceField(tr(R.string.app_category), category, categories,
            { it.name ?: nameById[it.id] ?: tr(R.string.insights_unclassified) }, { categoryId = it.id }, Modifier.fillMaxWidth())
        val numeric = months.map { trendValue(it, metric, category?.id) }
        val max = numeric.filterNotNull().maxOfOrNull { it.abs() }?.takeIf { it.signum() > 0 }
        for ((index, month) in months.withIndex()) {
            val value = numeric[index]
            Text(periodLabel(month.summary.range, CalendarPeriod.MONTH), style = MaterialTheme.typography.labelLarge)
            val text = when {
                value == null -> tr(R.string.insights_unavailable)
                metric == TrendMetric.SURPLUS -> insightPercent(value)
                metric == TrendMetric.FREQUENCY -> NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }.format(value)
                metric == TrendMetric.BUDGET -> insightPercent(value)
                else -> money(value.toBigIntegerExact(), style, locale)
            }
            Text(text + if (month.monthToDate) " · " + tr(R.string.insights_month_to_date)
                else if (!month.confirmed && value != null) " · " + tr(R.string.insights_not_confirmed) else "")
            if (value != null && max != null) LinearProgressIndicator(
                progress = { value.abs().divide(max, 5, java.math.RoundingMode.HALF_UP).toFloat() },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(tr(R.string.insights_comparison_note))
    val labels = listOf(R.string.insights_previous, R.string.insights_prior_three, R.string.insights_prior_six, R.string.insights_prior_year)
    report.comparisons.forEachIndexed { index, comparison ->
        Spacer(Modifier.height(12.dp))
        InsightPanel(labels[index]) {
            if (comparison.baselines.isEmpty()) Text(tr(R.string.insights_unavailable))
            listOf(R.string.app_income to comparison.income, R.string.app_expense to comparison.expenses,
                R.string.app_net_cash_flow to comparison.net).forEach { (label, change) ->
                if (change != null) InsightMetric(label, money(change.absolute, style, locale) + " · " + insightPercent(change.relative))
            }
            comparison.shopee?.let { delta ->
                Text("Shopee · " + money(delta.absolute, style, locale) + " · " + insightPercent(delta.relative))
                comparison.shopeeSubcategories.forEach { (category, change) ->
                    Text(category.name + " · " + money(change.absolute, style, locale))
                }
            }
            val surplusChange = comparison.ratioChanges["cash_flow_surplus_rate"]
            if (surplusChange != null) InsightMetric(R.string.insights_surplus, insightPercent(surplusChange))
            comparison.categories.filter { it.change.absolute.signum() > 0 }.take(5).forEach {
                Text((it.name ?: nameById[it.id] ?: tr(R.string.insights_unclassified)) +
                    " · " + money(it.change.absolute, style, locale))
                if (it.contribution != null) InsightMetric(R.string.insights_growth, insightPercent(it.contribution))
            }
        }
    }
}

private fun trendValue(month: InsightMonth, metric: TrendMetric, categoryId: String?): BigDecimal? {
    val s = month.summary
    if (s.transactions.isEmpty() && !month.confirmed) return null
    return when (metric) {
        TrendMetric.INCOME -> s.totals.income.toBigDecimal()
        TrendMetric.EXPENSE -> s.totals.expense.toBigDecimal()
        TrendMetric.NEED -> s.essential.toBigDecimal()
        TrendMetric.WANT -> s.discretionary.toBigDecimal()
        TrendMetric.SURPLUS -> s.surplusRate
        TrendMetric.FREQUENCY -> s.spending.perDay
        TrendMetric.BUDGET -> s.budgetCompliance
        TrendMetric.CATEGORY -> s.categories.firstOrNull { it.id == categoryId }?.behavior?.amount?.toBigDecimal()
            ?: BigDecimal.ZERO.takeIf { month.confirmed }
    }
}
