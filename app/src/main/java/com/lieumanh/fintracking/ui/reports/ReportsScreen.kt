package com.lieumanh.fintracking.ui.reports

import com.lieumanh.fintracking.R

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DateRange
import com.lieumanh.fintracking.ui.components.DateRangeSaver
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.PeriodPicker
import com.lieumanh.fintracking.ui.components.SummaryCard
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.ExpenseRed
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun ReportsScreen(
    wallets: List<Wallet>,
    categories: List<Category>,
    transactions: List<Transaction>,
    selectedWalletId: String?,
    style: String,
    onSelectWallet: (String?) -> Unit,
    onCategory: (String, DateRange) -> Unit
) {
    val model: ReportsViewModel = viewModel()
    LaunchedEffect(model, wallets, categories, transactions, selectedWalletId, style) {
        model.setSources(wallets, categories, transactions, selectedWalletId, style)
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    if (!state.ready) {
        CircularProgressIndicator()
    } else {
        ReportsContent(state, onSelectWallet, onCategory,
            model::setPreset, model::setRange, model::setBreakdownType)
    }
}

@Composable
fun ReportsContent(
    state: ReportsUiState,
    onSelectWallet: (String?) -> Unit,
    onCategory: (String, DateRange) -> Unit,
    onPreset: (String) -> Unit,
    onRange: (DateRange) -> Unit,
    onBreakdownType: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val wallets = state.wallets
    val selectedWalletId = state.selectedWalletId
    val style = state.style
    val range = state.range
    val preset = state.preset
    val breakdownType = state.breakdownType
    val totals = state.totals
    val breakdown = state.breakdown
    val trend = state.trend
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Text(tr(R.string.app_reports), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
        }
        item {
            ChoiceField(tr(R.string.app_wallet), wallets.firstOrNull { it.id == selectedWalletId },
                listOf<Wallet?>(null) + wallets,
                { it?.name ?: tr(R.string.app_total_wallet) }, { onSelectWallet(it?.id) },
                emptyLabel = tr(R.string.app_total_wallet))
        }
        item {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(listOf("MONTH", "LAST", "YEAR", "CUSTOM")) { option ->
                    FilterChip(preset == option, onClick = { onPreset(option) },
                        label = { Text(when (option) {
                        "LAST" -> tr(R.string.app_last_month)
                        "YEAR" -> tr(R.string.app_this_year)
                        "CUSTOM" -> tr(R.string.app_custom)
                        else -> tr(R.string.app_this_month)
                    }) })
                }
            }
        }
        if (preset == "CUSTOM") item { PeriodPicker(range, onRange, includeYear = true) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryCard(tr(R.string.app_income), totals.income, style, LedgerType.INCOME, Modifier.weight(1f))
                SummaryCard(tr(R.string.app_expense), totals.expense, style, LedgerType.EXPENSE, Modifier.weight(1f))
            }
        }
        item {
            SummaryCard(tr(R.string.app_net_cash_flow), totals.net, style, "NET", Modifier.fillMaxWidth())
        }
        item {
            Text(tr(R.string.app_breakdown), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(breakdownType == LedgerType.EXPENSE,
                    onClick = { onBreakdownType(LedgerType.EXPENSE) },
                    label = { Text(tr(R.string.app_expense)) })
                FilterChip(breakdownType == LedgerType.INCOME,
                    onClick = { onBreakdownType(LedgerType.INCOME) },
                    label = { Text(tr(R.string.app_income)) })
            }
        }
        if (breakdown.isEmpty()) item {
            EmptyMessage(tr(R.string.app_no_report_data),
                tr(R.string.app_transactions_in_this_period_will_appear_here))
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Donut(breakdown)
                }
            }
            items(breakdown, key = { it.category.id }) { slice ->
                val total = if (breakdownType == LedgerType.EXPENSE) totals.expense else totals.income
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onCategory(slice.category.id, range) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        FinanceIcon(slice.category.icon, slice.category.color)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(categoryName(slice.category), fontWeight = FontWeight.Medium)
                            Text(percent(slice.amount, total) + "%", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(money(slice.amount, style), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(5.dp))
            Text(tr(R.string.app_income_vs_expense_trend),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        if (trend.all { it.income == 0L && it.expense == 0L }) item {
            EmptyMessage(tr(R.string.app_no_trend_yet),
                tr(R.string.app_add_income_or_expense_transactions))
        } else {
            item { TrendChart(trend) }
        }
    }
}

private fun percent(amount: Long, total: Long): String =
    if (total == 0L) "0" else BigDecimal.valueOf(amount)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString()

@Composable
private fun Donut(slices: List<ReportSlice>) {
    val total = slices.sumOf { it.amount }
    Canvas(Modifier.size(172.dp).padding(12.dp)) {
        var start = -90f
        slices.forEach { slice ->
            val sweep = BigDecimal.valueOf(slice.amount)
                .multiply(BigDecimal.valueOf(360))
                .divide(BigDecimal.valueOf(total), 5, RoundingMode.HALF_UP).toFloat()
            drawArc(
                color = Color(slice.category.color),
                startAngle = start,
                sweepAngle = sweep.coerceAtLeast(0.3f),
                useCenter = false,
                style = Stroke(width = 26.dp.toPx(), cap = StrokeCap.Butt)
            )
            start += sweep
        }
    }
}

@Composable
private fun TrendChart(points: List<ReportTrend>) {
    val primary = MaterialTheme.colorScheme.primary
    val expense = ExpenseRed
    val max = points.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val barGroup = size.width / points.size
                val barWidth = (barGroup * 0.3f).coerceAtMost(15.dp.toPx())
                points.forEachIndexed { index, point ->
                    val x = index * barGroup + barGroup * 0.18f
                    val incomeHeight = size.height * (BigDecimal.valueOf(point.income)
                        .divide(BigDecimal.valueOf(max), 6, RoundingMode.HALF_UP).toFloat())
                    val expenseHeight = size.height * (BigDecimal.valueOf(point.expense)
                        .divide(BigDecimal.valueOf(max), 6, RoundingMode.HALF_UP).toFloat())
                    drawRect(primary, topLeft = androidx.compose.ui.geometry.Offset(x, size.height - incomeHeight),
                        size = androidx.compose.ui.geometry.Size(barWidth, incomeHeight))
                    drawRect(expense, topLeft = androidx.compose.ui.geometry.Offset(x + barWidth + 2.dp.toPx(),
                        size.height - expenseHeight),
                        size = androidx.compose.ui.geometry.Size(barWidth, expenseHeight))
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("● " + tr(R.string.app_income), color = primary, style = MaterialTheme.typography.labelSmall)
                Text("● " + tr(R.string.app_expense), color = expense, style = MaterialTheme.typography.labelSmall)
            }
            Text(if (points.size > 12) tr(R.string.app_bars_by_day_or_month)
                else points.joinToString("  ") { it.label },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
