package io.github.davidbouyssel.gratitude

import io.github.davidbouyssel.gratitude.data.JournalAccess
import io.github.davidbouyssel.gratitude.reminder.ReminderAlarms
import io.github.davidbouyssel.gratitude.reminder.ReminderNotifier
import io.github.davidbouyssel.gratitude.reminder.Reminders
import io.github.davidbouyssel.gratitude.security.AppLock
import io.github.davidbouyssel.gratitude.security.Authenticator
import io.github.davidbouyssel.gratitude.security.JournalLockedException
import io.github.davidbouyssel.gratitude.settings.SettingsStore
import java.time.LocalDate
import java.time.ZonedDateTime

/** Everything the UI needs from the outside. Tests build their own. */
class AppServices(
    val journal: JournalAccess,
    val settings: SettingsStore,
    alarms: ReminderAlarms,
    notifier: ReminderNotifier,
    /** Erases every trace of the app and closes it. Returns false when Android refuses. */
    val eraseEverything: () -> Boolean,
    val authenticator: Authenticator,
    val lock: AppLock = AppLock(),
    now: () -> ZonedDateTime = ZonedDateTime::now,
) {
    val today: () -> LocalDate = { now().toLocalDate() }

    val reminders = Reminders(settings, alarms, notifier, ::hasEntryOn, now)

    private suspend fun hasEntryOn(date: LocalDate): Boolean = try {
        journal.open().hasEntryOn(date)
    } catch (_: JournalLockedException) {
        false // Better one reminder too many: opening the app will explain the problem.
    }
}
