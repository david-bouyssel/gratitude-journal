package io.github.davidbouyssel.gratitude.backup

import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.JournalSnapshot
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.security.PasswordCrypto
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64

/** The export format. Any change must keep reading the files written by older versions. */
@Serializable
@OptIn(ExperimentalSerializationApi::class)
internal data class BackupFile(
    @EncodeDefault val format: String = FORMAT,
    @EncodeDefault val version: Int = VERSION,
    val exportedAt: String,
    val recipients: List<LabelRecord>,
    val categories: List<LabelRecord>,
    val gratitudes: List<GratitudeRecord>,
) {
    /** @param name only for the entries added by the user; built-in ones are translated by the app. */
    @Serializable
    data class LabelRecord(val id: String, val name: String? = null, val hidden: Boolean = false)

    @Serializable
    data class GratitudeRecord(
        val id: String,
        val date: String,
        val recipient: String,
        val text: String,
        val category: String? = null,
    )

    companion object {
        const val FORMAT = "gratitude-journal"
        const val VERSION = 1
    }
}

@Serializable
@OptIn(ExperimentalSerializationApi::class)
internal data class EncryptedBackupFile(
    @EncodeDefault val format: String = FORMAT,
    @EncodeDefault val version: Int = VERSION,
    @EncodeDefault val keyDerivation: String = "PBKDF2-HMAC-SHA256",
    val iterations: Int,
    val salt: String,
    @EncodeDefault val cipher: String = "AES-256-GCM",
    val iv: String,
    val data: String,
) {
    companion object {
        const val FORMAT = "gratitude-journal-encrypted"
        const val VERSION = 1
    }
}

internal val backupJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
}

object BackupWriter {
    /** @param password null for a readable file. */
    fun write(snapshot: JournalSnapshot, password: String?, now: Instant = Instant.now()): ByteArray {
        val plain = backupJson.encodeToString(snapshot.toFile(now)).encodeToByteArray()
        if (password == null) return plain
        val sealed = PasswordCrypto.seal(plain, password)
        val base64 = Base64.getEncoder()
        return backupJson.encodeToString(
            EncryptedBackupFile(
                iterations = sealed.iterations,
                salt = base64.encodeToString(sealed.salt),
                iv = base64.encodeToString(sealed.iv),
                data = base64.encodeToString(sealed.data),
            ),
        ).encodeToByteArray()
    }

    private fun JournalSnapshot.toFile(now: Instant) = BackupFile(
        exportedAt = now.truncatedTo(ChronoUnit.SECONDS).toString(),
        recipients = labels.records(LabelKind.RECIPIENT),
        categories = labels.records(LabelKind.CATEGORY),
        gratitudes = gratitudes.sortedWith(compareBy(Gratitude::date, Gratitude::position)).map {
            BackupFile.GratitudeRecord(it.id, it.date.toString(), it.recipientId, it.text, it.categoryId)
        },
    )

    private fun List<Label>.records(kind: LabelKind) =
        filter { it.kind == kind }.map { BackupFile.LabelRecord(it.id, it.customName, it.hidden) }
}
