package io.github.davidbouyssel.gratitude.domain

import io.github.davidbouyssel.gratitude.domain.LabelRules.NameError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelRulesTest {
    @Test
    fun `blank and too long names are refused`() {
        assertEquals(NameError.BLANK, LabelRules.check("  \n ", emptyList()))
        assertEquals(NameError.TOO_LONG, LabelRules.check("x".repeat(LabelRules.MAX_NAME_LENGTH + 1), emptyList()))
        assertNull(LabelRules.check("x".repeat(LabelRules.MAX_NAME_LENGTH), emptyList()))
    }

    @Test
    fun `duplicates are found whatever the case, spacing or unicode form`() {
        val existing = listOf("Tante Zoé")
        assertEquals(NameError.DUPLICATE, LabelRules.check(" tante   ZOE\u0301 ", existing))
        assertNull(LabelRules.check("Tante Zoe", existing))
    }

    @Test
    fun `built-in labels have unique ids and include the requested ones`() {
        val ids = BuiltInLabels.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.containsAll(listOf("recipient.spouse", "recipient.parent", "recipient.god")))
        assertTrue(BuiltInLabels.all.all { it.isBuiltIn })
    }
}
