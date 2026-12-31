package io.github.davidbouyssel.gratitude.security

import io.github.davidbouyssel.gratitude.security.PasswordCrypto.Sealed
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.GeneralSecurityException

class PasswordCryptoTest {
    private val plain = "merci pour tout".toByteArray()
    private val password = "un été à Nîmes"

    @Test
    fun `the right password gives the content back`() {
        assertArrayEquals(plain, PasswordCrypto.open(PasswordCrypto.seal(plain, password), password))
    }

    @Test
    fun `accents typed in another unicode form still match`() {
        assertArrayEquals(plain, PasswordCrypto.open(PasswordCrypto.seal(plain, "e\u0301te\u0301 2027"), "été 2027"))
    }

    @Test
    fun `a wrong password is refused`() {
        val sealed = PasswordCrypto.seal(plain, password)
        assertThrows(GeneralSecurityException::class.java) { PasswordCrypto.open(sealed, "un ete a Nimes") }
    }

    @Test
    fun `any change to the content is detected`() {
        val sealed = PasswordCrypto.seal(plain, password)
        val altered = sealed.data.copyOf().also { it[0] = (it[0] + 1).toByte() }
        assertThrows(GeneralSecurityException::class.java) {
            PasswordCrypto.open(Sealed(sealed.iterations, sealed.salt, sealed.iv, altered), password)
        }
    }

    @Test
    fun `salt and iv are never reused`() {
        val first = PasswordCrypto.seal(plain, password)
        val second = PasswordCrypto.seal(plain, password)
        assertFalse(first.salt.contentEquals(second.salt))
        assertFalse(first.iv.contentEquals(second.iv))
        assertFalse(first.data.contentEquals(second.data))
        assertEquals(600_000, first.iterations)
    }

    @Test
    fun `parameters that would weaken the key or freeze the phone are refused`() {
        val sealed = PasswordCrypto.seal(plain, password)
        for (iterations in listOf(-1, 0, 1, 99_999, Int.MAX_VALUE)) {
            assertThrows(GeneralSecurityException::class.java) {
                PasswordCrypto.open(Sealed(iterations, sealed.salt, sealed.iv, sealed.data), password)
            }
        }
    }
}
