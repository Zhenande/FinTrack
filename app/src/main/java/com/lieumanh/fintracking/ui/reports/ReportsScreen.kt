package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.formatting.categoryName
import androidx.compose.material3.OutlinedCard
import java.time.temporal.WeekFields

@Composable
fun ReportsScreen(
    wallets: List<Wallet>,
    categories: List<Category>,
    transactions: List<Transaction>,
    selectedWalletId: String?,
    style: String,
    onSelectWallet: (String?) -> Unit,
    onCategory: (String?, String, DateRange, String?, CalendarPeriod) -> Unit,
    onExport: ((ReportsUiState) -> Unit)? = null,
    onAiReview: (() -> Unit)? = null,
    onInsights: (() -> Unit)? = null
) {
    val model: ReportsViewModel = viewModel()
    val firstDayOfWeek = WeekFields.of(appLocale()).firstDayOfWeek
    LaunchedEffect(model, wallets, categories, transactions, selectedWalletId, style, firstDayOfWeek) {
        model.setSources(wallets, categories, transactions, selectedWalletId, style, firstDayOfWeek)
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    if (!state.ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        ReportsContent(
            state, onSelectWallet,
            { slice ->
                onCategory(slice.category?.id, state.breakdownType, state.range, state.selectedWalletId, state.period)
            },
            model::setPeriod, model::shiftPeriod, model::setRange, model::setBreakdownType,
            onExport?.let { { it(state) } }, onAiReview, onInsights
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
    onAiReview: (() -> Unit)? = null,
    onInsights: (() -> Unit)? = null
) {
    val isExpense = state.breakdownType == LedgerType.EXPENSE
    val breakdown = state.breakdown
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)
        ) {
            item(key = "controls") {
                Column(Modifier.padding(bottom = 20.dp)) {
                    ReportsHeader(onExport)
                    if (onInsights != null) FilledTonalButton(onInsights, Modifier.fillMaxWidth()) {
                        Text(tr(R.string.insights_title))
                    }
                    ReportFilters(state, onSelectWallet, onPeriod, onShift, onRange, onAiReview)
                }
            }
            if (state.calculating) {
                item(key = "loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else {
                item(key = "summary") {
                    ReportSummary(state, Modifier.padding(bottom = 20.dp))
                }
                item(key = "trend") {
                    ReportTrendCard(state, Modifier.padding(bottom = 20.dp))
                }
                if (isExpense) state.data.shopee?.let { summary ->
                    item(key = "shopee-breakdown") {
                        val locale = appLocale()
                        OutlinedCard(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(categoryName(summary.category), style = MaterialTheme.typography.titleMedium)
                                Text(money(summary.total, state.style, locale), style = MaterialTheme.typography.titleLarge)
                                Text(tr(R.string.shopee_payments) + " · " + summary.payments)
                                Text(tr(R.string.shopee_orders_count, summary.childCount))
                                summary.subcategories.forEach { sub ->
                                    androidx.compose.material3.TextButton(onClick = {
                                        onCategory(ReportSlice(sub.category, sub.amount, java.math.BigDecimal.ZERO))
                                    }) {
                                        Text(categoryName(sub.category) + " · " + money(sub.amount, state.style, locale) +
                                            " · " + tr(R.string.shopee_orders_count, sub.childCount))
                                    }
                                }
                                Text(tr(R.string.shopee_unallocated) + " · " + money(summary.unallocated, state.style, locale))
                            }
                        }
                    }
                }
                item(key = "breakdown-heading") {
                    CategoryPanelPart(first = true, last = breakdown.isEmpty()) {
                        CategoryBreakdownHeader(state.breakdownType, onBreakdownType)
                        if (breakdown.isEmpty()) {
                            EmptyMessage(
                                tr(if (isExpense) R.string.app_no_period_expenses else R.string.app_no_period_income),
                                tr(R.string.app_transactions_in_this_period_will_appear_here)
                            )
                        } else {
                            ReportDonut(
                                slices = breakdown,
                                label = tr(if (isExpense) R.string.app_period_expenses else R.string.app_period_income),
                                total = if (isExpense) state.totals.expense else state.totals.income,
                                style = state.style,
                                amountColor = if (isExpense) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary,
                                onSlice = onCategory
                            )
                        }
                    }
                }
                itemsIndexed(breakdown, key = { _, slice -> "slice:" + slice.category?.id.orEmpty() },
                    contentType = { _, _ -> "slice" }) { index, slice ->
                    CategoryPanelPart(first = false, last = index == breakdown.lastIndex) {
                        BreakdownRow(slice, state.breakdownType, state.style, useCategoryColor = breakdown.size > 1) {
                            onCategory(slice)
                        }
                    }
                }
            }
        }
    }
}
