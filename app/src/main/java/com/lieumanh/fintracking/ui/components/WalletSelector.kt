package com.lieumanh.fintracking.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.ui.theme.tr

private data class WalletOption(val wallet: Wallet?) {
    val id get() = wallet?.id
}

// Browsing and reporting opt in to Total Wallet. Entry forms pass only real wallets.
@Composable
internal fun WalletSelector(
    label: String?,
    wallets: List<Wallet>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    includeTotal: Boolean = false,
    inlineState: InlineDropdownState? = null,
    trigger: (@Composable (Modifier, () -> Unit) -> Unit)? = null,
) {
    val options = remember(wallets, includeTotal) {
        buildList {
            if (includeTotal) add(WalletOption(null))
            wallets.forEach { add(WalletOption(it)) }
        }
    }
    val selected = options.firstOrNull { it.id == selectedId }
        ?: options.firstOrNull { it.wallet == null }
    val totalLabel = tr(R.string.app_total_wallet)
    AppDropdown(
        label = label,
        selected = selected,
        items = options,
        itemLabel = { it.wallet?.name ?: totalLabel },
        onSelect = { onSelect(it.id) },
        modifier = modifier,
        leadingIcon = { WalletOptionIcon(it.wallet) },
        inlineState = inlineState,
        trigger = trigger,
    )
}

@Composable
internal fun WalletOptionIcon(wallet: Wallet?) {
    val fallback = when (wallet?.type) {
        "CASH" -> Icons.Default.Payments
        "BANK" -> Icons.Default.AccountBalance
        "CREDIT" -> Icons.Default.CreditCard
        "EWALLET" -> Icons.Default.Smartphone
        else -> Icons.Default.Wallet
    }
    Icon(
        imageVector = if (wallet == null) Icons.Default.AccountBalanceWallet
            else financeIcon(wallet.icon, fallback),
        contentDescription = null,
        tint = if (wallet == null) MaterialTheme.colorScheme.primary
            else Color(wallet.color).takeIf { it.alpha > 0f } ?: MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(22.dp)
    )
}
