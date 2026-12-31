package io.github.davidbouyssel.gratitude.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.JournalRules.DayCheck
import io.github.davidbouyssel.gratitude.domain.LabelKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Runs on plain SQLite: SQLCipher needs a device, see EncryptedDatabaseTest in androidTest. */
@RunWith(AndroidJUnit4::class)
class JournalRepositoryTest {
    private val today = LocalDate.of(2027, 1, 15)
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), JournalDatabase::class.java,
    ).build()
    private val repository = JournalRepository(database) { today }

    @After
    fun close() = database.close()

    private fun draft(text: String, recipient: String = "recipient.friend", category: String? = null) =
        GratitudeDraft(recipientId = recipient, text = text, categoryId = category)

    @Test
    fun `saved gratitudes come back in order`() = runTest {
        repository.saveDay(today, listOf(draft("un"), draft("deux", category = "category.health"), draft("trois")))

        val day = repository.observeDay(today).first()
        assertEquals(listOf("un", "deux", "trois"), day.map { it.text })
        assertEquals(listOf(0, 1, 2), day.map { it.position })
        assertEquals("category.health", day[1].categoryId)
    }

    @Test
    fun `editing a day keeps ids and removes what was cleared`() = runTest {
        repository.saveDay(today, listOf(draft("un"), draft("deux")))
        val second = repository.observeDay(today).first()[1]

        repository.saveDay(today, listOf(GratitudeDraft(second.id, second.recipientId, "deux bis")))

        val day = repository.observeDay(today).first()
        assertEquals(listOf(second.copy(text = "deux bis", position = 0)), day)
    }

    @Test
    fun `clearing every slot empties the day`() = runTest {
        repository.saveDay(today, listOf(draft("un")))
        repository.saveDay(today, emptyList())
        assertFalse(repository.hasEntryOn(today))
    }

    @Test
    fun `an invalid day writes nothing and keeps the previous content`() = runTest {
        repository.saveDay(today, listOf(draft("un")))

        assertEquals(DayCheck.TooMany, repository.saveDay(today, List(4) { draft("n$it") }))
        assertTrue(repository.saveDay(today, listOf(draft("ok"), GratitudeDraft(text = "sans qui"))) is DayCheck.InvalidDrafts)
        assertEquals(DayCheck.FutureDay, repository.saveDay(today.plusDays(1), listOf(draft("demain"))))

        assertEquals(listOf("un"), repository.observeAll().first().map { it.text })
    }

    @Test
    fun `counts cover the requested period only`() = runTest {
        repository.saveDay(today, listOf(draft("un"), draft("deux")))
        repository.saveDay(today.minusDays(3), listOf(draft("trois")))
        repository.saveDay(today.minusDays(40), listOf(draft("quatre")))

        assertEquals(
            mapOf(today to 2, today.minusDays(3) to 1),
            repository.observeCounts(today.minusDays(14), today).first(),
        )
    }

    @Test
    fun `built-in labels are available from the first launch`() = runTest {
        assertEquals(BuiltInLabels.all.toSet(), repository.observeLabels().first().toSet())
    }

    @Test
    fun `custom labels can be added, renamed and hidden`() = runTest {
        val label = repository.addLabel(LabelKind.RECIPIENT, "  Tante   Zoé ")
        assertEquals("Tante Zoé", label.customName)

        repository.renameLabel(label.id, "Zoé")
        repository.setLabelHidden(label.id, true)

        val stored = repository.observeLabels().first().single { it.id == label.id }
        assertEquals("Zoé", stored.customName)
        assertTrue(stored.hidden)
    }

    @Test
    fun `hiding a built-in label survives the next launch`() = runTest {
        repository.observeLabels().first()
        repository.setLabelHidden("recipient.god", true)
        assertTrue(repository.observeLabels().first().single { it.id == "recipient.god" }.hidden)
    }

    @Test
    fun `built-in labels can be neither renamed nor deleted`() = runTest {
        repository.observeLabels().first()
        repository.renameLabel("recipient.friend", "Copain")
        assertFalse(repository.deleteLabel("recipient.friend"))
        assertEquals(null, repository.observeLabels().first().single { it.id == "recipient.friend" }.customName)
    }

    @Test
    fun `a used custom label cannot be deleted, an unused one can`() = runTest {
        val used = repository.addLabel(LabelKind.RECIPIENT, "Marie")
        val unused = repository.addLabel(LabelKind.CATEGORY, "Musique")
        repository.saveDay(today, listOf(draft("merci", recipient = used.id)))

        assertFalse(repository.deleteLabel(used.id))
        assertTrue(repository.deleteLabel(unused.id))
        assertEquals(setOf(used.id), repository.observeUsedLabelIds().first())
    }

    @Test
    fun `an unknown recipient is refused by the database`() {
        assertThrows(SQLiteConstraintException::class.java) {
            kotlinx.coroutines.runBlocking { repository.saveDay(today, listOf(draft("x", recipient = "nobody"))) }
        }
    }
}
