package io.github.davidbouyssel.gratitude

import io.github.davidbouyssel.gratitude.backup.BackupReader
import io.github.davidbouyssel.gratitude.backup.BackupWriter
import io.github.davidbouyssel.gratitude.backup.ReadResult
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Each Android version brings its own cryptography: a protected file must open on all of them. */
class BackupOnDeviceTest {
    private val today = LocalDate.of(2027, 1, 15)
    private fun resource(name: String) = checkNotNull(javaClass.classLoader?.getResource(name)).readBytes()

    @Test
    fun aFileProtectedElsewhereOpensHere() {
        val plain = BackupReader.read(resource("backup-v1.json"), null, today)
        assertEquals(plain, BackupReader.read(resource("backup-v1-protected.json"), "un été à Nîmes", today))
    }

    @Test
    fun aFileProtectedHereOpensHere() {
        val plain = BackupReader.read(resource("backup-v1.json"), null, today) as ReadResult.Content
        val file = BackupWriter.write(plain.snapshot, "사랑과 감사 2027")
        assertEquals(plain, BackupReader.read(file, "사랑과 감사 2027", today))
        assertEquals(ReadResult.WrongPassword, BackupReader.read(file, "사랑과 감사 2028", today))
    }
}
