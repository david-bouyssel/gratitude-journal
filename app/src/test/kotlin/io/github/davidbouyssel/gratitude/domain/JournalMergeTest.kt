package io.github.davidbouyssel.gratitude.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JournalMergeTest {
    private val day = LocalDate.of(2027, 1, 10)
    private var next = 0
    private fun g(id: String, position: Int = 0, text: String = id, recipient: String = "recipient.friend", date: LocalDate = day, category: String? = null) =
        Gratitude(id, date, position, recipient, text, category)

    private fun journal(vararg gratitudes: Gratitude, labels: List<Label> = BuiltInLabels.all) =
        JournalSnapshot(labels, gratitudes.toList())

    private fun merge(existing: JournalSnapshot, incoming: JournalSnapshot) =
        JournalMerge.merge(existing, incoming) { "new${next++}" }

    @Test
    fun `free places are filled after the existing gratitudes`() {
        val result = merge(journal(g("a"), g("b", 1)), journal(g("c"), g("d", 1)))
        assertEquals(listOf(g("c", 2)), result.newGratitudes)
        assertEquals(1, result.dayFull)
    }

    @Test
    fun `importing the same file twice adds nothing`() {
        val file = journal(g("a"), g("b", 1), g("c", date = day.minusDays(1)))
        val result = merge(file, file)
        assertEquals(emptyList<Gratitude>(), result.newGratitudes)
        assertEquals(3, result.alreadyPresent)
        assertEquals(0, result.dayFull)
    }

    @Test
    fun `a gratitude edited since the export keeps its new text`() {
        val result = merge(journal(g("a", text = "nouveau")), journal(g("a", text = "ancien")))
        assertTrue(result.newGratitudes.isEmpty())
        assertEquals(1, result.alreadyPresent)
    }

    @Test
    fun `the same content under another id is a duplicate`() {
        assertEquals(1, merge(journal(g("a", text = "x")), journal(g("z", text = "x"))).alreadyPresent)
    }

    @Test
    fun `a full day also counts duplicates as already present, not as left out`() {
        val existing = journal(g("a"), g("b", 1), g("c", 2))
        val result = merge(existing, journal(g("a"), g("d", 1)))
        assertEquals(1, result.alreadyPresent)
        assertEquals(1, result.dayFull)
    }

    @Test
    fun `custom labels with the same name are joined, whatever their case`() {
        val mine = Label("mine", LabelKind.RECIPIENT, "Marie")
        val theirs = Label("theirs", LabelKind.RECIPIENT, "MARIE")
        val category = Label("cat", LabelKind.CATEGORY, "Marie")
        val result = merge(
            journal(labels = BuiltInLabels.all + mine),
            journal(g("a", recipient = "theirs", category = "cat"), labels = BuiltInLabels.all + theirs + category),
        )
        assertEquals(listOf(category), result.newLabels)
        assertEquals("mine", result.newGratitudes.single().recipientId)
        assertEquals("cat", result.newGratitudes.single().categoryId)
    }

    @Test
    fun `an id already taken by another kind of label is replaced`() {
        val mine = Label("same", LabelKind.CATEGORY, "Musique")
        val theirs = Label("same", LabelKind.RECIPIENT, "Paul")
        val result = merge(
            journal(labels = BuiltInLabels.all + mine),
            journal(g("a", recipient = "same"), labels = listOf(theirs)),
        )
        assertEquals("new0", result.newLabels.single().id)
        assertEquals("new0", result.newGratitudes.single().recipientId)
    }

    @Test
    fun `a gratitude with an unknown recipient is kept under Other`() {
        val result = merge(journal(), journal(g("a", recipient = "vanished", category = "vanished")))
        assertEquals("recipient.other", result.newGratitudes.single().recipientId)
        assertEquals(null, result.newGratitudes.single().categoryId)
    }

    @Test
    fun `hidden choices of the journal are not changed`() {
        val hidden = BuiltInLabels.all.map { if (it.id == "recipient.god") it.copy(hidden = true) else it }
        assertTrue(merge(journal(labels = hidden), journal(g("a", recipient = "recipient.god"))).newLabels.isEmpty())
    }
}
