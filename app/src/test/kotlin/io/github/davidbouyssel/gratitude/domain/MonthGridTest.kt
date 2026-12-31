package io.github.davidbouyssel.gratitude.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.YearMonth

class MonthGridTest {
    @Test
    fun `january 2027 starts on a friday`() {
        val month = YearMonth.of(2027, 1)
        assertEquals(4, MonthGrid.weeks(month, DayOfWeek.MONDAY).first().indexOf(month.atDay(1)))
        assertEquals(5, MonthGrid.weeks(month, DayOfWeek.SUNDAY).first().indexOf(month.atDay(1)))
    }

    @Test
    fun `every day appears once in its own column, for ten years`() {
        for (first in listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY)) {
            for (offset in 0L until 120) {
                val month = YearMonth.of(2024, 1).plusMonths(offset)
                val weeks = MonthGrid.weeks(month, first)
                assertEquals((1..month.lengthOfMonth()).map(month::atDay), weeks.flatten().filterNotNull())
                assertTrue(weeks.all { it.size == 7 })
                val columns = MonthGrid.weekDays(first)
                weeks.forEach { week -> week.forEachIndexed { i, day -> if (day != null) assertEquals(columns[i], day.dayOfWeek) } }
            }
        }
    }
}
