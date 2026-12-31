package io.github.davidbouyssel.gratitude.reminder

import io.github.davidbouyssel.gratitude.settings.SettingsStore
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

interface ReminderAlarms {
    fun scheduleDaily(at: ZonedDateTime)
    fun cancelDaily()
}

interface ReminderNotifier {
    fun show()
}

/** Decides when to remind the user, and whether it is still useful when the time comes. */
class Reminders(
    private val settings: SettingsStore,
    private val alarms: ReminderAlarms,
    private val notifier: ReminderNotifier,
    private val hasEntryOn: suspend (LocalDate) -> Boolean,
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
) {
    /** To call whenever the settings, the clock or the installed version change. */
    suspend fun reschedule() {
        val current = settings.current()
        if (current.reminderEnabled) {
            alarms.scheduleDaily(nextOccurrence(now(), current.reminderTime))
        } else {
            alarms.cancelDaily()
        }
    }

    suspend fun onDailyAlarm() {
        if (!settings.current().reminderEnabled) return
        reschedule()
        if (!hasEntryOn(now().toLocalDate())) notifier.show()
    }

    companion object {
        /** Strictly after [now]. A time skipped by daylight saving moves to the next valid one. */
        fun nextOccurrence(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
            val today = now.toLocalDate().atTime(time).atZone(now.zone)
            return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
        }
    }
}
