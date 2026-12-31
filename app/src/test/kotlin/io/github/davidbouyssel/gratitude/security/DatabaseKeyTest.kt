package io.github.davidbouyssel.gratitude.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class DatabaseKeyTest {
    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var file: File
    private val cipher = InMemoryCipher()

    @Before
    fun setUp() {
        file = File(folder.root, "journal.key")
    }

    @Test
    fun `the same key comes back at every launch`() {
        val first = DatabaseKey(file, cipher).loadOrCreate(databaseExists = false)
        val second = DatabaseKey(file, cipher).loadOrCreate(databaseExists = true)
        assertEquals(DatabaseKey.KEY_BYTES, first.size)
        assertArrayEquals(first, second)
    }

    @Test
    fun `the key is never stored in clear`() {
        val key = DatabaseKey(file, cipher).loadOrCreate(databaseExists = false)
        val stored = file.readBytes().toList()
        assertFalse(stored.windowed(key.size).any { it == key.toList() })
        assertEquals(listOf("journal.key"), folder.root.list()!!.toList())
    }

    @Test
    fun `a missing key never replaces the key of an existing journal`() {
        assertThrows(JournalLockedException::class.java) {
            DatabaseKey(file, cipher).loadOrCreate(databaseExists = true)
        }
        assertFalse(file.exists())
    }

    @Test
    fun `a tampered key file is refused and left untouched`() {
        DatabaseKey(file, cipher).loadOrCreate(databaseExists = false)
        val tampered = file.readBytes().also { it[20] = (it[20] + 1).toByte() }
        file.writeBytes(tampered)

        assertThrows(JournalLockedException::class.java) {
            DatabaseKey(file, cipher).loadOrCreate(databaseExists = true)
        }
        assertArrayEquals(tampered, file.readBytes())
    }

    @Test
    fun `destroying the key makes the next one different`() {
        val first = DatabaseKey(file, cipher).loadOrCreate(databaseExists = false)
        DatabaseKey(file, cipher).destroy()
        val second = DatabaseKey(file, cipher).loadOrCreate(databaseExists = false)
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun `raw key uses the SQLCipher syntax`() {
        assertEquals("x'00ff10'", String(byteArrayOf(0, -1, 16).toSqlCipherRawKey()))
    }

    private class InMemoryCipher : KeyCipher {
        private var key: SecretKey? = null

        override fun encrypt(plain: ByteArray): ByteArray {
            val current = key ?: KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { key = it }
            return Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.ENCRYPT_MODE, current); iv + doFinal(plain) }
        }

        override fun decrypt(encrypted: ByteArray): ByteArray {
            val current = key ?: throw GeneralSecurityException("no key")
            return Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, current, GCMParameterSpec(128, encrypted, 0, 12))
                doFinal(encrypted, 12, encrypted.size - 12)
            }
        }

        override fun destroy() {
            key = null
        }
    }
}
