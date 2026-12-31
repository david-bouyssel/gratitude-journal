package io.github.davidbouyssel.gratitude.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalTime

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** App preferences. Nothing from the journal goes here: this file is not encrypted. */
data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val reminderEnabled: Boolean = false,
    val reminderTime: LocalTime = LocalTime.of(20, 0),
    val followUpEnabled: Boolean = true,
    val lockEnabled: Boolean = false,
)

class SettingsStore(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<Settings> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)
        .distinctUntilChanged()

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        dataStore.edit { preferences ->
            val new = transform(read(preferences))
            preferences[THEME] = new.theme.name
            preferences[REMINDER_ENABLED] = new.reminderEnabled
            preferences[REMINDER_MINUTE] = new.reminderTime.hour * 60 + new.reminderTime.minute
            preferences[FOLLOW_UP] = new.followUpEnabled
            preferences[LOCK] = new.lockEnabled
        }
    }

    suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private fun read(preferences: Preferences): Settings {
        val defaults = Settings()
        return Settings(
            theme = ThemeChoice.entries.find { it.name == preferences[THEME] } ?: defaults.theme,
            reminderEnabled = preferences[REMINDER_ENABLED] ?: defaults.reminderEnabled,
            reminderTime = preferences[REMINDER_MINUTE]?.takeIf { it in 0 until 24 * 60 }
                ?.let { LocalTime.of(it / 60, it % 60) } ?: defaults.reminderTime,
            followUpEnabled = preferences[FOLLOW_UP] ?: defaults.followUpEnabled,
            lockEnabled = preferences[LOCK] ?: defaults.lockEnabled,
        )
    }

    internal companion object {
        val THEME = stringPreferencesKey("theme")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute_of_day")
        val FOLLOW_UP = booleanPreferencesKey("follow_up_enabled")
        val LOCK = booleanPreferencesKey("lock_enabled")
    }
}
