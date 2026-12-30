package com.lieumanh.fintracking.ui.transactions

import com.lieumanh.fintracking.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.ui.components.AmountField
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DatePickerButton
import com.lieumanh.fintracking.ui.components.DateRange
import com.lieumanh.fintracking.ui.components.DateRangeSaver
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.MoneyText
import com.lieumanh.fintracking.ui.components.PeriodPicker
import com.lieumanh.fintracking.ui.components.SummaryCard
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.formatting.categoryDisplayName
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.LocalLanguage
import com.lieumanh.fintracking.ui.theme.tr
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun TransactionsScreen(
    wallets: List<Wallet>,
    categories: List<Category>,
    transactions: List<Transaction>,
    selectedWalletId: String?,
    initialCategoryId: String?,
    style: String,
    onSelectWallet: (String?) -> Unit,
    onOpen: (String) -> Unit,
    initialRange: DateRange? = null
) {
    val model: TransactionsViewModel = viewModel()
    val language = LocalLanguage.current
    LaunchedEffect(model, wallets, categories, transactions, selectedWalletId,
        style, language, initialCategoryId, initialRange) {
        model.setSources(wallets, categories, transactions, selectedWalletId,
            style, language, initialCategoryId, initialRange)
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    if (!state.ready) {
        CircularProgressIndicator()
    } else {
        TransactionsContent(
            state = state,
            onSelectWallet = onSelectWallet,
            onOpen = onOpen,
            onRange = model::setRange,
            onSearch = model::setSearch,
            onType = model::setType,
            onCategory = model::setCategory
        )
    }
}

@Composable
fun TransactionsContent(
    state: TransactionsUiState,
    onSelectWallet: (String?) -> Unit,
    onOpen: (String) -> Unit,
    onRange: (DateRange) -> Unit,
    onSearch: (String) -> Unit,
    onType: (String) -> Unit,
    onCategory: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val wallets = state.wallets
    val categories = state.categories
    val selectedWalletId = state.selectedWalletId
    val selectedWallet = state.selectedWallet
    val style = state.style
    val range = state.range
    val search = state.search
    val type = state.type
    val categoryId = state.categoryId
    val rows = state.rows
    val grouped = state.grouped
    val totals = state.totals
    val currentBalance = state.currentBalance
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item {
            Text(tr(R.string.app_transactions), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
        }
        item {
            ChoiceField(
                tr(R.string.app_wallet), selectedWallet,
                listOf<Wallet?>(null) + wallets,
                { it?.name ?: tr(R.string.app_total_wallet) },
                { onSelectWallet(it?.id) },
                emptyLabel = tr(R.string.app_total_wallet)
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(15.dp)) {
                    Text(tr(R.string.app_current_balance), style = MaterialTheme.typography.labelMedium)
                    Text(money(currentBalance, style),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { PeriodPicker(range, onRange) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryCard(tr(R.string.app_income), totals.income, style, LedgerType.INCOME, Modifier.weight(1f))
                SummaryCard(tr(R.string.app_expense), totals.expense, style, LedgerType.EXPENSE, Modifier.weight(1f))
            }
        }
        item {
            Text(tr(R.string.app_net_cash_flow) + ": " + money(totals.net, style),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        item {
            OutlinedTextField(
                search, onSearch, modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr(R.string.app_search_note_category_or_wallet)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )
        }
        item {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(listOf("ALL", LedgerType.EXPENSE, LedgerType.INCOME, LedgerType.TRANSFER)) { option ->
                    FilterChip(type == option, onClick = {
                        onType(option)
                    },
                        label = { Text(when (option) {
                            LedgerType.EXPENSE -> tr(R.string.app_expense)
                            LedgerType.INCOME -> tr(R.string.app_income)
                            LedgerType.TRANSFER -> tr(R.string.app_transfer)
                            else -> tr(R.string.app_all)
                        }) })
                }
            }
        }
        if (type != LedgerType.TRANSFER) item {
            val options = categories.filter { type == "ALL" || it.type == type }
            ChoiceField(tr(R.string.app_category_filter),
                options.firstOrNull { it.id == categoryId }, options,
                { categoryName(it) }, { onCategory(it.id) },
                emptyLabel = tr(R.string.app_all_categories))
        }
        if (categoryId != null) item {
            TextButton(onClick = { onCategory(null) }) {
                Text(tr(R.string.app_clear_category_filter))
            }
        }
        if (rows.isEmpty()) item {
            EmptyMessage(tr(R.string.app_no_transactions),
                tr(R.string.app_add_a_transaction_or_change_the_filters))
        }
        grouped.forEach { (date, dayRows) ->
            item(key = "day_$date") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(date.format(DateTimeFormatter.ofPattern("EEE, dd MMM")),
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(money(FinanceMath.totals(dayRows).net, style),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            items(dayRows, key = { it.id }) { row ->
                TransactionRow(row, wallets, categories, selectedWalletId, style) { onOpen(row.id) }
            }
        }
    }
}

@Composable
fun TransactionRow(
    row: Transaction,
    wallets: List<Wallet>,
    categories: List<Category>,
    selectedWalletId: String?,
    style: String,
    onClick: () -> Unit
) {
    val category = categories.firstOrNull { it.id == row.categoryId }
    val source = wallets.firstOrNull { it.id == row.sourceWalletId }
    val destination = wallets.firstOrNull { it.id == row.destinationWalletId }
    val title = if (row.type == LedgerType.TRANSFER) {
        tr(R.string.app_transfer)
    } else categoryName(category)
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
            FinanceIcon(category?.icon ?: "transfer", category?.color ?: 0xFF5E82A3)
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
                Text(transferSign + money(row.amount, style), color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            } else MoneyText(row.amount, style, row.type)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionForm(
    existing: Transaction?,
    duplicate: Boolean,
    wallets: List<Wallet>,
    categories: List<Category>,
    lastWalletId: String?,
    onSave: (Transaction, () -> Unit) -> Unit,
    onAddWallet: () -> Unit,
    onBack: () -> Unit
) {
    val activeWallets = wallets.filter {
        !it.isArchived || (!duplicate &&
            (it.id == existing?.sourceWalletId || it.id == existing?.destinationWalletId))
    }
    val initialWallet = activeWallets.firstOrNull { it.id == lastWalletId }?.id ?: activeWallets.firstOrNull()?.id
    var type by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.type ?: LedgerType.EXPENSE) }
    var amount by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var sourceId by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(if (duplicate) initialWallet else existing?.sourceWalletId ?: initialWallet)
    }
    var destinationId by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(if (duplicate) initialWallet else existing?.destinationWalletId ?: initialWallet)
    }
    LaunchedEffect(initialWallet) {
        if (sourceId == null) sourceId = initialWallet
        if (destinationId == null) destinationId = initialWallet
    }
    var categoryId by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.categoryId) }
    var note by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.note ?: "") }
    var dateMillis by rememberSaveable(existing?.id, duplicate) {
        mutableStateOf(existing?.transactionDate ?: System.currentTimeMillis())
    }
    var error by remember { mutableStateOf(false) }
    var saving by rememberSaveable(existing?.id, duplicate) { mutableStateOf(false) }
    var timeOpen by remember { mutableStateOf(false) }
    val dateTime = Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val timeState = rememberTimePickerState(dateTime.hour, dateTime.minute, is24Hour = true)
    val availableCategories = categories.filter {
        val parentArchived = categories.firstOrNull { parent -> parent.id == it.parentId }?.isArchived == true
        it.type == type && ((!it.isArchived && !parentArchived) ||
            (!duplicate && it.id == existing?.categoryId))
    }
    val pickedCategory = categories.firstOrNull { it.id == categoryId }
    val selectedCategory = pickedCategory?.takeIf { it.type == type }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (duplicate) tr(R.string.app_duplicate_transaction)
            else if (existing == null) tr(R.string.app_add_transaction)
            else tr(R.string.app_edit_transaction),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(LedgerType.EXPENSE, LedgerType.INCOME, LedgerType.TRANSFER).forEach { option ->
                FilterChip(type == option, onClick = {
                    type = option
                    categoryId = null
                    if (option == LedgerType.TRANSFER && sourceId == destinationId) {
                        destinationId = activeWallets.firstOrNull { it.id != sourceId }?.id
                    }
                },
                    label = { Text(when (option) {
                        LedgerType.EXPENSE -> tr(R.string.app_expense)
                        LedgerType.INCOME -> tr(R.string.app_income)
                        else -> tr(R.string.app_transfer)
                    }) })
            }
        }
        AmountField(amount, { amount = it }, tr(R.string.app_amount), autoFocus = true)
        if (activeWallets.isEmpty()) {
            EmptyMessage(tr(R.string.app_a_wallet_is_required),
                tr(R.string.app_create_a_wallet_before_adding_a_transaction))
            Button(onClick = onAddWallet) { Text(tr(R.string.app_add_wallet)) }
        } else {
            if (type == LedgerType.EXPENSE || type == LedgerType.TRANSFER) {
                ChoiceField(tr(R.string.app_from_wallet), activeWallets.firstOrNull { it.id == sourceId },
                    activeWallets, { it.name }, {
                        sourceId = it.id
                        if (type == LedgerType.TRANSFER && destinationId == it.id) {
                            destinationId = activeWallets.firstOrNull { wallet -> wallet.id != it.id }?.id
                        }
                    })
            }
            if (type == LedgerType.INCOME || type == LedgerType.TRANSFER) {
                val destinations = if (type == LedgerType.TRANSFER)
                    activeWallets.filter { it.id != sourceId } else activeWallets
                ChoiceField(tr(R.string.app_to_wallet), destinations.firstOrNull { it.id == destinationId },
                    destinations, { it.name }, { destinationId = it.id })
            }
            if (type != LedgerType.TRANSFER) {
                ChoiceField(tr(R.string.app_category), selectedCategory,
                    availableCategories, { categoryName(it) }, { categoryId = it.id })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerButton(dateTime.toLocalDate().toString(), dateTime.toLocalDate(), { date ->
                dateMillis = LocalDateTime.of(date, dateTime.toLocalTime()).atZone(ZoneId.systemDefault())
                    .toInstant().toEpochMilli()
            }, Modifier.weight(1f))
            OutlinedButton(onClick = { timeOpen = true }, modifier = Modifier.weight(1f)) {
                Text(dateTime.format(DateTimeFormatter.ofPattern("HH:mm")))
            }
        }
        OutlinedTextField(note, { note = it }, label = { Text(tr(R.string.app_note_optional)) },
            modifier = Modifier.fillMaxWidth(), maxLines = 3)
        if (error) Text(tr(R.string.app_check_the_amount_wallet_and_category),
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(tr(R.string.app_cancel)) }
            Button(onClick = {
                if (saving) return@Button
                val value = amount.toLongOrNull()
                val valid = value != null && value > 0 && when (type) {
                    LedgerType.EXPENSE -> sourceId != null && selectedCategory?.type == LedgerType.EXPENSE
                    LedgerType.INCOME -> destinationId != null && selectedCategory?.type == LedgerType.INCOME
                    else -> sourceId != null && destinationId != null && sourceId != destinationId
                }
                if (!valid) error = true
                else {
                    val now = System.currentTimeMillis()
                    saving = true
                    onSave(Transaction(
                        id = if (duplicate) UUID.randomUUID().toString() else existing?.id ?: UUID.randomUUID().toString(),
                        type = type, amount = value,
                        sourceWalletId = if (type == LedgerType.INCOME) null else sourceId,
                        destinationWalletId = if (type == LedgerType.EXPENSE) null else destinationId,
                        categoryId = if (type == LedgerType.TRANSFER) null else categoryId,
                        note = note, transactionDate = dateMillis,
                        createdAt = if (duplicate) now else existing?.createdAt ?: now, updatedAt = now
                    )) {
                        saving = false
                        error = true
                    }
                }
            }, modifier = Modifier.weight(1f), enabled = activeWallets.isNotEmpty() && !saving) {
                Text(tr(R.string.app_save))
            }
        }
    }
    if (timeOpen) AlertDialog(
        onDismissRequest = { timeOpen = false },
        title = { Text(tr(R.string.app_select_time)) },
        text = { TimePicker(state = timeState) },
        confirmButton = { TextButton(onClick = {
            dateMillis = LocalDateTime.of(dateTime.toLocalDate(), java.time.LocalTime.of(timeState.hour, timeState.minute))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            timeOpen = false
        }) { Text(tr(R.string.app_ok)) } },
        dismissButton = { TextButton(onClick = { timeOpen = false }) { Text(tr(R.string.app_cancel)) } }
    )
}

@Composable
fun TransactionDetails(
    transaction: Transaction,
    wallets: List<Wallet>,
    categories: List<Category>,
    style: String,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val category = categories.firstOrNull { it.id == transaction.categoryId }
    val source = wallets.firstOrNull { it.id == transaction.sourceWalletId }
    val destination = wallets.firstOrNull { it.id == transaction.destinationWalletId }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tr(R.string.app_transaction_details),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FinanceIcon(category?.icon ?: "transfer", category?.color ?: 0xFF5E82A3)
        Text(if (transaction.type == LedgerType.TRANSFER) tr(R.string.app_transfer)
            else categoryName(category), style = MaterialTheme.typography.titleLarge)
        MoneyText(transaction.amount, style, transaction.type)
        Text(Instant.ofEpochMilli(transaction.transactionDate).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")))
        if (source != null) Text(tr(R.string.app_from) + ": " + source.name)
        if (destination != null) Text(tr(R.string.app_to) + ": " + destination.name)
        if (transaction.note.isNotBlank()) Text(transaction.note)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Text(tr(R.string.app_edit))
            }
            if (transaction.type != LedgerType.TRANSFER) OutlinedButton(onClick = onDuplicate) {
                Icon(Icons.Default.ContentCopy, contentDescription = null)
                Text(tr(R.string.app_duplicate))
            }
            OutlinedButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Text(tr(R.string.app_delete))
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr(R.string.app_delete_transaction)) },
        text = { Text(tr(R.string.app_balances_and_reports_will_update)) },
        confirmButton = { Button(onClick = { confirmDelete = false; onDelete() }) { Text(tr(R.string.app_delete)) } },
        dismissButton = { OutlinedButton(onClick = { confirmDelete = false }) { Text(tr(R.string.app_cancel)) } }
    )
}
