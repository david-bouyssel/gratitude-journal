package io.github.davidbouyssel.gratitude.reminder

import io.github.davidbouyssel.gratitude.settings.SettingsStore
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

interface ReminderAlarms {
    fun scheduleDaily(at: ZonedDateTime)
    fun cancelDaily()

    /** @param day the day being reminded, given back when the alarm fires. */
    fun scheduleFollowUp(at: ZonedDateTime, day: LocalDate)
    fun cancelFollowUp()
}

interface ReminderNotifier {
    fun show()
    fun dismiss()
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
        if (!current.reminderEnabled || !current.followUpEnabled) alarms.cancelFollowUp()
    }

    suspend fun onDailyAlarm() {
        val current = settings.current()
        if (!current.reminderEnabled) return
        reschedule()
        val now = now()
        val day = now.toLocalDate()
        if (hasEntryOn(day)) return
        notifier.show()
        val followUp = now.plus(FOLLOW_UP_DELAY)
        // Past midnight it would talk about the wrong day.
        if (current.followUpEnabled && followUp.toLocalDate() == day) alarms.scheduleFollowUp(followUp, day)
    }

    /** Never plans another one: a single follow-up per day. */
    suspend fun onFollowUpAlarm(day: LocalDate) {
        val current = settings.current()
        if (!current.reminderEnabled || !current.followUpEnabled) return
        if (now().toLocalDate() == day && !hasEntryOn(day)) notifier.show()
    }

    /** Once today is written, nothing should ask for it any more. */
    suspend fun onJournalSaved() {
        if (hasEntryOn(now().toLocalDate())) {
            alarms.cancelFollowUp()
            notifier.dismiss()
        }
    }

    companion object {
        val FOLLOW_UP_DELAY: Duration = Duration.ofHours(1)

        /** Strictly after [now]. A time skipped by daylight saving moves to the next valid one. */
        fun nextOccurrence(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
            val today = now.toLocalDate().atTime(time).atZone(now.zone)
            return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
        }
    }
}
