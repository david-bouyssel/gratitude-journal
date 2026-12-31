package io.github.davidbouyssel.gratitude.domain

import java.time.LocalDate
import java.time.YearMonth

enum class StatsPeriod(val days: Long?) { MONTH(30), YEAR(365), ALL(null) }

/** @param key a label id, null for "no category". */
data class Count<T>(val key: T, val count: Int)

/** Habits over the whole journal, whatever the period on screen. */
data class Regularity(val currentStreak: Int, val bestStreak: Int, val months: List<Count<YearMonth>>)

data class PeriodStats(
    val days: Int,
    val gratitudes: Int,
    val recipients: List<Count<String>>,
    val categories: List<Count<String?>>,
    val words: List<Count<String>>,
)

object Statistics {
    fun regularity(all: List<Gratitude>, today: LocalDate, monthCount: Int = 6): Regularity {
        val days = all.map { it.date }.toSet()
        val perMonth = all.groupingBy { YearMonth.from(it.date) }.eachCount()
        val currentMonth = YearMonth.from(today)
        return Regularity(
            currentStreak = currentStreak(days, today),
            bestStreak = bestStreak(days),
            months = (monthCount - 1 downTo 0).map { back ->
                val month = currentMonth.minusMonths(back.toLong())
                Count(month, perMonth[month] ?: 0)
            },
        )
    }

    fun period(all: List<Gratitude>, today: LocalDate, period: StatsPeriod): PeriodStats {
        val from = period.days?.let { today.minusDays(it - 1) }
        val selected = all.filter { from == null || !it.date.isBefore(from) }
        return PeriodStats(
            days = selected.distinctBy { it.date }.size,
            gratitudes = selected.size,
            recipients = ranked(selected.map { it.recipientId }),
            categories = ranked(selected.map { it.categoryId }),
            words = FrequentWords.of(selected.map { it.text }),
        )
    }

    /** Not having written yet today does not break the streak. */
    private fun currentStreak(days: Set<LocalDate>, today: LocalDate): Int {
        val last = if (today in days) today else today.minusDays(1)
        return generateSequence(last) { it.minusDays(1) }.takeWhile { it in days }.count()
    }

    private fun bestStreak(days: Set<LocalDate>): Int =
        days.filter { it.minusDays(1) !in days }
            .maxOfOrNull { start -> generateSequence(start) { it.plusDays(1) }.takeWhile { it in days }.count() } ?: 0

    private fun <T> ranked(keys: List<T>): List<Count<T>> =
        keys.groupingBy { it }.eachCount().map { Count(it.key, it.value) }.sortedByDescending { it.count }
}
