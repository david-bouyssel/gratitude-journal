package io.github.davidbouyssel.gratitude.backup

import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.JournalSnapshot
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BackupWriterTest {
    private val snapshot = JournalSnapshot(
        labels = listOf(
            Label("recipient.friend", LabelKind.RECIPIENT, hidden = true),
            Label("marie", LabelKind.RECIPIENT, "Marie"),
            Label("category.love", LabelKind.CATEGORY),
        ),
        gratitudes = listOf(
            Gratitude("g2", LocalDate.of(2027, 1, 15), 1, "recipient.friend", "deux"),
            Gratitude("g1", LocalDate.of(2027, 1, 15), 0, "marie", "le \"café\"\nà deux ☕", "category.love"),
        ),
    )
    private val now = Instant.parse("2027-01-15T19:00:00.123Z")

    /** This text is a contract with every file already exported: change it only by adding fields. */
    @Test
    fun `the readable format is stable`() {
        assertEquals(
            """
            {
                "format": "gratitude-journal",
                "version": 1,
                "exportedAt": "2027-01-15T19:00:00Z",
                "recipients": [
                    {
                        "id": "recipient.friend",
                        "hidden": true
                    },
                    {
                        "id": "marie",
                        "name": "Marie"
                    }
                ],
                "categories": [
                    {
                        "id": "category.love"
                    }
                ],
                "gratitudes": [
                    {
                        "id": "g1",
                        "date": "2027-01-15",
                        "recipient": "marie",
                        "text": "le \"café\"\nà deux ☕",
                        "category": "category.love"
                    },
                    {
                        "id": "g2",
                        "date": "2027-01-15",
                        "recipient": "recipient.friend",
                        "text": "deux"
                    }
                ]
            }
            """.trimIndent(),
            BackupWriter.write(snapshot, null, now).decodeToString(),
        )
    }

    @Test
    fun `a protected file shows nothing of the journal`() {
        val file = BackupWriter.write(snapshot, "mot de passe", now).decodeToString()
        assertTrue("gratitude-journal-encrypted" in file)
        for (secret in listOf("Marie", "café", "2027", "mot de passe", "recipient")) assertFalse(secret, secret in file)
    }
}
