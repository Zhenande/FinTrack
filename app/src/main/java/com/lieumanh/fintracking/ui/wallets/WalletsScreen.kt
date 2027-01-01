package com.lieumanh.fintracking.ui.wallets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.components.AmountInputState
import com.lieumanh.fintracking.ui.components.AmountTextField
import com.lieumanh.fintracking.ui.components.CalculatorForm
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.WalletOptionIcon
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.rememberAmountFormatter
import com.lieumanh.fintracking.ui.components.rememberAmountInputState
import com.lieumanh.fintracking.ui.components.vndCurrencyLabel
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigInteger
import java.util.Locale
import java.util.UUID

private val WalletCardShape = RoundedCornerShape(20.dp)
private val WalletBalanceGreen = Color(0xFF00543D)
private val WalletBalanceLabel = Color(0xFFBDF1D8)
private val WalletActionSize = 48.dp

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
    val locale = appLocale()
    val shown = remember(wallets, archived) {
        wallets.filter { it.isArchived == archived }.sortedBy { it.sortOrder }
    }
    val balances = remember(shown, transactions) {
        shown.associate { it.id to FinanceMath.balance(it, transactions) }
    }
    var archiveId by rememberSaveable { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    tr(if (archived) R.string.app_archived_wallets else R.string.app_wallets),
                    Modifier.semantics { heading() },
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!archived) {
                item {
                    val totalBalance = remember(wallets, transactions) {
                        FinanceMath.totalBalance(wallets, transactions)
                    }
                    WalletBalanceCard(money(totalBalance, style, locale))
                }
            }
            if (shown.isEmpty()) {
                item {
                    EmptyMessage(
                        tr(if (archived) R.string.app_no_archived_wallets else R.string.app_create_your_first_wallet),
                        tr(R.string.app_your_balances_are_calculated_from_transactions)
                    )
                }
            }
            itemsIndexed(shown, key = { _, wallet -> wallet.id }) { index, wallet ->
                WalletOverviewCard(
                    wallet = wallet,
                    balance = balances.getValue(wallet.id),
                    style = style,
                    locale = locale,
                    canMoveUp = index > 0,
                    canMoveDown = index < shown.lastIndex,
                    onOpen = { onOpen(wallet.id) },
                    onEdit = { onEdit(wallet.id) },
                    onInclude = { onUpdate(wallet.copy(includeInTotal = it)) },
                    onMove = { onMove(wallet, it) },
                    onArchiveOrRestore = {
                        if (archived) onUpdate(wallet.copy(isArchived = false)) else archiveId = wallet.id
                    }
                )
            }
            if (!archived) {
                item {
                    Button(
                        onClick = onAdd,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WalletBalanceGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(R.string.app_add_wallet))
                    }
                }
            }
        }
    }
    wallets.firstOrNull { it.id == archiveId && !it.isArchived }?.let { wallet ->
        AlertDialog(
            onDismissRequest = { archiveId = null },
            title = { Text(tr(R.string.app_archive_wallet)) },
            text = { Text(tr(R.string.app_its_transactions_will_stay_in_history_and_reports)) },
            confirmButton = {
                Button(onClick = {
                    onUpdate(wallet.copy(isArchived = true))
                    archiveId = null
                }) {
                    Text(tr(R.string.app_archive))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { archiveId = null }) { Text(tr(R.string.app_cancel)) }
            }
        )
    }
}

@Composable
private fun WalletBalanceCard(amount: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = WalletBalanceGreen,
        contentColor = Color.White,
        shape = WalletCardShape
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                tr(R.string.wallet_total_balance),
                color = WalletBalanceLabel,
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                amount,
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold
            )
            Text(
                tr(R.string.app_included_wallets_including_credit_card_debt),
                color = WalletBalanceLabel,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletOverviewCard(
    wallet: Wallet,
    balance: Long,
    style: String,
    locale: Locale,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onInclude: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    onArchiveOrRestore: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = WalletCardShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 16.dp)) {
            val balanceWidth = maxWidth * 0.55f
            val fontScale = LocalDensity.current.fontScale
            val stackBalance = maxWidth < 260.dp || fontScale >= 1.3f
            val showInlineActions = maxWidth >= 316.dp && fontScale <= 1.2f
            val toggleWidth = if (showInlineActions) maxWidth - WalletActionSize * 4 else maxWidth
            val openModifier = if (wallet.isArchived) Modifier else Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = tr(R.string.wallet_open_transactions),
                    onClick = onOpen
                )
            Column {
                Column(
                    Modifier.fillMaxWidth().then(openModifier).padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = if (stackBalance) Modifier.fillMaxWidth() else Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(40.dp)
                                    .background(colors.secondaryContainer, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                WalletOptionIcon(wallet)
                            }
                            Column {
                                Text(wallet.name, style = typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    walletTypeName(wallet.type),
                                    color = colors.onSurfaceVariant,
                                    style = typography.bodyMedium
                                )
                            }
                        }
                        Text(
                            money(balance, style, locale),
                            modifier = if (stackBalance) Modifier.fillMaxWidth().padding(start = 52.dp)
                                else Modifier.widthIn(max = balanceWidth),
                            color = if (balance < 0) colors.error else colors.onSurface,
                            style = typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            textAlign = if (stackBalance) TextAlign.Start else TextAlign.End
                        )
                    }
                    if (wallet.type == "CREDIT") {
                        val outstanding = BigInteger.valueOf(balance).negate().max(BigInteger.ZERO)
                        Text(
                            tr(R.string.app_outstanding) + ": " + money(outstanding, style, locale) +
                                (wallet.creditLimit?.let {
                                    "  •  " + tr(R.string.app_available) + ": " +
                                        money(BigInteger.valueOf(it).subtract(outstanding), style, locale)
                                } ?: ""),
                            color = colors.onSurfaceVariant,
                            style = typography.bodySmall
                        )
                    }
                }
                HorizontalDivider(color = colors.outline)
                WalletCardActions(
                    wallet, toggleWidth, canMoveUp, canMoveDown,
                    onInclude, onMove, onEdit, onArchiveOrRestore
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletCardActions(
    wallet: Wallet,
    toggleWidth: Dp,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onInclude: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    onEdit: () -> Unit,
    onArchiveOrRestore: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        if (!wallet.isArchived) {
            Row(
                modifier = Modifier.width(toggleWidth).heightIn(min = WalletActionSize).toggleable(
                    value = wallet.includeInTotal,
                    role = Role.Switch,
                    onValueChange = onInclude
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(R.string.app_include_in_total),
                    Modifier.weight(1f, fill = false),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium
                )
                Switch(checked = wallet.includeInTotal, onCheckedChange = null)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMove(-1) }, enabled = canMoveUp, modifier = Modifier.size(WalletActionSize)) {
                Icon(Icons.Default.ArrowUpward, tr(R.string.wallet_named_action, tr(R.string.app_move_up), wallet.name))
            }
            IconButton(onClick = { onMove(1) }, enabled = canMoveDown, modifier = Modifier.size(WalletActionSize)) {
                Icon(Icons.Default.ArrowDownward, tr(R.string.wallet_named_action, tr(R.string.app_move_down), wallet.name))
            }
            if (!wallet.isArchived) {
                IconButton(onClick = onEdit, modifier = Modifier.size(WalletActionSize)) {
                    Icon(Icons.Default.Edit, tr(R.string.wallet_named_action, tr(R.string.app_edit), wallet.name))
                }
            }
            IconButton(onClick = onArchiveOrRestore, modifier = Modifier.size(WalletActionSize)) {
                val label = tr(if (wallet.isArchived) R.string.app_restore else R.string.app_archive)
                Icon(
                    if (wallet.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                    tr(R.string.wallet_named_action, label, wallet.name)
                )
            }
        }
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
