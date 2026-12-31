package com.lieumanh.fintracking.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters.previousOrSame

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    fun fromMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        start.atStartOfDay(zone).toInstant().toEpochMilli()

    fun toExclusiveMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        endInclusive.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

enum class CalendarPeriod {
    DAY, WEEK, MONTH, YEAR, CUSTOM;

    fun containing(day: LocalDate, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): DateRange =
        when (this) {
            DAY, CUSTOM -> DateRange(day, day)
            WEEK -> day.with(previousOrSame(firstDayOfWeek)).let { DateRange(it, it.plusDays(6)) }
            MONTH -> YearMonth.from(day).let { DateRange(it.atDay(1), it.atEndOfMonth()) }
            YEAR -> DateRange(day.withDayOfYear(1), LocalDate.of(day.year, 12, 31))
        }

    fun shift(range: DateRange, direction: Long): DateRange = when (this) {
        DAY -> containing(range.start.plusDays(direction))
        WEEK -> DateRange(range.start.plusWeeks(direction), range.endInclusive.plusWeeks(direction))
        MONTH -> containing(range.start.plusMonths(direction))
        YEAR -> containing(range.start.plusYears(direction))
        CUSTOM -> range
    }
}
