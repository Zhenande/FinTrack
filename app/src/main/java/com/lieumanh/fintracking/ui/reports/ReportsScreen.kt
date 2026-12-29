package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.data.local.CategoryEntity
import com.lieumanh.fintracking.data.local.LedgerType
import com.lieumanh.fintracking.data.local.TransactionEntity
import com.lieumanh.fintracking.data.local.WalletEntity
import com.lieumanh.fintracking.domain.FinanceMath
import com.lieumanh.fintracking.ui.components.ChoiceField
import com.lieumanh.fintracking.ui.components.DateRange
import com.lieumanh.fintracking.ui.components.DateRangeSaver
import com.lieumanh.fintracking.ui.components.EmptyMessage
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.PeriodPicker
import com.lieumanh.fintracking.ui.components.SummaryCard
import com.lieumanh.fintracking.ui.components.categoryName
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.ExpenseRed
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private data class Slice(val category: CategoryEntity, val amount: Long)
private data class Trend(val label: String, val income: Long, val expense: Long)

@Composable
fun ReportsScreen(
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    transactions: List<TransactionEntity>,
    selectedWalletId: String?,
    style: String,
    onSelectWallet: (String?) -> Unit,
    onCategory: (String, DateRange) -> Unit
) {
    val now = YearMonth.now()
    var range by rememberSaveable(stateSaver = DateRangeSaver) {
        mutableStateOf(DateRange(now.atDay(1), now.atEndOfMonth()))
    }
    var preset by rememberSaveable { mutableStateOf("MONTH") }
    var breakdownType by rememberSaveable { mutableStateOf(LedgerType.EXPENSE) }
    val included = wallets.filter { it.includeInTotal }.map { it.id }.toSet()
    val periodRows = FinanceMath.filtered(
        transactions, selectedWalletId, included, range.fromMillis, range.toExclusiveMillis
    )
    val totals = FinanceMath.totals(periodRows)
    val categoryById = categories.associateBy { it.id }
    val breakdown = FinanceMath.categoryTotals(periodRows, breakdownType,
        categories.associate { it.id to it.parentId })
        .mapNotNull { (id, amount) -> categoryById[id]?.let { Slice(it, amount) } }
        .sortedByDescending { it.amount }
    val trend = trend(periodRows, range)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Text(tr("Reports", "Báo cáo"), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
        }
        item {
            ChoiceField(tr("Wallet", "Ví"), wallets.firstOrNull { it.id == selectedWalletId },
                listOf<WalletEntity?>(null) + wallets,
                { it?.name ?: tr("Total Wallet", "Tổng ví") }, { onSelectWallet(it?.id) },
                emptyLabel = tr("Total Wallet", "Tổng ví"))
        }
        item {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(listOf("MONTH", "LAST", "YEAR", "CUSTOM")) { option ->
                    FilterChip(preset == option, onClick = {
                        preset = option
                        range = when (option) {
                            "LAST" -> now.minusMonths(1).let { DateRange(it.atDay(1), it.atEndOfMonth()) }
                            "YEAR" -> DateRange(LocalDate.of(LocalDate.now().year, 1, 1),
                                LocalDate.of(LocalDate.now().year, 12, 31))
                            "CUSTOM" -> range
                            else -> DateRange(now.atDay(1), now.atEndOfMonth())
                        }
                    }, label = { Text(when (option) {
                        "LAST" -> tr("Last month", "Tháng trước")
                        "YEAR" -> tr("This year", "Năm nay")
                        "CUSTOM" -> tr("Custom", "Tùy chọn")
                        else -> tr("This month", "Tháng này")
                    }) })
                }
            }
        }
        if (preset == "CUSTOM") item { PeriodPicker(range, { range = it }, includeYear = true) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryCard(tr("Income", "Thu nhập"), totals.income, style, LedgerType.INCOME, Modifier.weight(1f))
                SummaryCard(tr("Expense", "Chi tiêu"), totals.expense, style, LedgerType.EXPENSE, Modifier.weight(1f))
            }
        }
        item {
            SummaryCard(tr("Net cash flow", "Dòng tiền ròng"), totals.net, style, "NET", Modifier.fillMaxWidth())
        }
        item {
            Text(tr("Breakdown", "Phân loại"), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(breakdownType == LedgerType.EXPENSE,
                    onClick = { breakdownType = LedgerType.EXPENSE },
                    label = { Text(tr("Expense", "Chi tiêu")) })
                FilterChip(breakdownType == LedgerType.INCOME,
                    onClick = { breakdownType = LedgerType.INCOME },
                    label = { Text(tr("Income", "Thu nhập")) })
            }
        }
        if (breakdown.isEmpty()) item {
            EmptyMessage(tr("No report data", "Chưa có dữ liệu"),
                tr("Transactions in this period will appear here.", "Giao dịch trong kỳ sẽ hiện ở đây."))
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Donut(breakdown)
                }
            }
            items(breakdown, key = { it.category.id }) { slice ->
                val total = if (breakdownType == LedgerType.EXPENSE) totals.expense else totals.income
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onCategory(slice.category.id, range) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        FinanceIcon(slice.category.icon, slice.category.color)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(categoryName(slice.category), fontWeight = FontWeight.Medium)
                            Text(percent(slice.amount, total) + "%", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(money(slice.amount, style), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(5.dp))
            Text(tr("Income vs expense trend", "Xu hướng thu và chi"),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        if (trend.all { it.income == 0L && it.expense == 0L }) item {
            EmptyMessage(tr("No trend yet", "Chưa có xu hướng"),
                tr("Add income or expense transactions.", "Thêm giao dịch thu hoặc chi."))
        } else {
            item { TrendChart(trend) }
        }
    }
}

private fun percent(amount: Long, total: Long): String =
    if (total == 0L) "0" else BigDecimal.valueOf(amount)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString()

@Composable
private fun Donut(slices: List<Slice>) {
    val total = slices.sumOf { it.amount }
    Canvas(Modifier.size(172.dp).padding(12.dp)) {
        var start = -90f
        slices.forEach { slice ->
            val sweep = BigDecimal.valueOf(slice.amount)
                .multiply(BigDecimal.valueOf(360))
                .divide(BigDecimal.valueOf(total), 5, RoundingMode.HALF_UP).toFloat()
            drawArc(
                color = Color(slice.category.color),
                startAngle = start,
                sweepAngle = sweep.coerceAtLeast(0.3f),
                useCenter = false,
                style = Stroke(width = 26.dp.toPx(), cap = StrokeCap.Butt)
            )
            start += sweep
        }
    }
}

private fun trend(rows: List<TransactionEntity>, range: DateRange): List<Trend> {
    val days = ChronoUnit.DAYS.between(range.start, range.endInclusive) + 1
    val monthly = days > 62
    val keys = if (monthly) {
        generateSequence(YearMonth.from(range.start)) { it.plusMonths(1) }
            .takeWhile { it.atDay(1) <= range.endInclusive }.map { it.toString() }.toList()
    } else {
        generateSequence(range.start) { it.plusDays(1) }
            .takeWhile { it <= range.endInclusive }.map { it.toString() }.toList()
    }
    val grouped = rows.filter { it.type != LedgerType.TRANSFER }.groupBy {
        val day = Instant.ofEpochMilli(it.transactionDate).atZone(ZoneId.systemDefault()).toLocalDate()
        if (monthly) YearMonth.from(day).toString() else day.toString()
    }
    return keys.map { key ->
        val values = FinanceMath.totals(grouped[key].orEmpty())
        Trend(if (monthly) key.takeLast(2) else key.takeLast(2), values.income, values.expense)
    }
}

@Composable
private fun TrendChart(points: List<Trend>) {
    val primary = MaterialTheme.colorScheme.primary
    val expense = ExpenseRed
    val max = points.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val barGroup = size.width / points.size
                val barWidth = (barGroup * 0.3f).coerceAtMost(15.dp.toPx())
                points.forEachIndexed { index, point ->
                    val x = index * barGroup + barGroup * 0.18f
                    val incomeHeight = size.height * (BigDecimal.valueOf(point.income)
                        .divide(BigDecimal.valueOf(max), 6, RoundingMode.HALF_UP).toFloat())
                    val expenseHeight = size.height * (BigDecimal.valueOf(point.expense)
                        .divide(BigDecimal.valueOf(max), 6, RoundingMode.HALF_UP).toFloat())
                    drawRect(primary, topLeft = androidx.compose.ui.geometry.Offset(x, size.height - incomeHeight),
                        size = androidx.compose.ui.geometry.Size(barWidth, incomeHeight))
                    drawRect(expense, topLeft = androidx.compose.ui.geometry.Offset(x + barWidth + 2.dp.toPx(),
                        size.height - expenseHeight),
                        size = androidx.compose.ui.geometry.Size(barWidth, expenseHeight))
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("● " + tr("Income", "Thu nhập"), color = primary, style = MaterialTheme.typography.labelSmall)
                Text("● " + tr("Expense", "Chi tiêu"), color = expense, style = MaterialTheme.typography.labelSmall)
            }
            Text(if (points.size > 12) tr("Bars by day or month", "Cột theo ngày hoặc tháng")
                else points.joinToString("  ") { it.label },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
