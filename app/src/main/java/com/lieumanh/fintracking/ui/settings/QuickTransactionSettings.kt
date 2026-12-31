package com.lieumanh.fintracking.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.app.quick.QuickNotificationPermission
import com.lieumanh.fintracking.app.quick.QuickNotifications
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.model.isQuickTransactionEligible
import com.lieumanh.fintracking.domain.model.selectedQuickWallets
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.theme.tr
import kotlinx.coroutines.launch

@Composable
internal fun QuickTransactionSettings(
    settings: AppSettings,
    wallets: List<Wallet>,
    notifications: QuickNotifications,
    onEnabled: (Boolean) -> Unit,
    onWallet: (String, Boolean) -> Unit,
    onMove: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permission by notifications.permission.collectAsStateWithLifecycle()
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications.refreshPermission()
    }
    val selected = remember(wallets, settings.quickWalletIds) {
        selectedQuickWallets(wallets, settings.quickWalletIds)
    }
    val selectedIds = remember(selected) { selected.map(Wallet::id) }
    val ordered = remember(wallets, selected, selectedIds) {
        selected + wallets.filter { it.isQuickTransactionEligible() && it.id !in selectedIds }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(tr(R.string.quick_title), style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = settings.quickEnabled,
                    role = Role.Switch,
                    onValueChange = { enabled ->
                        onEnabled(enabled)
                        if (enabled) scope.launch {
                            if (notifications.takePermissionRequest()) {
                                requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr(R.string.quick_enable), Modifier.weight(1f).padding(end = 12.dp))
                Switch(checked = settings.quickEnabled, onCheckedChange = null)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tr(when (permission) {
                        QuickNotificationPermission.AVAILABLE -> R.string.quick_permission_available
                        QuickNotificationPermission.APP_BLOCKED -> R.string.quick_permission_app_blocked
                        QuickNotificationPermission.CHANNEL_BLOCKED -> R.string.quick_permission_channel_blocked
                    }),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (permission != QuickNotificationPermission.AVAILABLE) {
                    OutlinedButton(onClick = { context.startActivity(notifications.settingsIntent()) }) {
                        Text(tr(R.string.quick_open_settings))
                    }
                }
            }
        }
        item {
            Text(tr(R.string.quick_wallets_title), style = MaterialTheme.typography.titleMedium)
        }
        if (ordered.isEmpty()) item {
            EmptyMessage(tr(R.string.quick_no_wallets), tr(R.string.quick_no_wallets_description))
        }
        items(ordered, key = Wallet::id) { wallet ->
            val index = selectedIds.indexOf(wallet.id)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp).toggleable(
                        value = index >= 0, role = Role.Checkbox,
                        onValueChange = { onWallet(wallet.id, it) }
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = index >= 0, onCheckedChange = null)
                    FinanceIcon(wallet.icon, wallet.color)
                    Text(wallet.name, Modifier.weight(1f))
                }
                if (index >= 0 && selectedIds.size > 1) {
                    IconButton(
                        enabled = index > 0,
                        onClick = { onMove(wallet.id, selectedIds[index - 1]) }
                    ) {
                        Icon(Icons.Default.ArrowUpward, tr(R.string.quick_move_up, wallet.name))
                    }
                    IconButton(
                        enabled = index < selectedIds.lastIndex,
                        onClick = { onMove(wallet.id, selectedIds[index + 1]) }
                    ) {
                        Icon(Icons.Default.ArrowDownward, tr(R.string.quick_move_down, wallet.name))
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickWalletPicker(wallets: List<Wallet>, onSelect: (String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text(tr(R.string.quick_choose_wallet), style = MaterialTheme.typography.headlineSmall) }
        if (wallets.isEmpty()) item {
            EmptyMessage(tr(R.string.quick_no_wallets), tr(R.string.quick_no_selected_wallets))
        }
        items(wallets, key = Wallet::id) { wallet ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { onSelect(wallet.id) },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FinanceIcon(wallet.icon, wallet.color)
                Text(wallet.name, Modifier.weight(1f))
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
