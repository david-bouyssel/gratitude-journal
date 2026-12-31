package io.github.davidbouyssel.gratitude.backup

import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.JournalRules
import io.github.davidbouyssel.gratitude.domain.JournalSnapshot
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.domain.LabelRules
import io.github.davidbouyssel.gratitude.security.PasswordCrypto
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import java.security.GeneralSecurityException
import java.time.DateTimeException
import java.time.LocalDate
import java.util.Base64

sealed interface ReadResult {
    /** @param unusable entries dropped because they break the rules of the journal. */
    data class Content(val snapshot: JournalSnapshot, val unusable: Int) : ReadResult
    data object PasswordNeeded : ReadResult
    data object WrongPassword : ReadResult
    data object NotABackup : ReadResult
    data object NewerVersion : ReadResult
}

/** Reads a file that may come from anywhere: everything in it is checked, nothing is trusted. */
object BackupReader {
    const val MAX_FILE_BYTES = 20 * 1024 * 1024
    private const val MAX_ID_LENGTH = 64

    @Serializable
    private data class Header(val format: String = "", val version: Int = 0)

    fun read(bytes: ByteArray, password: String?, today: LocalDate): ReadResult = try {
        val text = bytes.decodeToString().removePrefix("\uFEFF")
        val header = backupJson.decodeFromString<Header>(text)
        when (header.format) {
            BackupFile.FORMAT -> readPlain(text, header.version, today)
            EncryptedBackupFile.FORMAT -> readEncrypted(text, header.version, password, today)
            else -> ReadResult.NotABackup
        }
    } catch (_: SerializationException) {
        ReadResult.NotABackup
    } catch (_: IllegalArgumentException) { // Invalid Base64 or value.
        ReadResult.NotABackup
    }

    private fun readEncrypted(text: String, version: Int, password: String?, today: LocalDate): ReadResult {
        if (version > EncryptedBackupFile.VERSION) return ReadResult.NewerVersion
        val file = backupJson.decodeFromString<EncryptedBackupFile>(text)
        if (password == null) return ReadResult.PasswordNeeded
        val base64 = Base64.getDecoder()
        val sealed = PasswordCrypto.Sealed(
            file.iterations, base64.decode(file.salt), base64.decode(file.iv), base64.decode(file.data),
        )
        val plain = try {
            PasswordCrypto.open(sealed, password).decodeToString()
        } catch (_: GeneralSecurityException) {
            return ReadResult.WrongPassword
        }
        val header = backupJson.decodeFromString<Header>(plain)
        return if (header.format == BackupFile.FORMAT) readPlain(plain, header.version, today) else ReadResult.NotABackup
    }

    private fun readPlain(text: String, version: Int, today: LocalDate): ReadResult {
        if (version > BackupFile.VERSION) return ReadResult.NewerVersion
        if (version < 1) return ReadResult.NotABackup
        val file = backupJson.decodeFromString<BackupFile>(text)
        val labels = (file.recipients.toLabels(LabelKind.RECIPIENT) + file.categories.toLabels(LabelKind.CATEGORY))
            .distinctBy { it.id }
        val positions = mutableMapOf<LocalDate, Int>()
        val gratitudes = file.gratitudes.mapNotNull { record ->
            val date = record.date.toDateOrNull()
            val draft = GratitudeDraft(recipientId = record.recipient, text = record.text)
            if (date == null || date.isAfter(today) || !record.id.isValidId() || JournalRules.checkDraft(draft) != null) {
                return@mapNotNull null
            }
            val position = positions.merge(date, 1, Int::plus)!! - 1
            if (position >= JournalRules.MAX_PER_DAY) return@mapNotNull null
            Gratitude(record.id, date, position, record.recipient, record.text.trim(), record.category)
        }.distinctBy { it.id }
        return ReadResult.Content(JournalSnapshot(labels, gratitudes), unusable = file.gratitudes.size - gratitudes.size)
    }

    private fun List<BackupFile.LabelRecord>.toLabels(kind: LabelKind): List<Label> {
        val builtIn = BuiltInLabels.all.filter { it.kind == kind }.associateBy { it.id }
        return mapNotNull { record ->
            val name = record.name?.let(LabelRules::clean)
            when {
                record.id in builtIn -> builtIn.getValue(record.id).copy(hidden = record.hidden)
                name.isNullOrEmpty() || name.length > LabelRules.MAX_NAME_LENGTH || !record.id.isValidId() -> null
                else -> Label(record.id, kind, name, record.hidden)
            }
        }
    }

    private fun String.isValidId() = isNotBlank() && length <= MAX_ID_LENGTH

    private fun String.toDateOrNull(): LocalDate? = try {
        LocalDate.parse(this)
    } catch (_: DateTimeException) {
        null
    }
}
