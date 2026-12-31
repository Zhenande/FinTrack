package com.lieumanh.fintracking.ui.settings

import com.lieumanh.fintracking.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.theme.tr

@Composable
fun MoreScreen(
    settings: AppSettings,
    onSettings: (AppSettings) -> Unit,
    onCategories: () -> Unit,
    onArchivedWallets: () -> Unit,
    onArchivedCategories: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onQuickSettings: () -> Unit = {},
) {
    var aboutOpen by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(tr(R.string.app_more), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item { MenuRow(Icons.Default.Category, tr(R.string.app_global_categories), onCategories) }
        item { MenuRow(Icons.Default.Archive, tr(R.string.app_archived_wallets), onArchivedWallets) }
        item { MenuRow(Icons.Default.Archive, tr(R.string.app_archived_categories), onArchivedCategories) }
        item { MenuRow(Icons.Default.Notifications, tr(R.string.quick_title), onQuickSettings) }
        item {
            Text(tr(R.string.app_preferences), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        }
        item {
            ChoiceField(tr(R.string.app_theme), settings.theme, listOf("SYSTEM", "LIGHT", "DARK"),
                { when (it) {
                    "LIGHT" -> tr(R.string.app_light)
                    "DARK" -> tr(R.string.app_dark)
                    else -> tr(R.string.app_system)
                } }, { onSettings(settings.copy(theme = it)) })
        }
        item {
            ChoiceField(tr(R.string.app_language), settings.language, listOf("SYSTEM", "EN", "VI"),
                { when (it) {
                    "EN" -> "English"
                    "VI" -> "Tiếng Việt"
                    else -> tr(R.string.app_system)
                } }, { onSettings(settings.copy(language = it)) })
        }
        item {
            ChoiceField(tr(R.string.app_currency_display), settings.currencyStyle,
                listOf("SYMBOL", "CODE"),
                { if (it == "SYMBOL") "₫" else "VND" },
                { onSettings(settings.copy(currencyStyle = it)) })
        }
        item {
            Text(tr(R.string.app_local_data), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        }
        item { MenuRow(Icons.Default.FileUpload, tr(R.string.app_backup_data), onBackup) }
        item { MenuRow(Icons.Default.FileDownload, tr(R.string.app_restore_data), onRestore) }
        item { MenuRow(Icons.Default.Info, tr(R.string.app_about_fintracking)) {
            aboutOpen = true
        } }
        item {
            Text(tr(R.string.app_offline_personal_finance_version_1_0),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (aboutOpen) AlertDialog(
        onDismissRequest = { aboutOpen = false },
        title = { Text("FinTracking") },
        text = { Text(tr(R.string.app_version_1_0_your_wallets_categories_and_transactions_sta)) },
        confirmButton = { OutlinedButton(onClick = { aboutOpen = false }) { Text(tr(R.string.app_close)) } }
    )
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
