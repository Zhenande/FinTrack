package com.lieumanh.fintracking.ui.transactions

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.financeIcon
import com.lieumanh.fintracking.ui.components.moneyMagnitude
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.FinTheme
import com.lieumanh.fintracking.ui.theme.StitchTheme
import com.lieumanh.fintracking.ui.theme.TransferBlue
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun TransactionDetails(
    transaction: Transaction,
    wallets: List<Wallet>,
    categories: List<Category>,
    currencyStyle: String,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable(transaction.id) { mutableStateOf(false) }
    val category = categories.firstOrNull { it.id == transaction.categoryId }
    val source = wallets.firstOrNull { it.id == transaction.sourceWalletId }
    val destination = wallets.firstOrNull { it.id == transaction.destinationWalletId }
    val isTransfer = transaction.type == LedgerType.TRANSFER

    StitchTheme {
        val colors = MaterialTheme.colorScheme
        BoxWithConstraints(
            modifier = modifier.fillMaxSize().background(colors.surface),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 448.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    TransactionDetailsHeader(onBack)
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TransactionSummary(transaction, category, currencyStyle)
                        TransactionMetadata(transaction, category, source, destination)
                    }
                }
                TransactionActions(
                    onEdit = onEdit,
                    onDuplicate = if (isTransfer) null else onDuplicate,
                    onDelete = { confirmDelete = true },
                    modifier = Modifier.padding(top = 32.dp),
                )
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr(R.string.app_delete_transaction)) },
        text = { Text(tr(R.string.app_balances_and_reports_will_update)) },
        confirmButton = {
            Button(onClick = {
                confirmDelete = false
                onDelete()
            }) { Text(tr(R.string.app_delete)) }
        },
        dismissButton = {
            OutlinedButton(onClick = { confirmDelete = false }) { Text(tr(R.string.app_cancel)) }
        },
    )
}

@Composable
private fun TransactionDetailsHeader(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(onClick = onBack) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(colors.surfaceContainerLowest, CircleShape)
                    .border(1.dp, colors.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = tr(R.string.app_back),
                    modifier = Modifier.size(18.dp),
                    tint = colors.onSurface,
                )
            }
        }
        Text(
            tr(R.string.app_transaction_details),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
        )
    }
}

@Composable
private fun TransactionSummary(transaction: Transaction, category: Category?, currencyStyle: String) {
    val colors = MaterialTheme.colorScheme
    val isTransfer = transaction.type == LedgerType.TRANSFER
    val isExpense = transaction.type == LedgerType.EXPENSE
    val typeLabel = tr(when (transaction.type) {
        LedgerType.EXPENSE -> R.string.app_expense
        LedgerType.INCOME -> R.string.app_income
        else -> R.string.app_transfer
    })
    val badgeColor = when {
        isExpense -> colors.errorContainer
        isTransfer -> colors.surfaceContainerHigh
        else -> colors.secondaryContainer
    }
    val badgeContent = when {
        isExpense -> colors.onErrorContainer
        isTransfer -> colors.onSurfaceVariant
        else -> colors.onSecondaryContainer
    }
    val directionIcon = when {
        isExpense -> Icons.Outlined.ArrowUpward
        isTransfer -> Icons.Outlined.SwapHoriz
        else -> Icons.Outlined.ArrowDownward
    }
    val amountColor = when {
        isExpense -> colors.error
        isTransfer -> TransferBlue
        else -> colors.primary
    }
    val sign = when {
        isExpense -> "−"
        isTransfer -> ""
        else -> "+"
    }
    val categoryIcon = when (category?.icon) {
        "cart" -> Icons.Outlined.ShoppingCart
        null -> if (isTransfer) Icons.Outlined.SwapHoriz else Icons.Outlined.Category
        else -> financeIcon(category.icon, Icons.Outlined.Category)
    }

    TransactionDetailsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(56.dp).background(colors.secondaryContainer, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(categoryIcon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isTransfer || category == null) typeLabel else categoryName(category),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.background(badgeColor, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(directionIcon, contentDescription = null, tint = badgeContent, modifier = Modifier.size(12.dp))
                    Text(typeLabel, style = MaterialTheme.typography.labelMedium, color = badgeContent)
                }
            }
            Text(
                text = sign + moneyMagnitude(transaction.amount, currencyStyle),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                color = amountColor,
            )
        }
    }
}

@Composable
private fun TransactionMetadata(transaction: Transaction, category: Category?, source: Wallet?, destination: Wallet?) {
    val locale = appLocale()
    val zone = ZoneId.systemDefault()
    val dateTime = remember(transaction.transactionDate, locale, zone) {
        Instant.ofEpochMilli(transaction.transactionDate).atZone(zone)
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", locale))
    }
    val divider = MaterialTheme.colorScheme.outlineVariant
    TransactionDetailsCard {
        TransactionMetadataRow(Icons.Outlined.CalendarToday, tr(R.string.transaction_detail_date_time), dateTime)
        if (source != null) {
            HorizontalDivider(color = divider)
            val label = if (transaction.type == LedgerType.TRANSFER) R.string.app_from_wallet
                else R.string.transaction_detail_payment_account
            TransactionMetadataRow(Icons.Outlined.AccountBalanceWallet, tr(label), source.name)
        }
        if (destination != null) {
            HorizontalDivider(color = divider)
            TransactionMetadataRow(Icons.Outlined.AccountBalanceWallet, tr(R.string.app_to_wallet), destination.name)
        }
        if (category != null) {
            HorizontalDivider(color = divider)
            TransactionMetadataRow(Icons.Outlined.Category, tr(R.string.app_category), categoryName(category))
        }
        if (transaction.note.isNotBlank()) {
            HorizontalDivider(color = divider)
            TransactionMetadataRow(Icons.AutoMirrored.Outlined.Notes, tr(R.string.transaction_detail_note), transaction.note)
        }
    }
}

@Composable
private fun TransactionDetailsCard(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = colors.surfaceContainerLowest,
            contentColor = colors.onSurface,
        ),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) { content() }
}

@Composable
private fun TransactionMetadataRow(icon: ImageVector, label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).background(colors.surfaceContainerLow, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun TransactionActions(
    onEdit: () -> Unit,
    onDuplicate: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onEdit, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                TransactionActionLabel(Icons.Outlined.Edit, tr(R.string.app_edit))
            }
            if (onDuplicate != null) {
                OutlinedButton(
                    onClick = onDuplicate,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surfaceContainerLowest,
                        contentColor = colors.onSurface,
                    ),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    TransactionActionLabel(Icons.Outlined.ContentCopy, tr(R.string.app_duplicate))
                }
            }
        }
        Button(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.errorContainer,
                contentColor = colors.onErrorContainer,
            ),
        ) {
            TransactionActionLabel(Icons.Outlined.Delete, tr(R.string.app_delete))
        }
    }
}

@Composable
private fun TransactionActionLabel(icon: ImageVector, label: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(8.dp))
    Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

@Preview(name = "Expense", widthDp = 390, heightDp = 820)
@Preview(name = "Expense, dark and large text", widthDp = 360, heightDp = 780, fontScale = 1.6f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun TransactionDetailsPreview() {
    val cash = Wallet("cash", "Cash", "CASH", "wallet", 0xFF219653, 0, null, true, 0, false, 0, 0)
    val groceries = Category(
        "groceries", "Groceries", LedgerType.EXPENSE, null, "cart", 0xFF219653, 0, false, "groceries", 0, 0,
    )
    FinTheme(AppSettings(language = "EN")) {
        TransactionDetails(
            transaction = Transaction(
                id = "expense",
                type = LedgerType.EXPENSE,
                amount = 620_000,
                sourceWalletId = cash.id,
                destinationWalletId = null,
                categoryId = groceries.id,
                note = "Groceries",
                transactionDate = Instant.parse("2026-12-30T05:00:00Z").toEpochMilli(),
                createdAt = 0,
                updatedAt = 0,
            ),
            wallets = listOf(cash),
            categories = listOf(groceries),
            currencyStyle = "SYMBOL",
            onEdit = {},
            onDuplicate = {},
            onDelete = {},
            onBack = {},
        )
    }
}
