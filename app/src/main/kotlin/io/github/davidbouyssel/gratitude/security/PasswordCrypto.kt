package io.github.davidbouyssel.gratitude.security

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-based encryption with the platform's own cryptography: PBKDF2-HMAC-SHA256 slows down
 * guessing, AES-256-GCM encrypts and detects any change to the file or a wrong password.
 */
object PasswordCrypto {
    const val MIN_PASSWORD_LENGTH = 8
    const val DEFAULT_ITERATIONS = 600_000

    /** Bounds accepted from a file: a forged one must neither weaken the key nor freeze the phone. */
    val acceptedIterations = 100_000..5_000_000

    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256

    class Sealed(val iterations: Int, val salt: ByteArray, val iv: ByteArray, val data: ByteArray)

    fun seal(plain: ByteArray, password: String, random: SecureRandom = SecureRandom()): Sealed {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, iv, DEFAULT_ITERATIONS)
        return Sealed(DEFAULT_ITERATIONS, salt, iv, cipher.doFinal(plain))
    }

    /** @throws GeneralSecurityException when the password is wrong or the content was altered. */
    @Throws(GeneralSecurityException::class)
    fun open(sealed: Sealed, password: String): ByteArray {
        if (sealed.iterations !in acceptedIterations || sealed.salt.size != SALT_BYTES || sealed.iv.size != IV_BYTES) {
            throw GeneralSecurityException("Unsupported encryption parameters")
        }
        return cipher(Cipher.DECRYPT_MODE, password, sealed.salt, sealed.iv, sealed.iterations).doFinal(sealed.data)
    }

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray, iterations: Int): Cipher {
        // The same accented password may be typed in several Unicode forms depending on the keyboard.
        val characters = Normalizer.normalize(password, Normalizer.Form.NFC).toCharArray()
        val spec = PBEKeySpec(characters, salt, iterations, KEY_BITS)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            characters.fill('\u0000')
        }
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            key.fill(0)
        }
    }
}
