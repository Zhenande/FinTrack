package com.lieumanh.fintracking.ui.settings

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
    onRestore: () -> Unit
) {
    var aboutOpen by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(tr("More", "Thêm"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item { MenuRow(Icons.Default.Category, tr("Global categories", "Danh mục chung"), onCategories) }
        item { MenuRow(Icons.Default.Archive, tr("Archived wallets", "Ví đã lưu trữ"), onArchivedWallets) }
        item { MenuRow(Icons.Default.Archive, tr("Archived categories", "Danh mục đã lưu trữ"), onArchivedCategories) }
        item {
            Text(tr("Preferences", "Tùy chọn"), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        }
        item {
            ChoiceField(tr("Theme", "Giao diện"), settings.theme, listOf("SYSTEM", "LIGHT", "DARK"),
                { when (it) {
                    "LIGHT" -> tr("Light", "Sáng")
                    "DARK" -> tr("Dark", "Tối")
                    else -> tr("System", "Hệ thống")
                } }, { onSettings(settings.copy(theme = it)) })
        }
        item {
            ChoiceField(tr("Language", "Ngôn ngữ"), settings.language, listOf("SYSTEM", "EN", "VI"),
                { when (it) {
                    "EN" -> "English"
                    "VI" -> "Tiếng Việt"
                    else -> tr("System", "Hệ thống")
                } }, { onSettings(settings.copy(language = it)) })
        }
        item {
            ChoiceField(tr("Currency display", "Hiển thị tiền tệ"), settings.currencyStyle,
                listOf("SYMBOL", "CODE"),
                { if (it == "SYMBOL") "₫" else "VND" },
                { onSettings(settings.copy(currencyStyle = it)) })
        }
        item {
            Text(tr("Local data", "Dữ liệu cục bộ"), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        }
        item { MenuRow(Icons.Default.FileUpload, tr("Backup data", "Sao lưu dữ liệu"), onBackup) }
        item { MenuRow(Icons.Default.FileDownload, tr("Restore data", "Khôi phục dữ liệu"), onRestore) }
        item { MenuRow(Icons.Default.Info, tr("About FinTracking", "Giới thiệu FinTracking")) {
            aboutOpen = true
        } }
        item {
            Text(tr("Offline personal finance • version 1.0", "Quản lý chi tiêu ngoại tuyến • phiên bản 1.0"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (aboutOpen) AlertDialog(
        onDismissRequest = { aboutOpen = false },
        title = { Text("FinTracking") },
        text = { Text(tr(
            "Version 1.0. Your wallets, categories and transactions stay on this device unless you export a local backup.",
            "Phiên bản 1.0. Ví, danh mục và giao dịch chỉ nằm trên thiết bị này trừ khi bạn xuất bản sao lưu cục bộ."
        )) },
        confirmButton = { OutlinedButton(onClick = { aboutOpen = false }) { Text(tr("Close", "Đóng")) } }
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
