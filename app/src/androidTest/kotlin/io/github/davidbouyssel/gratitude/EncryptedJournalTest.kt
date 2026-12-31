package io.github.davidbouyssel.gratitude

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.davidbouyssel.gratitude.data.JournalStore
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.security.JournalLockedException
import io.github.davidbouyssel.gratitude.security.KeystoreCipher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Real SQLCipher and real Keystore: only meaningful on a device or an emulator. */
class EncryptedJournalTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "test-journal.db"
    private val alias = "test_journal_key"
    private val secret = "merci pour ce secret bien garde"
    private val keyFile get() = File(context.noBackupFilesDir, "$name.key")

    private fun store() = JournalStore(context, name, { KeystoreCipher(alias) })

    @Before
    @After
    fun clean() {
        context.deleteDatabase(name)
        keyFile.delete()
        KeystoreCipher(alias).destroy()
    }

    private fun writeSecret() = runBlocking {
        val store = store()
        store.open().saveDay(LocalDate.now(), listOf(GratitudeDraft(recipientId = "recipient.friend", text = secret)))
        // Inspect the files while the write-ahead log still exists, then after closing.
        assertNoPlainText()
        store.close()
        assertNoPlainText()
    }

    private fun assertNoPlainText() {
        val files = context.getDatabasePath(name).parentFile!!.listFiles { file -> file.name.startsWith(name) }!!
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val content = String(file.readBytes(), Charsets.ISO_8859_1)
            assertFalse("${file.name} contains the gratitude in clear", secret in content)
            assertFalse("${file.name} is a plain SQLite file", content.startsWith("SQLite format 3"))
            assertFalse("${file.name} exposes the schema", "CREATE TABLE" in content)
        }
    }

    @Test
    fun journalIsUnreadableOnDiskAndReadableAfterReopening() = runBlocking {
        writeSecret()
        val reopened = store()
        assertEquals(listOf(secret), reopened.open().observeAll().first().map { it.text })
        reopened.close()
    }

    @Test
    fun losingTheKeystoreKeyLocksTheJournalWithoutErasingIt() {
        writeSecret()
        val before = context.getDatabasePath(name).readBytes()
        KeystoreCipher(alias).destroy()

        assertThrows(JournalLockedException::class.java) { runBlocking { store().open() } }
        assertArrayEquals(before, context.getDatabasePath(name).readBytes())
    }

    @Test
    fun anotherKeyCannotOpenTheJournal() {
        writeSecret()
        val before = context.getDatabasePath(name).readBytes()
        keyFile.writeBytes(KeystoreCipher(alias).encrypt(ByteArray(32) { 7 }))

        assertThrows(JournalLockedException::class.java) { runBlocking { store().open() } }
        assertArrayEquals(before, context.getDatabasePath(name).readBytes())
    }

    @Test
    fun keystoreKeyCannotBeExported() {
        val cipher = KeystoreCipher(alias)
        cipher.encrypt(ByteArray(32))
        val key = cipher.existingKey()
        assertNotNull(key)
        assertNull(key!!.encoded)
    }
}
