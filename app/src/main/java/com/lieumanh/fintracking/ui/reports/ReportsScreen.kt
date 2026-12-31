package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ReportSlice
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DateRangeFields
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.PeriodNavigation
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.temporal.WeekFields

@Composable
fun ReportsScreen(
    wallets: List<Wallet>,
    categories: List<Category>,
    transactions: List<Transaction>,
    selectedWalletId: String?,
    style: String,
    onSelectWallet: (String?) -> Unit,
    onCategory: (String?, String, DateRange, String?) -> Unit,
    onExport: ((ReportsUiState) -> Unit)? = null,
    onAiReview: (() -> Unit)? = null
) {
    val model: ReportsViewModel = viewModel()
    val firstDayOfWeek = WeekFields.of(appLocale()).firstDayOfWeek
    LaunchedEffect(model, wallets, categories, transactions, selectedWalletId, style, firstDayOfWeek) {
        model.setSources(wallets, categories, transactions, selectedWalletId, style, firstDayOfWeek)
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    if (!state.ready) {
        CircularProgressIndicator()
    } else {
        ReportsContent(
            state, onSelectWallet,
            { slice -> onCategory(slice.category?.id, state.breakdownType, state.range, state.selectedWalletId) },
            model::setPeriod, model::shiftPeriod, model::setRange, model::setBreakdownType,
            onExport?.let { { it(state) } }, onAiReview
        )
    }
}

@Composable
internal fun ReportsContent(
    state: ReportsUiState,
    onSelectWallet: (String?) -> Unit,
    onCategory: (ReportSlice) -> Unit,
    onPeriod: (CalendarPeriod) -> Unit,
    onShift: (Long) -> Unit,
    onRange: (DateRange) -> Unit,
    onBreakdownType: (String) -> Unit,
    onExport: (() -> Unit)? = null,
    onAiReview: (() -> Unit)? = null
) {
    val isExpense = state.breakdownType == LedgerType.EXPENSE
    val breakdownLabel = tr(if (isExpense) R.string.app_period_expenses else R.string.app_period_income)
    val breakdownTotal = if (isExpense) state.totals.expense else state.totals.income
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(R.string.app_reports), Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (onExport != null) {
                    IconButton(onClick = onExport) {
                        Icon(Icons.Default.FileDownload, contentDescription = tr(R.string.xlsx_action))
                    }
                }
            }
        }
        if (onAiReview != null) item(key = "ai-review") {
            OutlinedButton(onClick = onAiReview, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(tr(R.string.ai_entry))
            }
        }
        item(key = "wallet") {
            WalletSelector(null, state.wallets, state.selectedWalletId, onSelectWallet, includeTotal = true)
        }
        item(key = "period") {
            ChoiceField(tr(R.string.app_reporting_period), state.period, CalendarPeriod.entries,
                { tr(it.labelResource) }, onPeriod)
            val previous: (() -> Unit)? = if (state.period == CalendarPeriod.CUSTOM) null else ({ onShift(-1) })
            val next: (() -> Unit)? = if (state.period == CalendarPeriod.CUSTOM) null else ({ onShift(1) })
            PeriodNavigation(periodLabel(state.range, state.period), previous, next)
            if (state.period == CalendarPeriod.CUSTOM) DateRangeFields(state.range, onRange)
        }
        if (state.calculating) {
            item(key = "loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } else {
            item(key = "balance") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(tr(R.string.app_current_balance), style = MaterialTheme.typography.labelLarge)
                        Text(money(state.currentBalance, state.style, appLocale()),
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item(key = "summary") { ReportSummary(state) }
            item(key = "trend") {
                Text(tr(R.string.app_income_vs_expense_trend), Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.titleLarge)
                if (state.trend.maximum.signum() == 0) {
                    EmptyMessage(tr(R.string.app_no_trend_yet), tr(R.string.app_add_income_or_expense_transactions))
                } else {
                    TrendChart(state.trend, state.range, state.style)
                }
            }
            item(key = "breakdown-heading") {
                Text(tr(R.string.app_breakdown), Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.titleLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(LedgerType.EXPENSE, LedgerType.INCOME).forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = state.breakdownType == type,
                            onClick = { onBreakdownType(type) },
                            shape = SegmentedButtonDefaults.itemShape(index, 2)
                        ) { Text(tr(if (index == 0) R.string.app_expense else R.string.app_income)) }
                    }
                }
            }
            if (state.breakdown.isEmpty()) {
                item(key = "empty-breakdown") {
                    EmptyMessage(tr(if (isExpense) R.string.app_no_period_expenses else R.string.app_no_period_income),
                        tr(R.string.app_transactions_in_this_period_will_appear_here))
                }
            } else {
                item(key = "donut") {
                    ReportDonut(state.breakdown, breakdownLabel, breakdownTotal, state.style, onCategory)
                }
                items(state.breakdown, key = { "slice:" + it.category?.id.orEmpty() }, contentType = { "slice" }) {
                    BreakdownRow(it, state.style) { onCategory(it) }
                }
            }
        }
    }
}

private val CalendarPeriod.labelResource: Int
    get() = when (this) {
        CalendarPeriod.DAY -> R.string.app_period_day
        CalendarPeriod.WEEK -> R.string.app_period_week
        CalendarPeriod.MONTH -> R.string.app_period_month
        CalendarPeriod.YEAR -> R.string.app_period_year
        CalendarPeriod.CUSTOM -> R.string.app_custom_range
    }

@Composable
private fun ReportSummary(state: ReportsUiState) {
    val locale = appLocale()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        val entries = listOf(
            Triple(R.string.app_period_income, state.totals.income, MaterialTheme.colorScheme.primary),
            Triple(R.string.app_period_expenses, state.totals.expense, MaterialTheme.colorScheme.error),
            Triple(R.string.app_net_cash_flow, state.totals.net, MaterialTheme.colorScheme.onSurface)
        )
        entries.forEach { (label, amount, color) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(label), Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.bodyMedium)
                Text(money(amount, state.style, locale), color = color, style = MaterialTheme.typography.titleSmall)
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun BreakdownRow(slice: ReportSlice, style: String, onClick: () -> Unit) {
    val locale = appLocale()
    val percentFormat = remember(locale) {
        NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
    }
    val contribution = if (slice.fraction < BigDecimal("0.001")) {
        tr(R.string.app_less_than_percent, percentFormat.format(BigDecimal("0.001")))
    } else percentFormat.format(slice.fraction)
    val color = slice.category?.color ?: 0xFF5E82A3
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FinanceIcon(slice.category?.icon ?: "more", color)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(slice.category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized),
                    style = MaterialTheme.typography.titleSmall)
                Text(contribution, style = MaterialTheme.typography.bodySmall)
            }
            Text(money(slice.amount, style, locale), style = MaterialTheme.typography.titleSmall)
        }
        HorizontalDivider()
    }
}
