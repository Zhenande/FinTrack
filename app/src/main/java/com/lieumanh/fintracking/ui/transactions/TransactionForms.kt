package com.lieumanh.fintracking.ui.transactions

import com.lieumanh.fintracking.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.font.FontWeight
import com.lieumanh.fintracking.ui.components.EmptyMessage
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.activeCategories
import com.lieumanh.fintracking.domain.model.inCategoryHierarchyOrder
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.AmountInputState
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.components.vndCurrencyLabel
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.DatePickerButton
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.tr
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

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
    onBack: () -> Unit,
    currencyStyle: String,
    modifier: Modifier = Modifier,
    onAddCategory: ((String) -> Unit)? = null,
    addedCategoryId: String? = null,
    onCategoryResultHandled: () -> Unit = {},
) {
    val activeWallets = wallets.filter {
        !it.isArchived || (!duplicate &&
            (it.id == existing?.sourceWalletId || it.id == existing?.destinationWalletId))
    }
    val initialWallet = activeWallets.firstOrNull { it.id == lastWalletId }?.id ?: activeWallets.firstOrNull()?.id
    var type by rememberSaveable(existing?.id, duplicate) { mutableStateOf(existing?.type ?: LedgerType.EXPENSE) }
    val amount = rememberAmountInputState(
        existing?.id, duplicate, initialText = existing?.amount?.toString().orEmpty(),
        positiveOnly = true, autoFocus = true,
    )
    val formatter = rememberAmountFormatter()
    var activeAmount by remember { mutableStateOf<AmountInputState?>(null) }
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
    val availableCategories = remember(categories, type, existing?.categoryId, duplicate) {
        val activeIds = categories.activeCategories().mapTo(HashSet()) { it.id }
        categories.filter {
            it.type == type && (it.id in activeIds || (!duplicate && it.id == existing?.categoryId))
        }.inCategoryHierarchyOrder()
    }
    val selectedCategory = availableCategories.firstOrNull { it.id == categoryId }
    LaunchedEffect(addedCategoryId, availableCategories) {
        val id = addedCategoryId ?: return@LaunchedEffect
        if (availableCategories.any { it.id == id }) {
            categoryId = id
            onCategoryResultHandled()
        }
    }
    CalculatorForm(activeAmount, formatter, modifier) {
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
        AmountTextField(
            amount, formatter, tr(R.string.app_amount), vndCurrencyLabel(currencyStyle),
            onFocus = { focused -> activeAmount = if (focused) amount else null },
        )
        if (activeWallets.isEmpty()) {
            EmptyMessage(tr(R.string.app_a_wallet_is_required),
                tr(R.string.app_create_a_wallet_before_adding_a_transaction))
            Button(onClick = onAddWallet) { Text(tr(R.string.app_add_wallet)) }
        } else {
            if (type == LedgerType.EXPENSE || type == LedgerType.TRANSFER) {
                WalletSelector(tr(R.string.app_from_wallet), activeWallets, sourceId, { id ->
                    sourceId = id
                    if (type == LedgerType.TRANSFER && destinationId == id) {
                        destinationId = activeWallets.firstOrNull { it.id != id }?.id
                    }
                })
            }
            if (type == LedgerType.INCOME || type == LedgerType.TRANSFER) {
                val destinations = if (type == LedgerType.TRANSFER)
                    activeWallets.filter { it.id != sourceId } else activeWallets
                WalletSelector(tr(R.string.app_to_wallet), destinations, destinationId, { destinationId = it })
            }
            if (type != LedgerType.TRANSFER) {
                ChoiceField(tr(R.string.app_category), selectedCategory,
                    availableCategories, { categoryName(it) }, { categoryId = it.id })
            }
        }
        if (type != LedgerType.TRANSFER && onAddCategory != null) {
            if (availableCategories.isEmpty()) {
                Text(tr(R.string.category_empty_transaction), style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = { onAddCategory(type) }) { Text(tr(R.string.app_add_category)) }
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
                val value = amount.confirm()?.value?.longValueExact()
                if (value == null) {
                    amount.focusRequester.requestFocus()
                    return@Button
                }
                val valid = when (type) {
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
