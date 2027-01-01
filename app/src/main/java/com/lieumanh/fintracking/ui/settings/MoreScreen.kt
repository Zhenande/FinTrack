package com.lieumanh.fintracking.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.ui.components.AppDropdown
import com.lieumanh.fintracking.ui.theme.FinTheme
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
    modifier: Modifier = Modifier,
    onQuickSettings: () -> Unit = {},
) {
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    val dividerColor = MaterialTheme.colorScheme.outline
    val context = LocalContext.current
    val versionName = if (LocalInspectionMode.current) "1.0" else remember(context) {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 448.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = tr(R.string.app_more),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                MoreSection(tr(R.string.more_manage)) {
                    MoreRow(
                        icon = Icons.Outlined.Category,
                        title = tr(R.string.app_categories),
                        onClick = onCategories,
                        highlightIcon = true,
                    )
                    HorizontalDivider(color = dividerColor)
                    MoreRow(Icons.Outlined.Archive, tr(R.string.app_archived_wallets), onArchivedWallets)
                    HorizontalDivider(color = dividerColor)
                    MoreRow(Icons.Outlined.Inventory2, tr(R.string.app_archived_categories), onArchivedCategories)
                    HorizontalDivider(color = dividerColor)
                    MoreRow(Icons.Outlined.Notifications, tr(R.string.quick_title), onQuickSettings)
                }
                MoreSection(tr(R.string.app_preferences)) {
                    PreferenceRow(
                        icon = Icons.Outlined.LightMode,
                        label = tr(R.string.app_theme),
                        selected = settings.theme,
                        options = listOf("SYSTEM", "LIGHT", "DARK"),
                        optionLabel = {
                            tr(
                                when (it) {
                                    "LIGHT" -> R.string.app_light
                                    "DARK" -> R.string.app_dark
                                    else -> R.string.app_system
                                },
                            )
                        },
                        onSelect = { onSettings(settings.copy(theme = it)) },
                    )
                    HorizontalDivider(color = dividerColor)
                    PreferenceRow(
                        icon = Icons.Outlined.Translate,
                        label = tr(R.string.app_language),
                        selected = settings.language,
                        options = listOf("SYSTEM", "EN", "VI"),
                        optionLabel = {
                            when (it) {
                                "EN" -> tr(R.string.more_language_english)
                                "VI" -> tr(R.string.more_language_vietnamese)
                                else -> tr(R.string.app_system)
                            }
                        },
                        onSelect = { onSettings(settings.copy(language = it)) },
                    )
                    HorizontalDivider(color = dividerColor)
                    PreferenceRow(
                        icon = Icons.Outlined.Payments,
                        label = tr(R.string.app_currency_display),
                        selected = settings.currencyStyle,
                        options = listOf("SYMBOL", "CODE"),
                        optionLabel = {
                            tr(if (it == "SYMBOL") R.string.more_currency_symbol else R.string.more_currency_code)
                        },
                        onSelect = { onSettings(settings.copy(currencyStyle = it)) },
                    )
                }
                MoreSection(tr(R.string.app_local_data)) {
                    MoreRow(
                        icon = Icons.Outlined.Backup,
                        title = tr(R.string.app_backup_data),
                        onClick = onBackup,
                        highlightIcon = true,
                    )
                    HorizontalDivider(color = dividerColor)
                    MoreRow(Icons.Outlined.Restore, tr(R.string.app_restore_data), onRestore)
                    HorizontalDivider(color = dividerColor)
                    MoreRow(
                        icon = Icons.Outlined.Info,
                        title = tr(R.string.app_about_fintracking),
                        onClick = { aboutOpen = true },
                        detail = versionName.takeIf(String::isNotBlank)?.let { tr(R.string.more_version_badge, it) },
                    )
                }
            }
        }
    }

    if (aboutOpen) {
        AlertDialog(
            onDismissRequest = { aboutOpen = false },
            title = { Text(tr(R.string.app_about_fintracking)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (versionName.isNotBlank()) Text(tr(R.string.more_version_label, versionName))
                    Text(tr(R.string.more_about_local_data))
                }
            },
            confirmButton = {
                OutlinedButton(onClick = { aboutOpen = false }) { Text(tr(R.string.app_close)) }
            },
        )
    }
}

@Composable
private fun MoreSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun PreferenceRow(
    icon: ImageVector,
    label: String,
    selected: String,
    options: List<String>,
    optionLabel: @Composable (String) -> String,
    onSelect: (String) -> Unit,
) {
    AppDropdown(
        label = null,
        selected = selected,
        items = options,
        itemLabel = optionLabel,
        onSelect = onSelect,
        trigger = { anchor, toggle ->
            MoreRow(
                icon = icon,
                title = optionLabel(selected),
                onClick = toggle,
                modifier = anchor,
                label = label,
                trailingIcon = Icons.Outlined.ExpandMore,
            )
        },
    )
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    detail: String? = null,
    trailingIcon: ImageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
    highlightIcon: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).background(
                color = if (highlightIcon) colors.secondaryContainer else colors.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            if (label != null) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(name = "English light", widthDp = 390, heightDp = 810)
@Preview(name = "Expanded", widthDp = 840, heightDp = 810)
@Composable
private fun MoreScreenLightPreview() {
    MoreScreenPreview(AppSettings(theme = "LIGHT", language = "EN"))
}

@Preview(name = "Vietnamese dark, large text", widthDp = 360, heightDp = 810, locale = "vi", fontScale = 1.6f)
@Composable
private fun MoreScreenDarkPreview() {
    MoreScreenPreview(AppSettings(theme = "DARK", language = "VI"))
}

@Composable
private fun MoreScreenPreview(settings: AppSettings) {
    FinTheme(settings) {
        MoreScreen(
            settings = settings,
            onSettings = {},
            onCategories = {},
            onArchivedWallets = {},
            onArchivedCategories = {},
            onBackup = {},
            onRestore = {},
        )
    }
}
