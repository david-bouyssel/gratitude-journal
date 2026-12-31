package io.github.davidbouyssel.gratitude.domain

import io.github.davidbouyssel.gratitude.domain.JournalRules.DayCheck
import io.github.davidbouyssel.gratitude.domain.JournalRules.DraftError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JournalRulesTest {
    private val today = LocalDate.of(2027, 1, 15)
    private fun draft(text: String = "Merci", recipient: String? = "recipient.friend") =
        GratitudeDraft(recipientId = recipient, text = text)

    @Test
    fun `today and past days are editable, future days are not`() {
        assertTrue(JournalRules.canEdit(today, today))
        assertTrue(JournalRules.canEdit(today.minusYears(5), today))
        assertFalse(JournalRules.canEdit(today.plusDays(1), today))
        assertEquals(DayCheck.FutureDay, JournalRules.checkDay(today.plusDays(1), today, listOf(draft())))
    }

    @Test
    fun `zero to three gratitudes are accepted`() {
        for (count in 0..3) {
            val result = JournalRules.checkDay(today, today, List(count) { draft("n$it") })
            assertEquals(count, (result as DayCheck.Valid).drafts.size)
        }
    }

    @Test
    fun `a fourth gratitude is refused`() {
        assertEquals(DayCheck.TooMany, JournalRules.checkDay(today, today, List(4) { draft() }))
    }

    @Test
    fun `empty slots are dropped and texts trimmed`() {
        val result = JournalRules.checkDay(today, today, listOf(GratitudeDraft(), draft("  Un café \n")))
        assertEquals(listOf(draft("Un café")), (result as DayCheck.Valid).drafts)
    }

    @Test
    fun `errors point at the faulty slot`() {
        val result = JournalRules.checkDay(
            today, today,
            listOf(draft(), draft(recipient = null), draft(text = "   ")),
        )
        assertEquals(
            mapOf(1 to DraftError.MISSING_RECIPIENT, 2 to DraftError.MISSING_TEXT),
            (result as DayCheck.InvalidDrafts).errors,
        )
    }

    @Test
    fun `text length limit is inclusive`() {
        assertEquals(null, JournalRules.checkDraft(draft("a".repeat(JournalRules.MAX_TEXT_LENGTH))))
        assertEquals(
            DraftError.TEXT_TOO_LONG,
            JournalRules.checkDraft(draft("a".repeat(JournalRules.MAX_TEXT_LENGTH + 1))),
        )
    }

    @Test
    fun `category is optional`() {
        assertEquals(null, JournalRules.checkDraft(draft().copy(categoryId = null)))
        assertEquals(null, JournalRules.checkDraft(draft().copy(categoryId = "category.health")))
    }
}
