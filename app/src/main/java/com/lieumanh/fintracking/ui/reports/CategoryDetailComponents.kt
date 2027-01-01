package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CategoryExpenseReport
import com.lieumanh.fintracking.domain.SubcategoryExpense
import com.lieumanh.fintracking.domain.model.Category
import com.lieumanh.fintracking.ui.components.DonutChart
import com.lieumanh.fintracking.ui.components.DonutSegment
import com.lieumanh.fintracking.ui.components.FinanceIcon
import com.lieumanh.fintracking.ui.components.PeriodNavigation
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.formatting.categoryName
import com.lieumanh.fintracking.ui.formatting.categoryDisplayName
import com.lieumanh.fintracking.ui.theme.LocalLanguage
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import com.lieumanh.fintracking.ui.theme.trQuantity
import java.text.NumberFormat

@Composable
internal fun CategoryReportHeader(
    walletName: String?,
    period: String,
    onBack: (() -> Unit)?,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr(R.string.app_back))
            }
            Text(tr(R.string.category_report_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall)
        }
        Row(
            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.Wallet, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(walletName ?: tr(R.string.app_total_wallet), style = MaterialTheme.typography.labelMedium)
        }
        ReportCard {
            PeriodNavigation(period, onPrevious, onNext)
        }
    }
}

@Composable
internal fun CategoryReportSummary(category: Category?, report: CategoryExpenseReport, style: String) {
    val colors = MaterialTheme.colorScheme
    ReportCard {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FinanceIcon(category?.icon ?: "more", category?.color ?: colors.primary.toToken())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized),
                    style = MaterialTheme.typography.titleMedium)
                Text(trQuantity(R.plurals.category_report_transactions, report.transactionCount),
                    style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(tr(R.string.category_report_total_expense), style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.End, color = colors.onSurfaceVariant)
                Text(money(report.total.negate(), style, appLocale()),
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End,
                    color = if (report.total.signum() == 0) colors.onSurfaceVariant else colors.error)
            }
        }
    }
}

@Composable
internal fun SubcategoryReportChart(
    report: CategoryExpenseReport,
    selectedKey: String?,
    style: String,
    onSelect: (String) -> Unit
) {
    val locale = appLocale()
    val language = LocalLanguage.current
    val fallback = MaterialTheme.colorScheme.outline
    val uncategorized = tr(R.string.app_uncategorized)
    val chartLabels = remember(report.slices, locale, language, fallback, uncategorized) {
        report.slices.map { slice ->
            val label = slice.category?.let { categoryDisplayName(it, language) }
                ?: uncategorized
            DonutSegment(slice.key, slice.fraction.toDouble(), slice.chartColor(fallback),
                "$label, ${formatPercentage(slice, locale)}")
        }
    }
    val amount = money(report.total, style, locale)
    val insideRing = LocalDensity.current.fontScale <= 1.2f && amount.length <= 14
    Column(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            tr(R.string.category_report_breakdown), Modifier.align(Alignment.Start).semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        val count = trQuantity(R.plurals.category_report_subcategories, report.slices.size)
        DonutChart(
            chartLabels, tr(R.string.app_breakdown_chart_description), onSelect,
            Modifier.padding(vertical = 8.dp).size(182.dp),
            selectedKey = selectedKey,
            selectionDescription = chartLabels.firstOrNull { it.key == selectedKey }?.actionLabel,
            showGaps = true
        ) {
            if (insideRing) DonutTotal(count, amount, Modifier.widthIn(max = 130.dp), amountFirst = true)
        }
        if (!insideRing) DonutTotal(count, amount, amountFirst = true)
    }
}

@Composable
internal fun SubcategoryReportRow(slice: SubcategoryExpense, style: String, selected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color = slice.chartColor(colors.outline)
    val locale = appLocale()
    val progress = remember(slice.fraction) { slice.fraction.toFloat().coerceIn(0f, 1f) }
    val percentage = remember(slice, locale) { formatPercentage(slice, locale) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected, role = Role.Button, onClick = onSelect)
            .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(7.dp).background(color, CircleShape))
            FinanceIcon(slice.category?.icon ?: "more", color.toToken(), Modifier.size(28.dp))
            Text(slice.category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized),
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(money(slice.amount, style, locale), Modifier.weight(0.9f),
                textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge)
            Text(percentage, style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { progress }, modifier = Modifier.fillMaxWidth(),
            color = color, trackColor = colors.surfaceVariant, gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
internal fun CategoryReportFilter(slice: SubcategoryExpense, onClear: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.FilterAlt, null, Modifier.size(18.dp))
            Text(tr(R.string.category_report_filtered_by,
                slice.category?.let { categoryName(it) } ?: tr(R.string.app_uncategorized)),
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = onClear) { Text(tr(R.string.category_report_clear)) }
        }
    }
}

@Composable
internal fun CategoryReportEmpty(
    period: String,
    previousPeriod: String,
    onPrevious: () -> Unit,
    onAddExpense: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    ReportCard {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, Modifier.size(40.dp), tint = colors.primary)
            Text(tr(R.string.category_report_empty, period), style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Text(tr(R.string.category_report_empty_hint), style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            FilledTonalButton(onPrevious) { Text(tr(R.string.category_report_view_period, previousPeriod)) }
            if (onAddExpense != null) Button(onAddExpense) { Text(tr(R.string.category_report_add_expense)) }
        }
    }
}

private fun SubcategoryExpense.chartColor(fallback: Color) = category?.let { Color(it.color) } ?: fallback

private fun formatPercentage(slice: SubcategoryExpense, locale: java.util.Locale): String =
    NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
        .format(slice.percentage.movePointLeft(2))

private fun Color.toToken(): Long = toArgb().toLong() and 0xFFFFFFFFL
