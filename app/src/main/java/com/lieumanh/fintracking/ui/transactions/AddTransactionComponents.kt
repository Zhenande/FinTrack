package com.lieumanh.fintracking.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.model.supportsCombinedOrders
import com.lieumanh.fintracking.ui.components.AppDropdown
import com.lieumanh.fintracking.ui.components.DatePickerField
import com.lieumanh.fintracking.ui.components.DropdownAction
import com.lieumanh.fintracking.ui.components.InlineDropdownState
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.financeIcon
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun AddTransactionHeader(
    onBack: () -> Unit, modifier: Modifier = Modifier, title: String? = null
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val backLabel = tr(R.string.app_back)
        Surface(
            onClick = onBack,
            modifier = Modifier.size(48.dp).semantics { contentDescription = backLabel },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            title ?: tr(R.string.app_add_transaction), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun TransactionTypeSelector(type: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.background, border = BorderStroke(1.dp, colors.outline), modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (option in listOf(LedgerType.EXPENSE, LedgerType.INCOME, LedgerType.TRANSFER)) {
                val selected = option == type
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = CircleShape,
                    color = if (selected) colors.surface else colors.background,
                    border = if (selected) BorderStroke(1.dp, colors.outline) else null,
                ) {
                    Box(
                        Modifier.heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(option) })
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            when (option) {
                                LedgerType.EXPENSE -> tr(R.string.app_expense)
                                LedgerType.INCOME -> tr(R.string.app_income)
                                else -> tr(R.string.app_transfer)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                !selected -> colors.onSurfaceVariant
                                option == LedgerType.EXPENSE -> colors.onErrorContainer
                                else -> colors.onPrimaryContainer
                            },
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TransactionWalletRow(
    label: String,
    wallets: List<Wallet>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    inlineState: InlineDropdownState,
) {
    val selected = wallets.firstOrNull { it.id == selectedId }
    WalletSelector(null, wallets, selectedId, onSelect, inlineState = inlineState) { anchor, open ->
        TransactionFieldRow(
            label = label,
            value = selected?.name,
            icon = selected?.let { financeIcon(it.icon, Icons.Default.AccountBalanceWallet) }
                ?: Icons.Default.AccountBalanceWallet,
            onClick = open,
            modifier = anchor,
            expanded = inlineState.expanded,
        )
    }
}

@Composable
internal fun TransactionCategoryRow(
    categories: List<Category>,
    selected: Category?,
    onSelect: (Category) -> Unit,
    onAdd: (() -> Unit)?,
    inlineState: InlineDropdownState,
) {
    val placeholder = tr(R.string.app_select_category)
    val addLabel = tr(R.string.app_add_category)
    AppDropdown(
        label = null,
        selected = selected,
        items = categories,
        itemLabel = { categoryName(it) },
        onSelect = onSelect,
        leadingIcon = { TransactionCategoryIcon(it, Icons.Default.Category) },
        supportingLabel = { category ->
            if (category.supportsCombinedOrders) tr(R.string.shopee_supports_combined_orders) else null
        },
        inlineState = inlineState,
        footerAction = onAdd?.let { DropdownAction(addLabel, Icons.Default.Add, it) },
        trigger = { anchor, open ->
            TransactionFieldRow(
                label = tr(R.string.app_category),
                value = selected?.let { categoryName(it) },
                icon = selected?.let { financeIcon(it.icon, Icons.Default.Category) } ?: Icons.Default.Category,
                onClick = open,
                modifier = anchor,
                placeholder = placeholder,
                expanded = inlineState.expanded,
            )
        },
    )
}

@Composable
internal fun TransactionSubcategoryPicker(
    subcategories: List<Category>,
    selected: Category?,
    onSelect: (Category) -> Unit,
    onClear: (() -> Unit)?,
    inlineState: InlineDropdownState? = null,
) {
    val label = tr(R.string.shopee_subcategory)
    val noSubcategory = tr(R.string.category_no_subcategory)
    AppDropdown(
        label = label.takeIf { inlineState == null },
        selected = selected,
        items = subcategories,
        itemLabel = { categoryName(it) },
        onSelect = onSelect,
        placeholder = noSubcategory,
        leadingIcon = { TransactionCategoryIcon(it, Icons.Default.LocalOffer) },
        inlineState = inlineState,
        footerAction = onClear?.let { DropdownAction(noSubcategory, onClick = it) },
        trigger = if (inlineState != null) { anchor, open ->
            TransactionFieldRow(
                label = label,
                value = selected?.let { categoryName(it) },
                icon = selected?.let { financeIcon(it.icon, Icons.Default.LocalOffer) } ?: Icons.Default.LocalOffer,
                onClick = open,
                modifier = anchor,
                placeholder = noSubcategory,
                expanded = inlineState.expanded,
            )
        } else null,
    )
}

@Composable
private fun TransactionCategoryIcon(category: Category, fallback: ImageVector) {
    Icon(
        financeIcon(category.icon, fallback),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun TransactionDateRow(
    dateTime: LocalDateTime,
    onDate: (LocalDate) -> Unit,
    onTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val date = dateTime.toLocalDate()
    val locale = appLocale()
    val dateLabel = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val timeLabel = dateTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    DatePickerField(
        date = date,
        onDate = onDate,
        extraContent = { dismiss ->
            TextButton(onClick = {
                dismiss()
                onTime()
            }, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(tr(R.string.app_select_time) + " · " + timeLabel)
            }
        },
    ) { open ->
        TransactionFieldRow(
            label = tr(R.string.app_date),
            value = dateLabel,
            icon = Icons.Default.CalendarMonth,
            onClick = open,
            modifier = modifier,
            badge = tr(R.string.app_today).takeIf { date == LocalDate.now() },
        )
    }
}

@Composable
internal fun TransactionNoteRow(note: String, onNote: (String) -> Unit, modifier: Modifier = Modifier) {
    val label = tr(R.string.app_note_optional)
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TransactionFieldIcon(Icons.AutoMirrored.Filled.Notes)
        BasicTextField(
            value = note,
            onValueChange = onNote,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            maxLines = 3,
            decorationBox = { innerTextField ->
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    if (note.isEmpty()) {
                        Text(
                            label, Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

@Composable
private fun TransactionFieldRow(
    label: String,
    value: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = tr(R.string.app_select),
    badge: String? = null,
    expanded: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TransactionFieldIcon(icon, highlight = expanded || icon == Icons.Default.AccountBalanceWallet)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(
                value ?: placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = if (value == null) colors.onSurfaceVariant else colors.onSurface,
            )
        }
        if (badge != null) {
            Surface(shape = CircleShape, color = colors.surfaceVariant) {
                Text(
                    badge, Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                )
            }
        } else {
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = if (expanded) colors.primary else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransactionFieldIcon(icon: ImageVector, highlight: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.size(36.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) colors.secondaryContainer else colors.surfaceVariant,
        contentColor = if (highlight) colors.onSecondaryContainer else colors.primary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
