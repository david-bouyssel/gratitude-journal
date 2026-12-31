package io.github.davidbouyssel.gratitude.data

import android.content.Context
import androidx.room.Room
import io.github.davidbouyssel.gratitude.security.DatabaseKey
import io.github.davidbouyssel.gratitude.security.JournalLockedException
import io.github.davidbouyssel.gratitude.security.KeyCipher
import io.github.davidbouyssel.gratitude.security.KeystoreCipher
import io.github.davidbouyssel.gratitude.security.toSqlCipherRawKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

interface JournalAccess {
    /** @throws JournalLockedException when the journal exists but cannot be decrypted. */
    suspend fun open(): JournalRepository
}

/** Opens the encrypted journal, once, away from the main thread. */
class JournalStore(
    private val context: Context,
    private val databaseName: String = "journal.db",
    cipher: () -> KeyCipher = { KeystoreCipher() },
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : JournalAccess {
    private val mutex = Mutex()
    private val key by lazy { DatabaseKey(File(context.noBackupFilesDir, "$databaseName.key"), cipher()) }
    private var database: JournalDatabase? = null
    private var repository: JournalRepository? = null

    override suspend fun open(): JournalRepository = withContext(dispatcher) {
        mutex.withLock { repository ?: openEncrypted() }
    }

    suspend fun close() = withContext(dispatcher) {
        mutex.withLock { closeQuietly() }
    }

    private fun openEncrypted(): JournalRepository {
        System.loadLibrary("sqlcipher")
        val rawKey = key.loadOrCreate(databaseExists = context.getDatabasePath(databaseName).exists())
        val opened = Room.databaseBuilder(context, JournalDatabase::class.java, databaseName)
            .openHelperFactory(SupportOpenHelperFactory(rawKey.toSqlCipherRawKey()))
            .build()
        try {
            opened.openHelper.writableDatabase // Fails here, not on a random screen, when the key is wrong.
        } catch (e: android.database.SQLException) {
            opened.close()
            throw JournalLockedException(e)
        }
        database = opened
        return JournalRepository(opened).also { repository = it }
    }

    private fun closeQuietly() {
        database?.close()
        database = null
        repository = null
    }
}
