package io.github.davidbouyssel.gratitude.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatisticsTest {
    private val today = LocalDate.of(2027, 1, 15)
    private var id = 0
    private fun on(date: LocalDate, recipient: String = "a", category: String? = null, text: String = "x") =
        Gratitude("${id++}", date, 0, recipient, text, category)

    private fun daysAgo(vararg days: Long) = days.map { on(today.minusDays(it)) }

    @Test
    fun `an empty journal gives zeros`() {
        val regularity = Statistics.regularity(emptyList(), today)
        assertEquals(0, regularity.currentStreak)
        assertEquals(0, regularity.bestStreak)
        assertEquals(PeriodStats(0, 0, emptyList(), emptyList(), emptyList()), Statistics.period(emptyList(), today, StatsPeriod.ALL))
    }

    @Test
    fun `streak counts consecutive days up to today`() {
        assertEquals(3, Statistics.regularity(daysAgo(0, 1, 2, 4, 5), today).currentStreak)
    }

    @Test
    fun `streak survives until the end of a day not written yet, not longer`() {
        assertEquals(2, Statistics.regularity(daysAgo(1, 2), today).currentStreak)
        assertEquals(0, Statistics.regularity(daysAgo(2, 3), today).currentStreak)
    }

    @Test
    fun `best streak is found in the past, several gratitudes a day count once`() {
        assertEquals(4, Statistics.regularity(daysAgo(0, 0, 0, 10, 11, 12, 12, 13), today).bestStreak)
    }

    @Test
    fun `months are listed in order, empty ones included`() {
        val all = listOf(on(today), on(today), on(LocalDate.of(2026, 11, 30)), on(LocalDate.of(2025, 1, 1)))
        val months = Statistics.regularity(all, today, monthCount = 3).months
        assertEquals(
            listOf(Count(YearMonth.of(2026, 11), 1), Count(YearMonth.of(2026, 12), 0), Count(YearMonth.of(2027, 1), 2)),
            months,
        )
    }

    @Test
    fun `thirty days include today and stop at the thirtieth`() {
        val stats = Statistics.period(daysAgo(0, 29, 30, 400), today, StatsPeriod.MONTH)
        assertEquals(2, stats.gratitudes)
        assertEquals(4, Statistics.period(daysAgo(0, 29, 30, 400), today, StatsPeriod.ALL).days)
    }

    @Test
    fun `recipients and categories are ranked, missing category included`() {
        val all = listOf(
            on(today, "friend", "love"), on(today, "friend"), on(today, "god", "love"), on(today, "friend", "love"),
        )
        val stats = Statistics.period(all, today, StatsPeriod.ALL)
        assertEquals(listOf(Count("friend", 3), Count("god", 1)), stats.recipients)
        assertEquals(listOf(Count("love", 3), Count<String?>(null, 1)), stats.categories)
    }

    @Test
    fun `frequent words ignore grammar, repetition and single uses`() {
        val texts = listOf(
            "Merci pour l'amitié et le jardin, jardin !",
            "Encore merci pour cette amitié",
            "Le JARDIN sous la pluie",
        )
        assertEquals(listOf(Count("amitié", 2), Count("jardin", 2)), FrequentWords.of(texts))
    }

    @Test
    fun `numbers and symbols are not words`() {
        assertEquals(emptyList<String>(), FrequentWords.words("2027 12345 😀😀 !!!! ----"))
    }
}
