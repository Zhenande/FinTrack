package com.lieumanh.fintracking.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.lieumanh.fintracking.ui.components.money
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.math.BigInteger
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.atan2
import kotlin.math.hypot

private val donutStroke = 24.dp

@Composable
internal fun ReportDonut(
    slices: List<ReportSlice>,
    label: String,
    total: BigInteger,
    style: String,
    onSlice: (ReportSlice) -> Unit
) {
    val onSelect by rememberUpdatedState(onSlice)
    val sweeps = remember(slices) { slices.map { it.fraction.toDouble() * 360.0 } }
    val description = tr(R.string.app_breakdown_chart_description)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(218.dp)
                .semantics { contentDescription = description }
                .pointerInput(slices, sweeps) {
                    detectTapGestures { point ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = point - center
                        val radius = minOf(size.width, size.height) / 2f
                        val distance = hypot(delta.x, delta.y)
                        if (distance >= radius - donutStroke.toPx() && distance <= radius) {
                            val angle = (Math.toDegrees(atan2(delta.y.toDouble(), delta.x.toDouble())) + 450) % 360
                            var edge = 0.0
                            val index = sweeps.indexOfFirst { sweep ->
                                edge += sweep
                                angle < edge
                            }
                            slices.getOrNull(index)?.let(onSelect)
                        }
                    }
                }
        ) {
            val stroke = donutStroke.toPx()
            val diameter = size.minDimension - stroke
            val topLeft = center - Offset(diameter / 2, diameter / 2)
            var start = -90.0
            slices.forEachIndexed { index, slice ->
                val sweep = sweeps[index]
                drawArc(
                    color = Color(slice.category?.color ?: 0xFF5E82A3),
                    startAngle = start.toFloat(),
                    sweepAngle = sweep.toFloat(),
                    useCenter = false,
                    topLeft = topLeft, size = Size(diameter, diameter),
                    style = Stroke(width = stroke)
                )
                start += sweep
            }
        }
        Column(Modifier.widthIn(max = 152.dp).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            Text(money(total, style, appLocale()), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
internal fun TrendChart(trend: ReportTrend, range: DateRange, style: String) {
    val locale = appLocale()
    val incomeColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val selectedColor = MaterialTheme.colorScheme.secondaryContainer
    val buckets = trend.buckets
    var selected by remember(trend, range) { mutableIntStateOf(-1) }
    val income = tr(R.string.app_income)
    val expense = tr(R.string.app_expense)
    val description = tr(R.string.app_trend_chart_description)
    val crossesYear = range.start.year != range.endInclusive.year
    val labelIndices = remember(buckets.size) { listOf(0, buckets.lastIndex / 2, buckets.lastIndex).distinct() }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(money(trend.maximum, style, locale), style = MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().height(116.dp)
            .semantics { contentDescription = description }
            .pointerInput(buckets) {
                detectTapGestures { selected = (it.x / size.width * buckets.size).toInt().coerceIn(buckets.indices) }
            }) {
            val group = size.width / buckets.size
            val bar = group * 0.31f
            val height = size.height
            val max = trend.maximum.toDouble()
            if (selected in buckets.indices) {
                drawRect(selectedColor, Offset(selected * group, 0f), Size(group, height))
            }
            for (fraction in listOf(0f, 0.5f, 1f)) {
                val y = (height - 1f) * fraction
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y))
            }
            buckets.forEachIndexed { index, bucket ->
                val x = group * (index + 0.16f)
                val incomeHeight = height * (bucket.totals.income.toDouble() / max).toFloat()
                val expenseHeight = height * (bucket.totals.expense.toDouble() / max).toFloat()
                if (incomeHeight > 0f) drawRect(incomeColor, Offset(x, height - incomeHeight), Size(bar, incomeHeight))
                if (expenseHeight > 0f) drawRect(expenseColor,
                    Offset(x + group * 0.36f, height - expenseHeight), Size(bar, expenseHeight))
            }
        }
        Text(money(0, style, locale), style = MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labelIndices.forEachIndexed { position, index ->
                val align = when (position) {
                    0 -> TextAlign.Start
                    labelIndices.lastIndex -> TextAlign.End
                    else -> TextAlign.Center
                }
                Text(
                    bucketLabel(buckets[index], trend.interval, crossesYear, compact = true),
                    Modifier.weight(1f), textAlign = align, style = MaterialTheme.typography.labelSmall
                )
            }
        }
        val current = buckets.getOrNull(selected)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { selected-- }, enabled = selected > 0) {
                Icon(Icons.Default.ChevronLeft, tr(R.string.app_previous_bar))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (current == null) tr(R.string.app_select_trend_bar)
                    else bucketLabel(current, trend.interval, true, compact = false),
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center
                )
                val incomeText = if (current == null) income else tr(R.string.app_chart_amount, income,
                    money(current.totals.income, style, locale))
                val expenseText = if (current == null) expense else tr(R.string.app_chart_amount, expense,
                    money(current.totals.expense, style, locale))
                Text("● " + incomeText, color = incomeColor, style = MaterialTheme.typography.bodySmall)
                Text("● " + expenseText, color = expenseColor, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { selected++ }, enabled = selected < buckets.lastIndex) {
                Icon(Icons.Default.ChevronRight, tr(R.string.app_next_bar))
            }
        }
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
