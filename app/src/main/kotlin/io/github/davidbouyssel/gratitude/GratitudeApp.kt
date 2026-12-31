package io.github.davidbouyssel.gratitude

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.davidbouyssel.gratitude.data.JournalStore
import io.github.davidbouyssel.gratitude.settings.SettingsStore

class GratitudeApp : Application() {
    val journalStore by lazy { JournalStore(this) }
    val settingsStore by lazy {
        SettingsStore(PreferenceDataStoreFactory.create { preferencesDataStoreFile("settings") })
    }
}
