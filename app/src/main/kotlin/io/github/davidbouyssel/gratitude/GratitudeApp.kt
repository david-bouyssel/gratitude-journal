package io.github.davidbouyssel.gratitude

import android.app.ActivityManager
import android.app.Application
import androidx.core.content.getSystemService
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.davidbouyssel.gratitude.data.JournalStore
import io.github.davidbouyssel.gratitude.reminder.AndroidReminderAlarms
import io.github.davidbouyssel.gratitude.reminder.AndroidReminderNotifier
import io.github.davidbouyssel.gratitude.security.PhoneAuthenticator
import io.github.davidbouyssel.gratitude.settings.SettingsStore

class GratitudeApp : Application() {
    val services by lazy {
        AppServices(
            journal = JournalStore(this),
            settings = SettingsStore(PreferenceDataStoreFactory.create { preferencesDataStoreFile("settings") }),
            alarms = AndroidReminderAlarms(this),
            notifier = AndroidReminderNotifier(this),
            // Android itself removes the database, the Keystore key, the settings and the alarms.
            eraseEverything = { checkNotNull(getSystemService<ActivityManager>()).clearApplicationUserData() },
            authenticator = PhoneAuthenticator(this),
        )
    }
}
