package com.lieumanh.fintracking.ui.wallets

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
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.ui.components.AmountField
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.tr
import java.util.UUID

private val walletTypes = listOf("CASH", "BANK", "CREDIT", "EWALLET", "OTHER")
private val palette = listOf(0xFF219653, 0xFF5E82A3, 0xFF936EC0, 0xFFE29B42, 0xFFD77979)

@Composable
fun walletTypeName(type: String): String = when (type) {
    "CASH" -> tr("Cash", "Tiền mặt")
    "BANK" -> tr("Bank account", "Tài khoản ngân hàng")
    "CREDIT" -> tr("Credit card", "Thẻ tín dụng")
    "EWALLET" -> tr("E-wallet", "Ví điện tử")
    else -> tr("Other", "Khác")
}

private fun walletIcon(type: String) = when (type) {
    "BANK" -> "bank"
    "CREDIT" -> "credit"
    "CASH", "EWALLET" -> "wallet"
    else -> "spark"
}

@Composable
fun WalletsScreen(
    wallets: List<WalletEntity>,
    transactions: List<TransactionEntity>,
    style: String,
    archived: Boolean,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onOpen: (String) -> Unit,
    onUpdate: (WalletEntity) -> Unit,
    onMove: (WalletEntity, Int) -> Unit
) {
    val shown = wallets.filter { it.isArchived == archived }.sortedBy { it.sortOrder }
    var confirmArchive by remember { mutableStateOf<WalletEntity?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(if (archived) tr("Archived wallets", "Ví đã lưu trữ") else tr("Wallets", "Ví"),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (!archived) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(tr("Total Wallet", "Tổng ví"), style = MaterialTheme.typography.titleMedium)
                        Text(money(FinanceMath.totalBalance(wallets, transactions), style),
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(tr("Included wallets, including credit card debt", "Các ví được tính, gồm cả nợ thẻ"),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (shown.isEmpty()) item {
            EmptyMessage(
                if (archived) tr("No archived wallets", "Không có ví đã lưu trữ")
                else tr("Create your first wallet", "Tạo ví đầu tiên"),
                tr("Your balances are calculated from transactions.", "Số dư được tính từ các giao dịch.")
            )
        }
        items(shown, key = { it.id }) { wallet ->
            val balance = FinanceMath.balance(wallet, transactions)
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
                        Text(
                            tr("Outstanding", "Dư nợ") + ": " + money((-balance).coerceAtLeast(0), style) +
                                (wallet.creditLimit?.let {
                                    "  •  " + tr("Available", "Khả dụng") + ": " + money(it - (-balance).coerceAtLeast(0), style)
                                } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!archived) {
                            Text(tr("Include in Total", "Tính vào Tổng ví"), style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f))
                            Switch(wallet.includeInTotal, onCheckedChange = {
                                onUpdate(wallet.copy(includeInTotal = it))
                            })
                        } else Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onMove(wallet, -1) }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = tr("Move up", "Lên"))
                        }
                        IconButton(onClick = { onMove(wallet, 1) }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = tr("Move down", "Xuống"))
                        }
                        if (!archived) {
                            IconButton(onClick = { onEdit(wallet.id) }) {
                                Icon(Icons.Default.Edit, contentDescription = tr("Edit", "Sửa"))
                            }
                        }
                        IconButton(onClick = {
                            if (archived) onUpdate(wallet.copy(isArchived = false))
                            else confirmArchive = wallet
                        }) {
                            Icon(if (archived) Icons.Default.Unarchive else Icons.Default.Archive,
                                contentDescription = if (archived) tr("Restore", "Khôi phục") else tr("Archive", "Lưu trữ"))
                        }
                    }
                }
            }
        }
        if (!archived) item {
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(tr("Add wallet", "Thêm ví"), modifier = Modifier.padding(start = 7.dp))
            }
        }
    }
    confirmArchive?.let { wallet ->
        AlertDialog(
            onDismissRequest = { confirmArchive = null },
            title = { Text(tr("Archive wallet?", "Lưu trữ ví?")) },
            text = { Text(tr("Its transactions will stay in history and reports.", "Giao dịch vẫn còn trong lịch sử và báo cáo.")) },
            confirmButton = {
                Button(onClick = { onUpdate(wallet.copy(isArchived = true)); confirmArchive = null }) {
                    Text(tr("Archive", "Lưu trữ"))
                }
            },
            dismissButton = { OutlinedButton(onClick = { confirmArchive = null }) { Text(tr("Cancel", "Hủy")) } }
        )
    }
}

@Composable
fun WalletForm(
    existing: WalletEntity?,
    count: Int,
    onSave: (WalletEntity) -> Unit,
    onBack: () -> Unit
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: "CASH") }
    var opening by rememberSaveable(existing?.id) { mutableStateOf(existing?.initialBalance?.toString() ?: "0") }
    var limit by rememberSaveable(existing?.id) { mutableStateOf(existing?.creditLimit?.toString() ?: "") }
    var include by rememberSaveable(existing?.id) { mutableStateOf(existing?.includeInTotal ?: true) }
    var color by rememberSaveable(existing?.id) { mutableStateOf(existing?.color ?: palette[count % palette.size]) }
    var error by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (existing == null) tr("New wallet", "Ví mới") else tr("Edit wallet", "Sửa ví"),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text(tr("Wallet name", "Tên ví")) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        ChoiceField(tr("Wallet type", "Loại ví"), type, walletTypes, { walletTypeName(it) }, { type = it })
        OutlinedTextField(
            opening,
            { input -> opening = input.filterIndexed { index, char -> char.isDigit() || (index == 0 && char == '-') }.take(19) },
            label = { Text(tr("Initial balance", "Số dư ban đầu")) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (type == "CREDIT") AmountField(limit, { limit = it }, tr("Credit limit (optional)", "Hạn mức (tùy chọn)"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(include, onCheckedChange = { include = it })
            Text(tr("Include in Total Wallet", "Tính vào Tổng ví"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEach { swatch ->
                FilterChip(selected = color == swatch, onClick = { color = swatch },
                    label = { Text("●", color = Color(swatch)) })
            }
        }
        if (error) Text(tr("Enter a name and valid amounts.", "Nhập tên và số tiền hợp lệ."),
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(tr("Cancel", "Hủy")) }
            Button(onClick = {
                val balance = opening.toLongOrNull()
                val credit = if (limit.isBlank()) null else limit.toLongOrNull()
                if (name.isBlank() || balance == null || (limit.isNotBlank() && credit == null)) {
                    error = true
                } else {
                    onSave(WalletEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(), name = name.trim(),
                        type = type, icon = walletIcon(type), color = color, initialBalance = balance,
                        creditLimit = if (type == "CREDIT") credit else null,
                        includeInTotal = include, sortOrder = existing?.sortOrder ?: count,
                        isArchived = existing?.isArchived ?: false,
                        createdAt = existing?.createdAt ?: now, updatedAt = now
                    ))
                }
            }, modifier = Modifier.weight(1f)) { Text(tr("Save", "Lưu")) }
        }
    }
}
