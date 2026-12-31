package com.lieumanh.fintracking

import com.lieumanh.fintracking.domain.CalendarPeriod
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarPeriodTest {
    @Test fun leapMonthAndYearTransitions() {
        val leap = CalendarPeriod.MONTH.containing(LocalDate.of(2024, 2, 29))
        assertEquals(LocalDate.of(2024, 2, 1), leap.start)
        assertEquals(LocalDate.of(2024, 2, 29), leap.endInclusive)
        val december = CalendarPeriod.MONTH.containing(LocalDate.of(2026, 12, 31))
        assertEquals(LocalDate.of(2027, 1, 1), CalendarPeriod.MONTH.shift(december, 1).start)
        val year = CalendarPeriod.YEAR.containing(LocalDate.of(2024, 2, 29))
        assertEquals(LocalDate.of(2024, 12, 31), year.endInclusive)
        assertEquals(LocalDate.of(2023, 1, 1), CalendarPeriod.YEAR.shift(year, -1).start)
    }

    @Test fun weekUsesRequestedStartAndSpansYearBoundary() {
        val day = LocalDate.of(2027, 1, 1)
        val monday = CalendarPeriod.WEEK.containing(day, DayOfWeek.MONDAY)
        val sunday = CalendarPeriod.WEEK.containing(day, DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 12, 28), monday.start)
        assertEquals(LocalDate.of(2027, 1, 3), monday.endInclusive)
        assertEquals(LocalDate.of(2026, 12, 27), sunday.start)
        assertEquals(LocalDate.of(2027, 1, 2), sunday.endInclusive)
    }
}
