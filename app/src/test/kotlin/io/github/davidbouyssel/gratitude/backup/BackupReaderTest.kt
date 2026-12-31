package io.github.davidbouyssel.gratitude.backup

import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.JournalSnapshot
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class BackupReaderTest {
    private val today = LocalDate.of(2027, 1, 15)
    private fun resource(name: String) = checkNotNull(javaClass.getResource("/$name")).readBytes()
    private fun read(bytes: ByteArray, password: String? = null) = BackupReader.read(bytes, password, today)
    private fun read(json: String) = read(json.toByteArray())

    private fun file(gratitudes: String, recipients: String = "", version: Int = 1) = """
        {"format":"gratitude-journal","version":$version,"exportedAt":"2027-01-01T00:00:00Z",
         "recipients":[$recipients],"categories":[],"gratitudes":[$gratitudes]}"""

    private fun record(id: String = "a", date: String = "2027-01-01", recipient: String = "recipient.friend", text: String = "x") =
        """{"id":"$id","date":"$date","recipient":"$recipient","text":"$text"}"""

    /** These files stand for all those already exported by users: they must stay readable for ever. */
    @Test
    fun `files exported by version 1 stay readable`() {
        val plain = read(resource("backup-v1.json")) as ReadResult.Content
        assertEquals(0, plain.unusable)
        assertEquals(listOf("le \"café\"\nà deux ☕", "家族と公園", "son aide"), plain.snapshot.gratitudes.map { it.text })
        assertEquals(listOf("marie-id", "recipient.god", "recipient.friend"), plain.snapshot.gratitudes.map { it.recipientId })
        assertEquals("Marie", plain.snapshot.labels.single { it.id == "marie-id" }.customName)
        assertTrue(plain.snapshot.labels.single { it.id == "recipient.friend" }.hidden)

        val protected = resource("backup-v1-protected.json")
        assertEquals(ReadResult.PasswordNeeded, read(protected))
        assertEquals(ReadResult.WrongPassword, read(protected, "un ete a Nimes"))
        assertEquals(plain, read(protected, "un été à Nîmes"))
    }

    @Test
    fun `what is written is what is read`() {
        val snapshot = JournalSnapshot(
            BuiltInLabels.all + Label("m", LabelKind.CATEGORY, "Musique", hidden = true),
            listOf(
                Gratitude("1", today, 0, "recipient.god", "un"),
                Gratitude("2", today, 1, "recipient.self", "deux", "m"),
            ),
        )
        for (password in listOf(null, "mot de passe")) {
            assertEquals(ReadResult.Content(snapshot, 0), read(BackupWriter.write(snapshot, password), password))
        }
    }

    @Test
    fun `other files are recognized as such`() {
        for (content in listOf("", "bonjour", "[]", "{}", "null", "{\"format\":\"other\",\"version\":1}", "{\"format\":\"gratitude-journal\"}")) {
            assertEquals(content, ReadResult.NotABackup, read(content))
        }
        assertEquals(ReadResult.NotABackup, read(ByteArray(1000) { it.toByte() }))
    }

    @Test
    fun `a file from the future asks for an update`() {
        assertEquals(ReadResult.NewerVersion, read(file("", version = 2)))
    }

    @Test
    fun `entries breaking the rules are left out and counted`() {
        val result = read(
            file(
                listOf(
                    record("ok"), record("future", date = "2027-01-16"), record("bad date", date = "2027-02-30"),
                    record("blank", text = "  "), record("long", text = "x".repeat(1001)), record("ok"), record(""),
                    record("2"), record("3"), record("4"),
                ).joinToString(","),
            ),
        ) as ReadResult.Content
        // "ok" appears twice and uses two of the three places of the day.
        assertEquals(listOf("ok", "2"), result.snapshot.gratitudes.map { it.id })
        assertEquals(8, result.unusable)
    }

    @Test
    fun `damaged files never crash the app`() {
        val random = Random(42)
        val plain = resource("backup-v1.json")
        repeat(3000) {
            val damaged = when (it % 3) {
                0 -> plain.copyOf(random.nextInt(plain.size))
                1 -> plain.copyOf().also { bytes -> repeat(5) { bytes[random.nextInt(bytes.size)] = random.nextInt().toByte() } }
                else -> plain.toMutableList().also { bytes -> repeat(3) { bytes.removeAt(random.nextInt(bytes.size)) } }.toByteArray()
            }
            read(damaged)
        }
        val protected = resource("backup-v1-protected.json").decodeToString()
        assertEquals(ReadResult.NotABackup, read(protected.replace("\"salt\": \"", "\"salt\": \"!!").toByteArray(), "x"))
        assertEquals(ReadResult.WrongPassword, read(protected.replace("600000", "2000000000").toByteArray(), "x"))
    }
}
