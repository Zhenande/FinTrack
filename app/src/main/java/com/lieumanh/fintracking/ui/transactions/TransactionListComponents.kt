package com.lieumanh.fintracking.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.CategoryGroup
import com.lieumanh.fintracking.domain.model.AllocationStatus
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.domain.model.ShopeeOrderItem
import com.lieumanh.fintracking.domain.model.Transaction
import com.lieumanh.fintracking.ui.components.WalletOptionIcon
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.financeIcon
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.theme.trQuantity
import java.math.BigInteger

private val WalletShape = RoundedCornerShape(20.dp)
private val IconTileShape = RoundedCornerShape(10.dp)
private val GroupCorner = 20.dp

@Composable
internal fun TransactionsHeader(filtersActive: Boolean, onSearch: () -> Unit, onFilters: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            tr(R.string.app_transactions),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        TransactionControlButton(onSearch) {
            Icon(Icons.Default.Search, tr(R.string.app_search), Modifier.size(20.dp))
        }
        TransactionControlButton(onFilters) {
            BadgedBox(badge = { if (filtersActive) Badge() }) {
                Icon(
                    Icons.Default.FilterList,
                    tr(if (filtersActive) R.string.app_filters_active else R.string.app_filters),
                    Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun TransactionsControls(
    state: TransactionsUiState,
    groupByCategory: Boolean,
    onSelectWallet: (String?) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onGroupingChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val wallet = state.wallets.firstOrNull { it.id == state.selectedWalletId }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WalletSelector(
            null, state.wallets, state.selectedWalletId, onSelectWallet, includeTotal = true,
            trigger = { anchor, open ->
                Surface(
                    onClick = open,
                    modifier = anchor,
                    shape = WalletShape,
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(36.dp).background(colors.secondaryContainer, IconTileShape),
                            contentAlignment = Alignment.Center
                        ) {
                            WalletOptionIcon(wallet)
                        }
                        Text(
                            wallet?.name ?: tr(R.string.app_total_wallet),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Default.ExpandMore, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                }
            }
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val custom = state.filters.customRange != null
            if (!custom) TransactionControlButton({ onShiftMonth(-1) }) {
                Icon(Icons.Default.ChevronLeft, tr(R.string.app_previous_period), Modifier.size(20.dp))
            }
            Text(
                periodLabel(state.range, if (custom) CalendarPeriod.CUSTOM else CalendarPeriod.MONTH),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (!custom) TransactionControlButton({ onShiftMonth(1) }) {
                Icon(Icons.Default.ChevronRight, tr(R.string.app_next_period), Modifier.size(20.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .background(colors.surfaceVariant, CircleShape)
                .border(1.dp, colors.outline, CircleShape)
                .selectableGroup()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(R.string.app_group_by_date, R.string.app_group_by_category).forEachIndexed { index, label ->
                val category = index == 1
                val selected = groupByCategory == category
                Row(
                    Modifier.weight(1f)
                        .align(Alignment.CenterVertically)
                        .clip(CircleShape)
                        .then(if (selected) Modifier.background(colors.surface).border(1.dp, colors.outline, CircleShape)
                            else Modifier)
                        .selectable(selected, role = Role.Tab, onClick = { onGroupingChange(category) })
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                    if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = color)
                    Text(tr(label), color = color, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun TransactionControlButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline),
        content = content
    )
}

internal fun transactionGroupShape(first: Boolean, last: Boolean) = RoundedCornerShape(
    topStart = if (first) GroupCorner else 0.dp,
    topEnd = if (first) GroupCorner else 0.dp,
    bottomStart = if (last) GroupCorner else 0.dp,
    bottomEnd = if (last) GroupCorner else 0.dp
)

@Composable
internal fun TransactionDayHeader(label: String, net: BigInteger, currencyStyle: String) {
    val colors = MaterialTheme.colorScheme
    val sign = net.signum()
    val type = when {
        sign > 0 -> LedgerType.INCOME
        sign < 0 -> LedgerType.EXPENSE
        else -> LedgerType.TRANSFER
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        Text(
            (if (sign > 0) "+" else "") + money(net, currencyStyle, appLocale()),
            modifier = Modifier.widthIn(max = 160.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = transactionAmountColor(type),
            textAlign = TextAlign.End
        )
    }
}

@Composable
internal fun TransactionCategoryHeader(
    group: CategoryGroup,
    category: Category?,
    currencyStyle: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val type = group.key.type
    val title = when {
        type == LedgerType.TRANSFER -> tr(R.string.app_transfer)
        category != null -> categoryName(category)
        else -> tr(R.string.app_uncategorized)
    }
    val count = trQuantity(R.plurals.app_transaction_count, group.rows.size)
    val detail = if (type == LedgerType.TRANSFER) count else {
        val label = if (type == LedgerType.EXPENSE) R.string.app_expense else R.string.app_income
        tr(R.string.app_category_group_detail, tr(label), count)
    }
    val description = tr(if (expanded) R.string.app_expanded else R.string.app_collapsed)
    val sign = when (type) {
        LedgerType.INCOME -> "+"
        LedgerType.EXPENSE -> "−"
        else -> ""
    }
    TransactionListItem(
        title, detail, category, type, sign + money(group.total, currencyStyle, appLocale()),
        transactionGroupShape(first = true, last = !expanded),
        onClick = onToggle,
        modifier = Modifier.semantics { stateDescription = description },
        trailingIcon = {
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, Modifier.size(20.dp))
        }
    )
}

@Composable
internal fun TransactionListRow(
    row: Transaction,
    state: TransactionsUiState,
    shape: Shape,
    onClick: () -> Unit,
    expanded: Boolean = false,
    onExpand: (() -> Unit)? = null,
    matchingExpense: BigInteger? = null
) {
    val category = state.categoryById[row.categoryId]
    val source = state.walletById[row.sourceWalletId]?.name.orEmpty()
    val destination = state.walletById[row.destinationWalletId]?.name.orEmpty()
    val selectedWalletId = state.selectedWalletId
    val title = if (row.type == LedgerType.TRANSFER) tr(R.string.app_transfer)
        else category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized)
    val wallet = when (row.type) {
        LedgerType.TRANSFER -> when (selectedWalletId) {
            row.destinationWalletId -> tr(R.string.app_from) + " " + source
            row.sourceWalletId -> tr(R.string.app_to) + " " + destination
            else -> "$source → $destination"
        }
        LedgerType.INCOME -> destination
        else -> source
    }
    val sign = when (row.type) {
        LedgerType.INCOME -> "+"
        LedgerType.EXPENSE -> "−"
        else -> when (selectedWalletId) {
            row.sourceWalletId -> "−"
            row.destinationWalletId -> "+"
            else -> ""
        }
    }
    val order = row.combinedOrder
    val allocation = order?.allocation(row.amount)
    val status = allocation?.status
    val itemCount = order?.items?.size ?: 0
    val orderBadge = when (status) {
        AllocationStatus.PENDING -> tr(R.string.shopee_pending_badge)
        AllocationStatus.PARTIAL -> status.label()
        AllocationStatus.COMPLETE -> trQuantity(R.plurals.shopee_order_badge_count, itemCount)
        AllocationStatus.INVALID -> status.label()
        null -> null
    }
    val orderDetail = when (status) {
        AllocationStatus.PENDING -> tr(R.string.shopee_no_orders_allocated)
        AllocationStatus.PARTIAL -> tr(R.string.shopee_orders_count, itemCount)
        AllocationStatus.COMPLETE, AllocationStatus.INVALID -> tr(R.string.shopee_combined_order)
        null -> null
    }
    val note = row.note.takeIf { it.isNotBlank() }
    val detail = if (order == null) listOfNotNull(note, wallet.takeIf { it.isNotBlank() })
        else listOfNotNull(wallet.takeIf { it.isNotBlank() }, orderDetail, note)
    val locale = appLocale()
    val amount = sign + money(row.amount, state.style, locale)
    val matchingLabel = matchingExpense?.let {
        tr(R.string.category_report_matching_amount, money(it, state.style, locale))
    }
    TransactionListItem(
        title, detail.joinToString(" • "), category, row.type,
        matchingLabel ?: amount, shape, onClick,
        amountCaption = matchingExpense?.let {
            tr(R.string.category_report_full_order_amount, money(row.amount, state.style, locale))
        },
        orderBadge = orderBadge,
        orderNeedsAttention = status != null && status != AllocationStatus.COMPLETE,
        trailingIcon = onExpand?.let { toggle ->
            {
                val description = tr(if (expanded) R.string.shopee_collapse else R.string.shopee_expand)
                IconButton(onClick = toggle) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        description,
                        Modifier.size(20.dp)
                    )
                }
            }
        }
    )
}

@Composable
internal fun TransactionOrderItemRow(
    item: ShopeeOrderItem,
    category: Category?,
    currencyStyle: String,
    shape: Shape,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val amountBelowTitle = LocalDensity.current.fontScale >= 1.5f
    val amount = money(item.amount, currencyStyle, appLocale())
    val amountStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.background,
        contentColor = colors.onSurface,
        border = BorderStroke(0.5.dp, colors.outline)
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(
                start = if (amountBelowTitle) 40.dp else 64.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val categoryColor = category?.let { Color(it.color) }?.takeIf { it.alpha > 0f }
            Box(
                Modifier.size(28.dp).background(
                    categoryColor?.copy(alpha = 0.16f) ?: colors.surfaceVariant, CircleShape
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(financeIcon(category?.icon ?: "bag"), null, Modifier.size(16.dp),
                    tint = colors.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
                Text(orderItemCategoryLabels(item, category), style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant)
                if (item.reference.isNotBlank()) Text(item.reference, style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant)
                if (amountBelowTitle) Text(amount, style = amountStyle)
            }
            if (!amountBelowTitle) Text(amount, Modifier.widthIn(max = 128.dp), style = amountStyle,
                textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun TransactionListItem(
    title: String,
    detail: String,
    category: Category?,
    type: String,
    amount: String,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orderBadge: String? = null,
    orderNeedsAttention: Boolean = false,
    amountCaption: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val amountBelowTitle = LocalDensity.current.fontScale >= 1.5f
    val hasOrderToggle = orderBadge != null && trailingIcon != null
    val amountContent: @Composable (Modifier) -> Unit = { amountModifier ->
        val textAlign = if (amountBelowTitle) TextAlign.Start else TextAlign.End
        Column(amountModifier, horizontalAlignment = if (amountBelowTitle) Alignment.Start else Alignment.End) {
            Text(
                amount, color = transactionAmountColor(type),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold, textAlign = textAlign
            )
            if (amountCaption != null) {
                Text(amountCaption, style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant, textAlign = textAlign)
            }
        }
    }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(0.5.dp, colors.outline)
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = if (hasOrderToggle) 4.dp else 16.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val categoryColor = category?.let { Color(it.color) }?.takeIf { it.alpha > 0f }
            val tileColor = when {
                orderNeedsAttention -> colors.errorContainer
                orderBadge != null -> colors.secondaryContainer
                categoryColor != null -> categoryColor.copy(alpha = 0.16f)
                type == LedgerType.EXPENSE -> colors.errorContainer
                type == LedgerType.INCOME -> colors.secondaryContainer
                else -> colors.surfaceVariant
            }
            val iconColor = when {
                orderNeedsAttention -> colors.onErrorContainer
                orderBadge != null -> colors.onPrimaryContainer
                categoryColor != null -> categoryColor
                type == LedgerType.EXPENSE -> colors.onErrorContainer
                type == LedgerType.INCOME -> colors.onSecondaryContainer
                else -> colors.onSurfaceVariant
            }
            Box(Modifier.size(40.dp).background(tileColor, IconTileShape), contentAlignment = Alignment.Center) {
                val iconName = when {
                    orderBadge != null -> "bag"
                    type == LedgerType.TRANSFER -> "transfer"
                    else -> category?.icon ?: "more"
                }
                Icon(financeIcon(iconName), null, Modifier.size(20.dp), tint = iconColor)
            }
            Column(Modifier.weight(1f)) {
                if (orderBadge == null) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(title, Modifier.align(Alignment.CenterVertically),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Surface(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            shape = CircleShape,
                            color = if (orderNeedsAttention) colors.errorContainer else colors.secondaryContainer
                        ) {
                            Text(orderBadge, Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (detail.isNotEmpty()) Text(
                    detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    maxLines = if (amountBelowTitle || orderBadge != null) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (amountBelowTitle) amountContent(Modifier)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (hasOrderToggle) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!amountBelowTitle) amountContent(Modifier.widthIn(max = 144.dp))
                trailingIcon?.invoke()
            }
        }
    }
}

@Composable
private fun transactionAmountColor(type: String) = when (type) {
    LedgerType.INCOME -> MaterialTheme.colorScheme.onPrimaryContainer
    LedgerType.EXPENSE -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
