package io.github.davidbouyssel.gratitude.reminder

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.davidbouyssel.gratitude.settings.SettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class RemindersTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val scope = TestScope(UnconfinedTestDispatcher())
    private val paris = ZoneId.of("Europe/Paris")
    private var now = ZonedDateTime.of(2027, 1, 15, 18, 0, 0, 0, paris)
    private val written = mutableSetOf<LocalDate>()

    private val alarms = object : ReminderAlarms {
        var daily: ZonedDateTime? = null
        override fun scheduleDaily(at: ZonedDateTime) { daily = at }
        override fun cancelDaily() { daily = null }
        var followUp: Pair<ZonedDateTime, LocalDate>? = null
        override fun scheduleFollowUp(at: ZonedDateTime, day: LocalDate) { followUp = at to day }
        override fun cancelFollowUp() { followUp = null }
    }
    private val notifier = object : ReminderNotifier {
        var shown = 0
        override fun show() { shown++ }
        override fun dismiss() { shown = 0 }
    }
    private val settings by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { File(folder.root, "s.preferences_pb") })
    }
    private val reminders by lazy { Reminders(settings, alarms, notifier, { it in written }, { now }) }

    private suspend fun enable(time: LocalTime = LocalTime.of(20, 0)) {
        settings.update { it.copy(reminderEnabled = true, reminderTime = time) }
        reminders.reschedule()
    }

    @Test
    fun `nothing is planned until the user turns the reminder on`() = scope.runTest {
        reminders.reschedule()
        assertNull(alarms.daily)
        enable()
        assertEquals(now.withHour(20), alarms.daily)
    }

    @Test
    fun `turning it off cancels the alarm`() = scope.runTest {
        enable()
        settings.update { it.copy(reminderEnabled = false) }
        reminders.reschedule()
        assertNull(alarms.daily)
    }

    @Test
    fun `the alarm reminds and plans the next day`() = scope.runTest {
        enable()
        now = now.withHour(20).withMinute(4) // The phone was a little late.
        reminders.onDailyAlarm()
        assertEquals(1, notifier.shown)
        assertEquals(ZonedDateTime.of(2027, 1, 16, 20, 0, 0, 0, paris), alarms.daily)
    }

    @Test
    fun `no reminder on a day already written, but the next one is planned`() = scope.runTest {
        enable()
        written += now.toLocalDate()
        now = now.withHour(20)
        reminders.onDailyAlarm()
        assertEquals(0, notifier.shown)
        assertEquals(16, alarms.daily?.dayOfMonth)
    }

    @Test
    fun `an alarm received after turning the reminder off does nothing`() = scope.runTest {
        reminders.onDailyAlarm()
        assertEquals(0, notifier.shown)
        assertNull(alarms.daily)
    }

    @Test
    fun `an ignored reminder comes back once, one hour later`() = scope.runTest {
        enable()
        now = now.withHour(20).withMinute(4)
        reminders.onDailyAlarm()
        assertEquals(now.plusHours(1) to now.toLocalDate(), alarms.followUp)

        alarms.followUp = null // Fired.
        now = now.plusHours(1)
        reminders.onFollowUpAlarm(now.toLocalDate())
        assertEquals(2, notifier.shown)
        assertNull(alarms.followUp)
    }

    @Test
    fun `writing after the reminder cancels the follow-up and clears the notification`() = scope.runTest {
        enable()
        now = now.withHour(20)
        reminders.onDailyAlarm()
        reminders.onJournalSaved() // A past day was edited: today is still empty.
        assertEquals(1, notifier.shown)

        written += now.toLocalDate()
        reminders.onJournalSaved()
        assertNull(alarms.followUp)
        assertEquals(0, notifier.shown)
    }

    @Test
    fun `no follow-up when turned off, on a written day or on the next day`() = scope.runTest {
        enable()
        val day = now.toLocalDate()
        now = now.withHour(21)
        written += day
        reminders.onFollowUpAlarm(day)
        written.clear()
        reminders.onFollowUpAlarm(day.minusDays(1))
        settings.update { it.copy(followUpEnabled = false) }
        reminders.onFollowUpAlarm(day)
        reminders.onDailyAlarm()
        assertEquals(1, notifier.shown) // The daily one only.
        assertNull(alarms.followUp)
    }

    @Test
    fun `a late evening reminder has no follow-up after midnight`() = scope.runTest {
        enable(LocalTime.of(23, 30))
        now = now.withHour(23).withMinute(30)
        reminders.onDailyAlarm()
        assertEquals(1, notifier.shown)
        assertNull(alarms.followUp)
    }

    @Test
    fun `turning the follow-up off cancels the one already planned`() = scope.runTest {
        enable()
        now = now.withHour(20)
        reminders.onDailyAlarm()
        settings.update { it.copy(followUpEnabled = false) }
        reminders.reschedule()
        assertNull(alarms.followUp)
        assertEquals(16, alarms.daily?.dayOfMonth)
    }

    @Test
    fun `next occurrence is always in the future`() {
        val time = LocalTime.of(18, 0)
        assertEquals(now.plusDays(1), Reminders.nextOccurrence(now, time))
        assertEquals(now, Reminders.nextOccurrence(now.minusSeconds(1), time))
    }

    @Test
    fun `daylight saving keeps the wall clock time`() {
        // Clocks jump from 02:00 to 03:00 on 28 March 2027 in Paris.
        val eve = ZonedDateTime.of(2027, 3, 27, 21, 0, 0, 0, paris)
        assertEquals(LocalTime.of(20, 0), Reminders.nextOccurrence(eve, LocalTime.of(20, 0)).toLocalTime())
        val skipped = Reminders.nextOccurrence(eve, LocalTime.of(2, 30))
        assertEquals(LocalDate.of(2027, 3, 28), skipped.toLocalDate())
        assertEquals(LocalTime.of(3, 30), skipped.toLocalTime())
    }
}
