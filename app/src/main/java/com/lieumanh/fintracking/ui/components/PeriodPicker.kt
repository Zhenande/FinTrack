package com.lieumanh.fintracking.ui.components

import com.lieumanh.fintracking.R

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lieumanh.fintracking.ui.theme.LocalLanguage
import com.lieumanh.fintracking.ui.theme.tr
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    val fromMillis: Long get() = start.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val toExclusiveMillis: Long get() = endInclusive.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

val DateRangeSaver = Saver<DateRange, List<String>>(
    save = { listOf(it.start.toString(), it.endInclusive.toString()) },
    restore = { DateRange(LocalDate.parse(it[0]), LocalDate.parse(it[1])) }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerButton(label: String, date: LocalDate, onDate: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    OutlinedButton(onClick = { open = true }, modifier = modifier) {
        Icon(Icons.Default.CalendarMonth, contentDescription = null)
        Text(label, modifier = Modifier.weight(1f, fill = false))
    }
    if (open) DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                open = false
            }) { Text(tr(R.string.app_ok)) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(tr(R.string.app_cancel)) } }
    ) { DatePicker(state = state) }
}

@Composable
fun PeriodPicker(
    range: DateRange,
    onRange: (DateRange) -> Unit,
    includeYear: Boolean = false,
    modifier: Modifier = Modifier
) {
    var custom by rememberSaveable { mutableStateOf(false) }
    val month = YearMonth.from(range.start)
    val locale = if (LocalLanguage.current == "VI") Locale.forLanguageTag("vi-VN") else Locale.ENGLISH
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = {
            val previous = month.minusMonths(1)
            onRange(DateRange(previous.atDay(1), previous.atEndOfMonth()))
            custom = false
        }) { Icon(Icons.Default.ChevronLeft, contentDescription = tr(R.string.app_previous_month)) }
        OutlinedButton(onClick = { custom = !custom }) {
            Text(if (custom) tr(R.string.app_custom_range)
                else range.start.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)))
        }
        IconButton(onClick = {
            val next = month.plusMonths(1)
            onRange(DateRange(next.atDay(1), next.atEndOfMonth()))
            custom = false
        }) { Icon(Icons.Default.ChevronRight, contentDescription = tr(R.string.app_next_month)) }
    }
    if (custom) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(androidx.compose.ui.unit.Dp(8f))) {
            DatePickerButton(range.start.toString(), range.start,
                { if (!it.isAfter(range.endInclusive)) onRange(range.copy(start = it)) },
                Modifier.weight(1f))
            DatePickerButton(range.endInclusive.toString(), range.endInclusive,
                { if (!it.isBefore(range.start)) onRange(range.copy(endInclusive = it)) },
                Modifier.weight(1f))
        }
        if (includeYear) {
            TextButton(onClick = {
                val year = LocalDate.now().year
                onRange(DateRange(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)))
                custom = false
            }) { Text(tr(R.string.app_this_year)) }
        }
    }
}
