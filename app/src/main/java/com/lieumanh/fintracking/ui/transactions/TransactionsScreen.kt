package com.lieumanh.fintracking.ui.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.MoneyText
import com.lieumanh.fintracking.ui.components.PeriodNavigation
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.LocalLanguage
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.theme.trQuantity
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

data class ReportHistory(
    val range: DateRange,
    val type: String,
    val categoryId: String?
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
    onBack: (() -> Unit)? = null
) {
    val model: TransactionsViewModel = viewModel()
    val language = LocalLanguage.current
    LaunchedEffect(model, wallets, categories, transactions, selectedWalletId, style, language, history) {
        model.setSources(
            wallets, categories, transactions, selectedWalletId, style, language,
            history?.categoryId, history?.range, history?.type ?: "ALL",
            uncategorized = history != null && history.categoryId == null
        )
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    if (!state.ready) {
        CircularProgressIndicator()
    } else {
        TransactionsContent(
            state, groupByCategory && history == null, onGroupingChange, onSelectWallet, onOpen,
            model::shiftMonth, model::setSearch, model::applyFilters,
            history = history, onBack = onBack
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
    onBack: (() -> Unit)? = null
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var collapsed by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissSearch = {
        keyboard?.hide()
        onSearch("")
        searching = false
    }
    BackHandler(enabled = searching && !filterOpen, onBack = dismissSearch)
    if (filterOpen) {
        TransactionFilterSheet(state.filters, state.categories, state.range,
            onDismiss = { filterOpen = false }, onApply = {
                onFilters(it)
                filterOpen = false
            })
    }

    val locale = appLocale()
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
    val activeFilterLabel = tr(if (state.filters.active) R.string.app_filters_active else R.string.app_filters)
    val appendRows: LazyListScope.(List<Transaction>) -> Unit = { rows ->
        items(rows, key = { "transaction:" + it.id }, contentType = { "transaction" }) { row ->
            TransactionRow(row, state.walletById, state.categoryById, state.selectedWalletId, state.style) {
                onOpen(row.id)
            }
        }
    }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item(key = "header") {
            if (history != null) {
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
            } else if (searching) {
                TransactionSearch(state.search, onSearch, dismissSearch)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(R.string.app_transactions), Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { searching = true }) {
                        Icon(Icons.Default.Search, tr(R.string.app_search))
                    }
                    IconButton(onClick = { filterOpen = true }) {
                        BadgedBox(badge = { if (state.filters.active) Badge() }) {
                            Icon(Icons.Default.FilterList, activeFilterLabel)
                        }
                    }
                }
            }
        }
        if (history == null) {
            item(key = "wallet") {
                WalletSelector(null, state.wallets, state.selectedWalletId, onSelectWallet, includeTotal = true)
            }
            item(key = "period") {
                val kind = if (state.filters.customRange == null) CalendarPeriod.MONTH else CalendarPeriod.CUSTOM
                if (kind == CalendarPeriod.CUSTOM) {
                    PeriodNavigation(periodLabel(state.range, kind), null, null)
                } else {
                    PeriodNavigation(periodLabel(state.range, kind), { onShiftMonth(-1) }, { onShiftMonth(1) })
                }
            }
            item(key = "grouping") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(R.string.app_group_by_date, R.string.app_group_by_category).forEachIndexed { index, label ->
                        val category = index == 1
                        SegmentedButton(
                            selected = groupByCategory == category,
                            onClick = { onGroupingChange(category) },
                            shape = SegmentedButtonDefaults.itemShape(index, 2)
                        ) { Text(tr(label), textAlign = TextAlign.Center) }
                    }
                }
            }
        }
        if (state.calculating) {
            item(key = "loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } else if (state.rows.isEmpty()) {
            item(key = "empty") {
                EmptyMessage(tr(R.string.app_no_transactions), tr(R.string.app_add_a_transaction_or_change_the_filters))
            }
        } else if (groupByCategory) {
            state.categoryGroups.forEach { group ->
                val key = group.key.stableKey
                val expanded = key !in collapsed
                item(key = "category:" + key, contentType = "category") {
                    val category = state.categoryById[group.key.categoryId]
                    val isTransfer = group.key.type == LedgerType.TRANSFER
                    val description = tr(if (expanded) R.string.app_expanded else R.string.app_collapsed)
                    Column {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .semantics { stateDescription = description }
                                .clickable(role = Role.Button) {
                                    collapsed = ArrayList(if (expanded) collapsed + key else collapsed - key)
                                }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FinanceIcon(category?.icon ?: if (isTransfer) "transfer" else "more",
                                category?.color ?: 0xFF5E82A3)
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                val title = when {
                                    isTransfer -> tr(R.string.app_transfer)
                                    category != null -> categoryName(category)
                                    else -> tr(R.string.app_uncategorized)
                                }
                                Text(title, style = MaterialTheme.typography.titleSmall)
                                val count = trQuantity(R.plurals.app_transaction_count, group.rows.size)
                                val type = if (group.key.type == LedgerType.EXPENSE) R.string.app_expense
                                    else R.string.app_income
                                Text(if (isTransfer) count else tr(R.string.app_category_group_detail, tr(type), count),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                money(group.total, state.style, locale),
                                color = when (group.key.type) {
                                    LedgerType.EXPENSE -> MaterialTheme.colorScheme.error
                                    LedgerType.INCOME -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null)
                        }
                        HorizontalDivider()
                    }
                }
                if (expanded) appendRows(group.rows)
            }
        } else {
            state.days.forEach { group ->
                item(key = "day:" + group.date, contentType = "day") {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(dateFormat.format(group.date), Modifier.weight(1f).padding(end = 8.dp),
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(money(group.net, state.style, locale), style = MaterialTheme.typography.titleSmall)
                        }
                        HorizontalDivider()
                    }
                }
                appendRows(group.rows)
            }
        }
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

@Composable
fun TransactionRow(
    row: Transaction,
    wallets: Map<String, Wallet>,
    categories: Map<String, Category>,
    selectedWalletId: String?,
    style: String,
    onClick: () -> Unit
) {
    val locale = appLocale()
    val category = categories[row.categoryId]
    val source = wallets[row.sourceWalletId]
    val destination = wallets[row.destinationWalletId]
    val title = if (row.type == LedgerType.TRANSFER) {
        tr(R.string.app_transfer)
    } else category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized)
    val detail = when (row.type) {
        LedgerType.TRANSFER -> if (selectedWalletId == row.destinationWalletId)
            tr(R.string.app_from) + " " + (source?.name ?: "")
        else if (selectedWalletId == row.sourceWalletId)
            tr(R.string.app_to) + " " + (destination?.name ?: "")
        else (source?.name ?: "") + " → " + (destination?.name ?: "")
        LedgerType.INCOME -> destination?.name ?: ""
        else -> source?.name ?: ""
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            FinanceIcon(category?.icon ?: if (row.type == LedgerType.TRANSFER) "transfer" else "more", category?.color ?: 0xFF5E82A3)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(listOfNotNull(row.note.takeIf { it.isNotBlank() }, detail.takeIf { it.isNotBlank() })
                    .joinToString(" • "), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            val transferSign = if (row.type == LedgerType.TRANSFER)
                when (selectedWalletId) {
                    row.sourceWalletId -> "−"
                    row.destinationWalletId -> "+"
                    else -> ""
                } else ""
            if (row.type == LedgerType.TRANSFER) {
                Text(transferSign + money(row.amount, style, locale), color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            } else MoneyText(row.amount, style, row.type, locale = locale)
        }
    }
}
