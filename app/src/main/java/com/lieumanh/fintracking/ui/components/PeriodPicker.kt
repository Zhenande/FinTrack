package com.lieumanh.fintracking.ui.components

import android.content.res.Configuration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.domain.CalendarPeriod
import com.lieumanh.fintracking.domain.DateRange
import com.lieumanh.fintracking.ui.theme.appLocale
import com.lieumanh.fintracking.ui.theme.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

val DateRangeSaver = Saver<DateRange, List<String>>(
    save = { listOf(it.start.toString(), it.endInclusive.toString()) },
    restore = { DateRange(LocalDate.parse(it[0]), LocalDate.parse(it[1])) }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerButton(label: String, date: LocalDate, onDate: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    DatePickerField(date, onDate) { open ->
        OutlinedButton(onClick = open, modifier = modifier) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null)
            Text(label, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerField(
    date: LocalDate,
    onDate: (LocalDate) -> Unit,
    extraContent: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    trigger: @Composable (open: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    trigger { open = true }
    if (open) {
        val locale = appLocale()
        val systemConfiguration = LocalConfiguration.current
        val context = LocalContext.current
        val configuration = remember(systemConfiguration, locale) {
            Configuration(systemConfiguration).apply { setLocale(locale) }
        }
        val localizedContext = remember(context, configuration) {
            context.createConfigurationContext(configuration)
        }
        CompositionLocalProvider(
            LocalConfiguration provides configuration,
            LocalContext provides localizedContext
        ) {
            key(date) {
                val state = rememberDatePickerState(
                    initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                )
                DatePickerDialog(
                    onDismissRequest = { open = false },
                    confirmButton = {
                        TextButton(onClick = {
                            state.selectedDateMillis?.let {
                                onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                            }
                            open = false
                        }) { Text(tr(R.string.app_ok)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { open = false }) { Text(tr(R.string.app_cancel)) }
                    }
                ) {
                    DatePicker(state = state)
                    extraContent?.invoke { open = false }
                }
            }
        }
    }
}

@Composable
fun PeriodNavigation(
    label: String,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onPrevious != null) IconButton(onClick = onPrevious) {
            Icon(Icons.Default.ChevronLeft, contentDescription = tr(R.string.app_previous_period))
        }
        Text(
            label, modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        if (onNext != null) IconButton(onClick = onNext) {
            Icon(Icons.Default.ChevronRight, contentDescription = tr(R.string.app_next_period))
        }
    }
}

@Composable
fun DateRangeFields(range: DateRange, onRange: (DateRange) -> Unit) {
    val locale = appLocale()
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        DatePickerButton(
            tr(R.string.app_date_from, format.format(range.start)), range.start,
            { onRange(DateRange(it, maxOf(it, range.endInclusive))) }, Modifier.fillMaxWidth()
        )
        DatePickerButton(
            tr(R.string.app_date_to, format.format(range.endInclusive)), range.endInclusive,
            { onRange(DateRange(minOf(it, range.start), it)) }, Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun periodLabel(range: DateRange, period: CalendarPeriod): String {
    val locale = appLocale()
    val short = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    return when (period) {
        CalendarPeriod.DAY -> short.format(range.start)
        CalendarPeriod.MONTH -> range.start.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        CalendarPeriod.YEAR -> range.start.format(DateTimeFormatter.ofPattern("yyyy", locale))
        else -> if (range.start == range.endInclusive) short.format(range.start)
            else tr(R.string.app_date_span, short.format(range.start), short.format(range.endInclusive))
    }
}
