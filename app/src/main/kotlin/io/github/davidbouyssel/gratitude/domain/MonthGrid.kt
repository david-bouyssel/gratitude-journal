package io.github.davidbouyssel.gratitude.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

object MonthGrid {
    /** Weeks of the month, seven cells each; null for the cells outside the month. */
    fun weeks(month: YearMonth, firstDayOfWeek: DayOfWeek): List<List<LocalDate?>> {
        val leading = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDayOfWeek.value, 7)
        val days = List<LocalDate?>(leading) { null } + (1..month.lengthOfMonth()).map(month::atDay)
        return days.chunked(7) { week -> List(7) { week.getOrNull(it) } }
    }

    fun weekDays(firstDayOfWeek: DayOfWeek): List<DayOfWeek> = List(7) { firstDayOfWeek.plus(it.toLong()) }
}
