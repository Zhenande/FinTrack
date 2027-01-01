package com.lieumanh.fintracking.ui.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.TransactionHistory
import com.lieumanh.fintracking.domain.subcategoryKey
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.reports.CategoryPanelPart
import com.lieumanh.fintracking.ui.reports.CategoryReportEmpty
import com.lieumanh.fintracking.ui.reports.CategoryReportFilter
import com.lieumanh.fintracking.ui.reports.CategoryReportHeader
import com.lieumanh.fintracking.ui.reports.CategoryReportSummary
import com.lieumanh.fintracking.ui.reports.SubcategoryReportChart
import com.lieumanh.fintracking.ui.reports.SubcategoryReportRow
import com.lieumanh.fintracking.ui.theme.LocalLanguage
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

data class ReportHistory(
    val range: DateRange,
    val type: String,
    val categoryId: String?,
    val period: CalendarPeriod = CalendarPeriod.CUSTOM
)

@Composable
fun TransactionsScreen(
    wallets: List<Wallet>,
    categories: List<Category>,
    transactions: List<Transaction>,
    selectedWalletId: String?,
    style: String,
    groupByCategory: Boolean,
    onGroupingChange: (Boolean) -> Unit,
    onSelectWallet: (String?) -> Unit,
    onOpen: (String) -> Unit,
    history: ReportHistory? = null,
    onBack: (() -> Unit)? = null,
    onOpenOrder: (String) -> Unit = onOpen,
    onOpenOrderItem: (String, String) -> Unit = { id, _ -> onOpen(id) },
    onAddReportExpense: (() -> Unit)? = null
) {
    val model: TransactionsViewModel = viewModel()
    val language = LocalLanguage.current
    LaunchedEffect(model, wallets, categories, transactions, selectedWalletId, style, language, history) {
        model.setSources(
            wallets, categories, transactions, selectedWalletId, style, language,
            history?.categoryId, history?.range, history?.type ?: "ALL",
            uncategorized = history != null && history.categoryId == null,
            isReportHistory = history != null
        )
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    if (!state.ready) {
        CircularProgressIndicator()
    } else {
        TransactionsContent(
            state, groupByCategory && history == null, onGroupingChange, onSelectWallet, onOpen,
            model::shiftMonth, model::setSearch, model::applyFilters,
            history = history, onBack = onBack, onOpenOrder = onOpenOrder, onOpenOrderItem = onOpenOrderItem,
            onSelectSubcategory = model::selectSubcategory,
            onShiftReport = { direction -> history?.let { model.shiftReportPeriod(it.period, direction) } },
            onAddReportExpense = onAddReportExpense
        )
    }
}

@Composable
internal fun TransactionsContent(
    state: TransactionsUiState,
    groupByCategory: Boolean,
    onGroupingChange: (Boolean) -> Unit,
    onSelectWallet: (String?) -> Unit,
    onOpen: (String) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onSearch: (String) -> Unit,
    onFilters: (TransactionFilters) -> Unit,
    modifier: Modifier = Modifier,
    history: ReportHistory? = null,
    onBack: (() -> Unit)? = null,
    onOpenOrder: (String) -> Unit = onOpen,
    onOpenOrderItem: (String, String) -> Unit = { id, _ -> onOpen(id) },
    onSelectSubcategory: (String?) -> Unit = {},
    onShiftReport: (Long) -> Unit = {},
    onAddReportExpense: (() -> Unit)? = null
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var collapsed by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var queue by rememberSaveable { mutableStateOf(false) }
    var openedOrders by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var closedOrders by rememberSaveable(state.search, state.categoryId) { mutableStateOf(arrayListOf<String>()) }
    val expandedOrders = remember(openedOrders, closedOrders, state.rows, state.search, state.categoryId) {
        state.rows.filter { row ->
            row.id in openedOrders || (row.id !in closedOrders &&
                row.combinedOrder?.items?.any { item ->
                    TransactionHistory.childMatches(item, state.search.trim(), state.categoryById) ||
                        state.categoryId == item.subcategoryId
                } == true)
        }.mapTo(HashSet()) { it.id }
    }
    val toggleOrder: (String) -> Unit = { id ->
        if (id in expandedOrders) {
            openedOrders = ArrayList(openedOrders - id)
            closedOrders = ArrayList(closedOrders + id)
        } else {
            openedOrders = ArrayList(openedOrders + id)
            closedOrders = ArrayList(closedOrders - id)
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissSearch = {
        keyboard?.hide()
        onSearch("")
        searching = false
    }
    BackHandler(enabled = searching && !filterOpen, onBack = dismissSearch)
    BackHandler(enabled = queue && !filterOpen) { queue = false }
    if (filterOpen) {
        TransactionFilterSheet(state.filters, state.categories, state.range,
            onDismiss = { filterOpen = false }, onApply = {
                onFilters(it)
                filterOpen = false
            })
    }

    val locale = appLocale()
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val expenseReport = state.expenseReport.takeIf { history != null && !state.calculating }
    val shownDays = state.reportSelection?.days ?: state.days
    val selectedSlice = expenseReport?.slices?.firstOrNull { it.key == state.selectedSubcategoryKey }
    val expenseHistory = history?.let {
        it.type == LedgerType.EXPENSE && state.categoryById[it.categoryId]?.parentId == null
    } == true
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
            ) {
                item(key = "header") {
                    if (expenseHistory) {
                        CategoryReportHeader(
                            state.walletById[state.selectedWalletId]?.name,
                            periodLabel(state.range, history.period), onBack,
                            { onShiftReport(-1) }, { onShiftReport(1) }
                        )
                    } else if (history != null) {
                        ReportHistoryHeader(state, history, onBack)
                    } else if (searching) {
                        TransactionSearch(state.search, onSearch, dismissSearch)
                    } else {
                        TransactionsHeader(state.filters.active, { searching = true }, { filterOpen = true })
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (history == null) {
                    item(key = "controls") {
                        TransactionsControls(state, groupByCategory, onSelectWallet, onShiftMonth, onGroupingChange)
                        Spacer(Modifier.height(16.dp))
                    }
                }
                if (history == null && (state.pendingOrders.isNotEmpty() || queue)) {
                    item(key = "pending-filter") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(!queue, { queue = false }, { Text(tr(R.string.app_all)) })
                            FilterChip(queue, { queue = !queue },
                                { Text(tr(R.string.shopee_queue, state.pendingOrders.size)) },
                                modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (expenseReport != null) {
                    item(key = "expense-summary") {
                        CategoryReportSummary(state.categoryById[state.categoryId], expenseReport, state.style)
                        Spacer(Modifier.height(16.dp))
                    }
                    if (expenseReport.slices.isNotEmpty()) {
                        item(key = "expense-chart") {
                            CategoryPanelPart(first = true, last = false) {
                                SubcategoryReportChart(expenseReport, state.selectedSubcategoryKey, state.style) {
                                    onSelectSubcategory(it)
                                }
                            }
                        }
                        itemsIndexed(expenseReport.slices, key = { _, slice -> "subcategory:" + slice.key }) { index, slice ->
                            CategoryPanelPart(first = false, last = index == expenseReport.slices.lastIndex) {
                                SubcategoryReportRow(slice, state.style, selectedSlice?.key == slice.key) {
                                    onSelectSubcategory(slice.key)
                                }
                            }
                        }
                        item(key = "chart-spacing") { Spacer(Modifier.height(16.dp)) }
                    }
                    if (selectedSlice != null) {
                        item(key = "subcategory-filter") {
                            CategoryReportFilter(selectedSlice) { onSelectSubcategory(null) }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                    if (state.rows.isNotEmpty()) {
                        item(key = "report-transactions-heading") {
                            Text(tr(R.string.app_transactions), style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 10.dp))
                        }
                    }
                }
                if (state.calculating || (selectedSlice != null && state.reportSelection == null)) {
                    item(key = "loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                } else if (queue && history == null) {
                    item(key = "pending-summary") {
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(tr(R.string.shopee_scope), style = MaterialTheme.typography.labelMedium)
                                Text(tr(R.string.shopee_unallocated), style = MaterialTheme.typography.titleSmall)
                                Text(money(state.pendingAmount, state.style, locale),
                                    style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    items(state.pendingOrders, key = { "pending:" + it.id }) { row ->
                        val date = java.time.Instant.ofEpochMilli(row.transactionDate)
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        Text(dateFormat.format(date), style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                        TransactionListRow(row, state, transactionGroupShape(true, true), onClick = { onOpenOrder(row.id) })
                        Text(tr(R.string.shopee_remaining) + " · " +
                            money(requireNotNull(row.combinedOrder).allocation(row.amount).remaining, state.style, locale),
                            Modifier.padding(bottom = 12.dp, top = 4.dp))
                    }
                } else if (expenseReport != null && history != null && shownDays.isEmpty()) {
                    item(key = "expense-empty") {
                        CategoryReportEmpty(
                            periodLabel(state.range, history.period),
                            periodLabel(shiftReportRange(state.range, history.period, -1), history.period),
                            { onShiftReport(-1) }, onAddReportExpense
                        )
                    }
                } else if (state.rows.isEmpty()) {
                    item(key = "empty") {
                        EmptyMessage(tr(R.string.app_no_transactions), tr(R.string.app_add_a_transaction_or_change_the_filters))
                    }
                } else if (groupByCategory) {
                    state.categoryGroups.forEachIndexed { index, group ->
                        val key = group.key.stableKey
                        val expanded = key !in collapsed
                        item(key = "category:" + key, contentType = "category") {
                            if (index > 0) Spacer(Modifier.height(8.dp))
                            TransactionCategoryHeader(group, state.categoryById[group.key.categoryId], state.style, expanded) {
                                collapsed = ArrayList(if (expanded) collapsed + key else collapsed - key)
                            }
                        }
                        if (expanded) transactionRows(group.rows, state, onOpen, onOpenOrderItem,
                            expandedOrders, toggleOrder, followsCategoryHeader = true)
                    }
                } else {
                    shownDays.forEachIndexed { index, group ->
                        item(key = "day:" + group.date, contentType = "day") {
                            if (index > 0) Spacer(Modifier.height(20.dp))
                            TransactionDayHeader(dateFormat.format(group.date), group.net, state.style)
                        }
                        transactionRows(group.rows, state, onOpen, onOpenOrderItem, expandedOrders, toggleOrder)
                    }
                }
            }
        }
    }
}

private data class HistoryEntry(val row: Transaction, val child: ShopeeOrderItem? = null) {
    val key: String get() = if (child == null) "transaction:" + row.id else "order-item:" + child.id
}

private fun LazyListScope.transactionRows(
    rows: List<Transaction>,
    state: TransactionsUiState,
    onOpen: (String) -> Unit,
    onOpenOrderItem: (String, String) -> Unit,
    expanded: Set<String>,
    onExpand: (String) -> Unit,
    followsCategoryHeader: Boolean = false
) {
    val entries = buildList {
        rows.forEach { row ->
            add(HistoryEntry(row))
            if (row.id in expanded) row.combinedOrder?.items.orEmpty().forEach { child ->
                val selected = state.selectedSubcategoryKey
                if (selected == null || subcategoryKey(child.subcategoryId, state.categoryId, state.categoryById) == selected) {
                    add(HistoryEntry(row, child))
                }
            }
        }
    }
    itemsIndexed(
        entries,
        key = { _, entry -> entry.key },
        contentType = { _, entry -> if (entry.child == null) "transaction" else "order-item" }
    ) { index, (row, child) ->
        val shape = transactionGroupShape(
            first = index == 0 && !followsCategoryHeader,
            last = index == entries.lastIndex
        )
        if (child == null) {
            TransactionListRow(
                row, state, shape, onClick = { onOpen(row.id) }, expanded = row.id in expanded,
                onExpand = if (row.combinedOrder?.items.orEmpty().none { item ->
                        state.selectedSubcategoryKey?.let {
                            subcategoryKey(item.subcategoryId, state.categoryId, state.categoryById) == it
                        } ?: true
                    }) null else ({ onExpand(row.id) }),
                matchingExpense = if (row.combinedOrder != null) state.reportSelection?.amounts?.get(row.id) else null
            )
        } else {
            TransactionOrderItemRow(child, state.categoryById[child.subcategoryId], state.style, shape) {
                onOpenOrderItem(row.id, child.id)
            }
        }
    }
}

@Composable
private fun ReportHistoryHeader(state: TransactionsUiState, history: ReportHistory, onBack: (() -> Unit)?) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr(R.string.app_back))
            }
            Text(
                state.categories.firstOrNull { it.id == history.categoryId }
                    ?.let { categoryName(it) } ?: tr(R.string.app_uncategorized),
                style = MaterialTheme.typography.headlineSmall
            )
        }
        val wallet = state.wallets.firstOrNull { it.id == state.selectedWalletId }
        Text(wallet?.name ?: tr(R.string.app_total_wallet), style = MaterialTheme.typography.bodyMedium)
        Text(
            tr(if (history.type == LedgerType.EXPENSE) R.string.app_expense else R.string.app_income),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(periodLabel(history.range, CalendarPeriod.CUSTOM), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TransactionSearch(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focus) {
        focus.requestFocus()
        keyboard?.show()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, tr(R.string.app_close_search))
        }
        OutlinedTextField(
            query, onQuery, Modifier.weight(1f).focusRequester(focus), singleLine = true,
            label = { Text(tr(R.string.app_search_note_category_or_wallet), maxLines = 1) },
            trailingIcon = if (query.isNotEmpty()) {{
                IconButton(onClick = { onQuery("") }) {
                    Icon(Icons.Default.Close, tr(R.string.app_clear_search))
                }
            }} else null
        )
    }
}
