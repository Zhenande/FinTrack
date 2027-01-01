package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ReportSlice
import com.lieumanh.fintracking.domain.model.LedgerType
import com.lieumanh.fintracking.ui.components.AppDropdown
import com.lieumanh.fintracking.ui.components.DateRangeFields
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.WalletOptionIcon
import com.lieumanh.fintracking.ui.components.WalletSelector
import com.lieumanh.fintracking.ui.components.financeIcon
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.components.periodLabel
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigDecimal
import java.text.NumberFormat

private val PanelCorner = 20.dp
private val PanelShape = RoundedCornerShape(PanelCorner)
private val IconTileShape = RoundedCornerShape(10.dp)
private val BalanceBackground = Color(0xFF00543D)
private val BalanceLabel = Color(0xFFBDF1D8)
private val MinimumShare = BigDecimal("0.001")

@Composable
internal fun ReportsHeader(onExport: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            tr(R.string.app_reports),
            Modifier.weight(1f).semantics { heading() },
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        if (onExport != null) {
            ReportIconButton(onExport) {
                Icon(Icons.Default.FileDownload, tr(R.string.xlsx_action), Modifier.size(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReportFilters(
    state: ReportsUiState,
    onSelectWallet: (String?) -> Unit,
    onPeriod: (CalendarPeriod) -> Unit,
    onShift: (Long) -> Unit,
    onRange: (DateRange) -> Unit,
    onAiReview: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val wallet = state.wallets.firstOrNull { it.id == state.selectedWalletId }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onAiReview != null) {
            FilledTonalButton(
                onClick = onAiReview,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                    Text(tr(R.string.ai_entry), textAlign = TextAlign.Center)
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (LocalDensity.current.fontScale >= 1.5f) 1 else 2
        ) {
            WalletSelector(
                label = null,
                wallets = state.wallets,
                selectedId = state.selectedWalletId,
                onSelect = onSelectWallet,
                modifier = Modifier.weight(1f),
                includeTotal = true,
                trigger = { anchor, open ->
                    ReportFilterTrigger(
                        wallet?.name ?: tr(R.string.app_total_wallet), anchor, open,
                        tileColor = colors.secondaryContainer
                    ) { WalletOptionIcon(wallet) }
                }
            )
            AppDropdown(
                label = null,
                selected = state.period,
                items = CalendarPeriod.entries,
                itemLabel = { tr(it.labelResource) },
                onSelect = onPeriod,
                modifier = Modifier.weight(1f),
                leadingIcon = { Icon(Icons.Default.CalendarMonth, null, Modifier.size(20.dp)) },
                trigger = { anchor, open ->
                    ReportFilterTrigger(
                        tr(state.period.labelResource), anchor, open, tileColor = colors.surfaceVariant
                    ) {
                        Icon(Icons.Default.CalendarMonth, null, Modifier.size(20.dp), tint = colors.primary)
                    }
                }
            )
        }
        val custom = state.period == CalendarPeriod.CUSTOM
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!custom) ReportIconButton({ onShift(-1) }) {
                Icon(Icons.Default.ChevronLeft, tr(R.string.app_previous_period), Modifier.size(20.dp))
            }
            Text(
                periodLabel(state.range, state.period),
                Modifier.weight(1f).padding(horizontal = 4.dp),
                color = colors.onBackground,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center
            )
            if (!custom) ReportIconButton({ onShift(1) }) {
                Icon(Icons.Default.ChevronRight, tr(R.string.app_next_period), Modifier.size(20.dp))
            }
        }
        if (custom) DateRangeFields(state.range, onRange)
    }
}

@Composable
private fun ReportIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.outlinedIconButtonColors(
            containerColor = colors.surface,
            contentColor = colors.onSurface
        ),
        border = BorderStroke(1.dp, colors.outline),
        content = content
    )
}

@Composable
private fun ReportFilterTrigger(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
    tileColor: Color,
    icon: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = PanelShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(30.dp).background(tileColor, IconTileShape), Alignment.Center) { icon() }
            Text(
                label, Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Default.ExpandMore, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
    }
}

private val CalendarPeriod.labelResource: Int
    get() = when (this) {
        CalendarPeriod.DAY -> R.string.app_period_day
        CalendarPeriod.WEEK -> R.string.app_period_week
        CalendarPeriod.MONTH -> R.string.app_period_month
        CalendarPeriod.YEAR -> R.string.app_period_year
        CalendarPeriod.CUSTOM -> R.string.app_custom_range
    }

@Composable
internal fun ReportSummary(state: ReportsUiState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val locale = appLocale()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PanelShape,
            color = BalanceBackground,
            contentColor = Color.White
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tr(R.string.app_current_balance),
                    style = MaterialTheme.typography.labelLarge,
                    color = BalanceLabel
                )
                Text(
                    money(state.currentBalance, state.style, locale),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        ReportCard {
            val entries = listOf(
                Triple(R.string.app_period_income, state.totals.income, colors.onPrimaryContainer),
                Triple(R.string.app_period_expenses, state.totals.expense.negate(), colors.onErrorContainer),
                Triple(R.string.app_net_cash_flow, state.totals.net, colors.onSurface)
            )
            Column {
                entries.forEachIndexed { index, (label, amount, color) ->
                    if (index != 0) HorizontalDivider(color = colors.outline)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr(label), Modifier.weight(1f),
                            color = if (index == entries.lastIndex) colors.onSurface else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            (if (amount.signum() > 0) "+" else "") + money(amount, state.style, locale),
                            Modifier.weight(1f),
                            textAlign = TextAlign.End,
                            color = color,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReportTrendCard(state: ReportsUiState, modifier: Modifier = Modifier) {
    ReportCard(modifier) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ReportSectionTitle(tr(R.string.app_income_vs_expense_trend))
            if (state.trend.maximum.signum() == 0) {
                EmptyMessage(tr(R.string.app_no_trend_yet), tr(R.string.app_add_income_or_expense_transactions))
            } else {
                TrendChart(state.trend, state.range, state.style)
            }
        }
    }
}

@Composable
internal fun ReportCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        content = content
    )
}

@Composable
private fun ReportSectionTitle(title: String) {
    Text(
        title, Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
internal fun CategoryPanelPart(
    first: Boolean,
    last: Boolean,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val top = if (first) PanelCorner else 0.dp
    val bottom = if (last) PanelCorner else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    // Each lazy item draws its part of the outline so the rows share one card.
    Column(
        Modifier.fillMaxWidth().clip(shape).background(colors.outline)
            .padding(
                start = 1.dp, end = 1.dp,
                top = if (first) 1.dp else 0.dp, bottom = if (last) 1.dp else 0.dp
            )
            .background(colors.surface, shape)
            .padding(start = 19.dp, end = 19.dp, top = if (first) 19.dp else 0.dp,
                bottom = if (last) 11.dp else 0.dp)
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}

@Composable
internal fun CategoryBreakdownHeader(breakdownType: String, onBreakdownType: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReportSectionTitle(tr(R.string.app_categories))
        Row(
            Modifier.fillMaxWidth()
                .background(colors.surfaceVariant, CircleShape)
                .border(1.dp, colors.outline, CircleShape)
                .selectableGroup()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(LedgerType.EXPENSE to R.string.app_expense, LedgerType.INCOME to R.string.app_income)
                .forEach { (type, label) ->
                    val selected = breakdownType == type
                    val color = if (selected) reportAmountColor(type) else colors.onSurfaceVariant
                    Row(
                        Modifier.weight(1f).align(Alignment.CenterVertically).clip(CircleShape)
                            .then(if (selected) Modifier.background(colors.surface)
                                .border(1.dp, colors.outline, CircleShape) else Modifier)
                            .selectable(selected, role = Role.Tab, onClick = { onBreakdownType(type) })
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = color)
                        Text(tr(label), color = color, style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center)
                    }
                }
        }
    }
}

@Composable
private fun reportAmountColor(type: String): Color = when (type) {
    LedgerType.EXPENSE -> MaterialTheme.colorScheme.onErrorContainer
    else -> MaterialTheme.colorScheme.onPrimaryContainer
}

@Composable
internal fun BreakdownRow(
    slice: ReportSlice,
    type: String,
    style: String,
    useCategoryColor: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val locale = appLocale()
    val percentFormat = remember(locale) {
        NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
    }
    val contribution = if (slice.fraction < MinimumShare) {
        tr(R.string.app_less_than_percent, percentFormat.format(MinimumShare))
    } else percentFormat.format(slice.fraction)
    val isExpense = type == LedgerType.EXPENSE
    HorizontalDivider(color = colors.outline)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val icon = slice.category?.icon ?: "more"
        if (useCategoryColor) {
            FinanceIcon(icon, slice.category?.color ?: 0xFF5E82A3)
        } else {
            Box(
                Modifier.size(40.dp).background(
                    if (isExpense) colors.errorContainer else colors.secondaryContainer,
                    IconTileShape
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    financeIcon(icon), null, Modifier.size(20.dp),
                    tint = if (isExpense) colors.onErrorContainer else colors.onSecondaryContainer
                )
            }
        }
        Column(Modifier.weight(1.2f)) {
            Text(
                slice.category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized),
                style = MaterialTheme.typography.titleSmall
            )
            Text(contribution, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            money(slice.amount, style, locale),
            Modifier.weight(1f),
            color = if (isExpense) colors.onSurface else colors.onPrimaryContainer,
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
        )
    }
}
