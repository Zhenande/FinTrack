package com.lieumanh.fintracking.ui.wallets

import com.lieumanh.fintracking.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.ui.components.AmountInputState
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.components.vndCurrencyLabel
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigInteger
import java.util.UUID

private val walletTypes = listOf("CASH", "BANK", "CREDIT", "EWALLET", "OTHER")
private val palette = listOf(0xFF219653, 0xFF5E82A3, 0xFF936EC0, 0xFFE29B42, 0xFFD77979)

@Composable
fun walletTypeName(type: String): String = when (type) {
    "CASH" -> tr(R.string.app_cash)
    "BANK" -> tr(R.string.app_bank_account)
    "CREDIT" -> tr(R.string.app_credit_card)
    "EWALLET" -> tr(R.string.app_e_wallet)
    else -> tr(R.string.app_other)
}

private fun walletIcon(type: String) = when (type) {
    "BANK" -> "bank"
    "CREDIT" -> "credit"
    "CASH", "EWALLET" -> "wallet"
    else -> "spark"
}

@Composable
fun WalletsScreen(
    wallets: List<Wallet>,
    transactions: List<Transaction>,
    style: String,
    archived: Boolean,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onOpen: (String) -> Unit,
    onUpdate: (Wallet) -> Unit,
    onMove: (Wallet, Int) -> Unit
) {
    val shown = remember(wallets, archived) {
        wallets.filter { it.isArchived == archived }.sortedBy { it.sortOrder }
    }
    val balances = remember(wallets, transactions) {
        wallets.associate { it.id to FinanceMath.balance(it, transactions) }
    }
    val totalBalance = remember(wallets, transactions) {
        FinanceMath.totalBalance(wallets, transactions)
    }
    var confirmArchive by remember { mutableStateOf<Wallet?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(if (archived) tr(R.string.app_archived_wallets) else tr(R.string.app_wallets),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (!archived) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(tr(R.string.app_total_wallet), style = MaterialTheme.typography.titleMedium)
                        Text(money(totalBalance, style),
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(tr(R.string.app_included_wallets_including_credit_card_debt),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (shown.isEmpty()) item {
            EmptyMessage(
                if (archived) tr(R.string.app_no_archived_wallets)
                else tr(R.string.app_create_your_first_wallet),
                tr(R.string.app_your_balances_are_calculated_from_transactions)
            )
        }
        items(shown, key = { it.id }) { wallet ->
            val balance = balances.getValue(wallet.id)
            Card(
                modifier = Modifier.fillMaxWidth().clickable { if (!archived) onOpen(wallet.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FinanceIcon(wallet.icon, wallet.color)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(wallet.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(walletTypeName(wallet.type), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(money(balance, style), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                    if (wallet.type == "CREDIT") {
                        val outstanding = BigInteger.valueOf(balance).negate().max(BigInteger.ZERO)
                        Text(
                            tr(R.string.app_outstanding) + ": " + money(outstanding, style) +
                                (wallet.creditLimit?.let {
                                    "  •  " + tr(R.string.app_available) + ": " +
                                        money(BigInteger.valueOf(it).subtract(outstanding), style)
                                } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!archived) {
                            Text(tr(R.string.app_include_in_total), style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f))
                            Switch(wallet.includeInTotal, onCheckedChange = {
                                onUpdate(wallet.copy(includeInTotal = it))
                            })
                        } else Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onMove(wallet, -1) }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = tr(R.string.app_move_up))
                        }
                        IconButton(onClick = { onMove(wallet, 1) }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = tr(R.string.app_move_down))
                        }
                        if (!archived) {
                            IconButton(onClick = { onEdit(wallet.id) }) {
                                Icon(Icons.Default.Edit, contentDescription = tr(R.string.app_edit))
                            }
                        }
                        IconButton(onClick = {
                            if (archived) onUpdate(wallet.copy(isArchived = false))
                            else confirmArchive = wallet
                        }) {
                            Icon(if (archived) Icons.Default.Unarchive else Icons.Default.Archive,
                                contentDescription = if (archived) tr(R.string.app_restore) else tr(R.string.app_archive))
                        }
                    }
                }
            }
        }
        if (!archived) item {
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(tr(R.string.app_add_wallet), modifier = Modifier.padding(start = 7.dp))
            }
        }
    }
    confirmArchive?.let { wallet ->
        AlertDialog(
            onDismissRequest = { confirmArchive = null },
            title = { Text(tr(R.string.app_archive_wallet)) },
            text = { Text(tr(R.string.app_its_transactions_will_stay_in_history_and_reports)) },
            confirmButton = {
                Button(onClick = { onUpdate(wallet.copy(isArchived = true)); confirmArchive = null }) {
                    Text(tr(R.string.app_archive))
                }
            },
            dismissButton = { OutlinedButton(onClick = { confirmArchive = null }) { Text(tr(R.string.app_cancel)) } }
        )
    }
}

@Composable
fun WalletForm(
    existing: Wallet?,
    count: Int,
    onSave: (Wallet, Boolean, () -> Unit) -> Unit,
    onBack: () -> Unit,
    currencyStyle: String,
    modifier: Modifier = Modifier,
    shortcutSelected: Boolean = false,
) {
    var showShortcut by rememberSaveable(existing?.id) { mutableStateOf(shortcutSelected) }
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: "CASH") }
    val opening = rememberAmountInputState(existing?.id, initialText = existing?.initialBalance?.toString() ?: "0")
    val limit = rememberAmountInputState(
        existing?.id, initialText = existing?.creditLimit?.toString().orEmpty(), optional = true, positiveOnly = true,
    )
    val formatter = rememberAmountFormatter()
    val currencyLabel = vndCurrencyLabel(currencyStyle)
    var activeAmount by remember { mutableStateOf<AmountInputState?>(null) }
    var include by rememberSaveable(existing?.id) { mutableStateOf(existing?.includeInTotal ?: true) }
    var color by rememberSaveable(existing?.id) { mutableStateOf(existing?.color ?: palette[count % palette.size]) }
    var error by remember { mutableStateOf(false) }
    val walletId = rememberSaveable(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    val createdAt = rememberSaveable(existing?.id) { existing?.createdAt ?: System.currentTimeMillis() }
    var saving by remember { mutableStateOf(false) }
    CalculatorForm(activeAmount, formatter, modifier) {
        Text(if (existing == null) tr(R.string.app_new_wallet) else tr(R.string.app_edit_wallet),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text(tr(R.string.app_wallet_name)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        ChoiceField(tr(R.string.app_wallet_type), type, walletTypes, { walletTypeName(it) }, {
            type = it
            if (it != "CREDIT" && activeAmount === limit) {
                limit.keyboardRequested = false
                activeAmount = null
            }
        })
        AmountTextField(opening, formatter, tr(R.string.app_initial_balance), currencyLabel, onFocus = { focused ->
            if (focused) activeAmount = opening else if (activeAmount === opening) activeAmount = null
        })
        if (type == "CREDIT") {
            AmountTextField(limit, formatter, tr(R.string.app_credit_limit_optional), currencyLabel, onFocus = { focused ->
                if (focused) activeAmount = limit else if (activeAmount === limit) activeAmount = null
            })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(include, onCheckedChange = { include = it })
            Text(tr(R.string.app_include_in_total_wallet))
        }
        if (existing?.isArchived != true) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = showShortcut, role = Role.Checkbox, onValueChange = { showShortcut = it }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(showShortcut, onCheckedChange = null)
                Text(tr(R.string.quick_wallet_toggle), Modifier.padding(start = 8.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEach { swatch ->
                FilterChip(selected = color == swatch, onClick = { color = swatch },
                    label = { Text("●", color = Color(swatch)) })
            }
        }
        if (error) Text(tr(R.string.app_enter_a_name_and_valid_amounts),
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(tr(R.string.app_cancel)) }
            Button(onClick = {
                val balance = opening.confirm()?.value?.longValueExact()
                if (balance == null) {
                    opening.focusRequester.requestFocus()
                    return@Button
                }
                val credit = if (type == "CREDIT") {
                    val confirmed = limit.confirm()
                    if (confirmed == null) {
                        limit.focusRequester.requestFocus()
                        return@Button
                    }
                    confirmed.value?.longValueExact()
                } else null
                if (name.isBlank()) {
                    error = true
                } else {
                    saving = true
                    onSave(Wallet(
                        id = walletId, name = name.trim(),
                        type = type, icon = walletIcon(type), color = color, initialBalance = balance,
                        creditLimit = credit,
                        includeInTotal = include, sortOrder = existing?.sortOrder ?: count,
                        isArchived = existing?.isArchived ?: false,
                        createdAt = createdAt, updatedAt = System.currentTimeMillis()
                    ), showShortcut) { saving = false }
                }
            }, modifier = Modifier.weight(1f), enabled = !saving) { Text(tr(R.string.app_save)) }
        }
    }
}
