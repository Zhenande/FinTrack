package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.domain.ReportSlice
import com.lieumanh.fintracking.domain.ReportTrend
import com.lieumanh.fintracking.domain.TrendBucket
import com.lieumanh.fintracking.domain.TrendInterval
import com.lieumanh.fintracking.ui.components.DonutChart
import com.lieumanh.fintracking.ui.components.DonutSegment
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigInteger
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun ReportDonut(
    slices: List<ReportSlice>,
    label: String,
    total: BigInteger,
    style: String,
    amountColor: Color,
    onSlice: (ReportSlice) -> Unit
) {
    val segments = remember(slices, amountColor) {
        slices.map { slice ->
            DonutSegment(slice.category?.id.orEmpty(), slice.fraction.toDouble(),
                if (slices.size == 1) amountColor else categoryChartColor(slice))
        }
    }
    val description = tr(R.string.app_breakdown_chart_description)
    val amount = money(total, style, appLocale())
    val showInsideRing = LocalDensity.current.fontScale <= 1.2f && amount.length <= 14
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DonutChart(
            segments, description,
            { key -> slices.firstOrNull { it.category?.id.orEmpty() == key }?.let(onSlice) },
            Modifier.size(176.dp)
        ) {
            if (showInsideRing) DonutTotal(label, amount, Modifier.widthIn(max = 120.dp))
        }
        if (!showInsideRing) DonutTotal(label, amount)
    }
}

private fun categoryChartColor(slice: ReportSlice): Color = Color(slice.category?.color ?: 0xFF5E82A3)

@Composable
internal fun DonutTotal(label: String, amount: String, modifier: Modifier = Modifier, amountFirst: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val order = if (amountFirst) listOf(amount, label) else listOf(label, amount)
        order.forEach { text ->
            val isAmount = text == amount
            Text(
                text, textAlign = TextAlign.Center,
                color = if (isAmount) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                style = if (isAmount) MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                    else MaterialTheme.typography.labelMedium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrendChart(trend: ReportTrend, range: DateRange, style: String) {
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val buckets = trend.buckets
    var selected by remember(trend, range) { mutableIntStateOf(-1) }
    val income = tr(R.string.app_income)
    val expense = tr(R.string.app_expense)
    val description = tr(R.string.app_trend_chart_description)
    val crossesYear = range.start.year != range.endInclusive.year
    val labelIndices = remember(buckets.size) { listOf(0, buckets.lastIndex / 2, buckets.lastIndex).distinct() }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                money(trend.maximum, style, locale), Modifier.weight(1f),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall
            )
            LegendEntry(income, colors.primary)
            LegendEntry(expense, colors.error)
        }
        Canvas(Modifier.fillMaxWidth().height(124.dp)
            .semantics { contentDescription = description }
            .pointerInput(buckets) {
                detectTapGestures {
                    selected = (it.x / size.width * buckets.size).toInt().coerceIn(buckets.indices)
                }
            }) {
            val group = size.width / buckets.size
            val bar = group * 0.32f
            val height = size.height - 1f
            val max = trend.maximum.toDouble()
            if (selected in buckets.indices) {
                drawRect(colors.secondaryContainer, Offset(selected * group, 0f), Size(group, size.height))
            }
            val dashes = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            for (fraction in listOf(0f, 0.5f, 1f)) {
                val y = height * fraction
                drawLine(colors.outline, Offset(0f, y), Offset(size.width, y),
                    pathEffect = dashes.takeIf { fraction < 1f })
            }
            val radius = CornerRadius(minOf(2.dp.toPx(), bar / 2f))
            buckets.forEachIndexed { index, bucket ->
                val x = group * (index + 0.14f)
                val incomeHeight = height * (bucket.totals.income.toDouble() / max).toFloat()
                val expenseHeight = height * (bucket.totals.expense.toDouble() / max).toFloat()
                if (incomeHeight > 0f) {
                    drawRoundRect(colors.primary, Offset(x, height - incomeHeight), Size(bar, incomeHeight), radius)
                }
                if (expenseHeight > 0f) {
                    drawRoundRect(colors.error, Offset(x + group * 0.4f, height - expenseHeight),
                        Size(bar, expenseHeight), radius)
                }
            }
        }
        Text(money(0, style, locale), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth()) {
            labelIndices.forEachIndexed { position, index ->
                val align = when (position) {
                    0 -> TextAlign.Start
                    labelIndices.lastIndex -> TextAlign.End
                    else -> TextAlign.Center
                }
                Text(
                    bucketLabel(buckets[index], trend.interval, crossesYear, compact = true),
                    Modifier.weight(1f), textAlign = align, color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        HorizontalDivider(Modifier.padding(top = 6.dp), color = colors.outline)
        val current = buckets.getOrNull(selected)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { selected-- }, enabled = selected > 0) {
                Icon(Icons.Default.ChevronLeft, tr(R.string.app_previous_bar))
            }
            Column(
                Modifier.weight(1f).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (current == null) tr(R.string.app_select_trend_bar)
                    else bucketLabel(current, trend.interval, true, compact = false),
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center
                )
                if (current != null) {
                    Text(tr(R.string.app_chart_amount, income, money(current.totals.income, style, locale)),
                        color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center)
                    Text(tr(R.string.app_chart_amount, expense, money(current.totals.expense, style, locale)),
                        color = colors.onErrorContainer, style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center)
                }
            }
            IconButton(onClick = { selected++ }, enabled = selected < buckets.lastIndex) {
                Icon(Icons.Default.ChevronRight, tr(R.string.app_next_bar))
            }
        }
    }
}

@Composable
private fun LegendEntry(label: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun bucketLabel(
    bucket: TrendBucket,
    interval: TrendInterval,
    withYear: Boolean,
    compact: Boolean
): String {
    val locale = appLocale()
    val date = bucket.start
    return when (interval) {
        TrendInterval.HOUR -> LocalTime.of(requireNotNull(bucket.hour), 0).format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
        )
        TrendInterval.DAY -> date.format(
            if (compact) DateTimeFormatter.ofPattern("d", locale)
            else DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        )
        TrendInterval.MONTH -> date.format(DateTimeFormatter.ofPattern(
            if (!withYear) "LLL" else if (compact) "LLL yy" else "LLLL yyyy", locale
        ))
    }
}
