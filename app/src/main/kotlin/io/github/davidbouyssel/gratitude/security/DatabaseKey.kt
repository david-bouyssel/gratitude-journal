package io.github.davidbouyssel.gratitude.security

import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.SecureRandom

/** The journal exists but its key cannot be read. Never handled by silently erasing the data. */
class JournalLockedException(cause: Throwable? = null) : Exception("The journal key is unavailable", cause)

/**
 * The random 256-bit key of the database. Only its encrypted form is stored, in [file];
 * the key that encrypts it lives in the Android Keystore.
 */
class DatabaseKey(
    private val file: File,
    private val cipher: KeyCipher,
    private val random: SecureRandom = SecureRandom(),
) {
    /**
     * @param databaseExists when true, a missing key is an error: creating a new one
     * would make the existing journal unreadable for good.
     */
    fun loadOrCreate(databaseExists: Boolean): ByteArray {
        if (!file.exists()) {
            if (databaseExists) throw JournalLockedException()
            return create()
        }
        return try {
            cipher.decrypt(file.readBytes()).also {
                if (it.size != KEY_BYTES) throw GeneralSecurityException("Unexpected key size")
            }
        } catch (e: GeneralSecurityException) {
            throw JournalLockedException(e)
        } catch (e: IOException) {
            throw JournalLockedException(e)
        }
    }

    fun destroy() {
        file.delete()
        cipher.destroy()
    }

    private fun create(): ByteArray {
        val key = ByteArray(KEY_BYTES).also(random::nextBytes)
        // Write then rename: a crash never leaves a half-written key.
        val temporary = File(file.path + ".tmp")
        temporary.outputStream().use {
            it.write(cipher.encrypt(key))
            it.fd.sync()
        }
        if (!temporary.renameTo(file)) throw IOException("Cannot store the journal key")
        return key
    }

    companion object {
        const val KEY_BYTES = 32
    }
}

/** SQLCipher's raw key syntax: the key is already random, so no password derivation is needed. */
fun ByteArray.toSqlCipherRawKey(): ByteArray =
    joinToString("", prefix = "x'", postfix = "'") { "%02x".format(it) }.toByteArray(Charsets.US_ASCII)
