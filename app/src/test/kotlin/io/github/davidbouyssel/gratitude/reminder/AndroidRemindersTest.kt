package io.github.davidbouyssel.gratitude.reminder

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class AndroidRemindersTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val alarmManager = app.getSystemService<AlarmManager>()!!

    @Test
    fun `one inexact alarm at a time, waking the phone`() {
        val alarms = AndroidReminderAlarms(app)
        val at = ZonedDateTime.now().plusHours(2)
        alarms.scheduleDaily(at.minusHours(1))
        alarms.scheduleDaily(at)

        val alarm = shadowOf(alarmManager).scheduledAlarms.single()
        assertEquals(at.toInstant().toEpochMilli(), alarm.triggerAtMs)
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
        assertTrue(alarm.isAllowWhileIdle)
        assertEquals(ReminderReceiver::class.java.name, shadowOf(alarm.operation).savedIntent.component?.className)

        alarms.cancelDaily()
        assertEquals(0, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun `the follow-up is a separate alarm that remembers its day`() {
        val alarms = AndroidReminderAlarms(app)
        val at = ZonedDateTime.now().plusHours(1)
        alarms.scheduleDaily(at.plusDays(1))
        alarms.scheduleFollowUp(at, at.toLocalDate().minusDays(1))
        alarms.scheduleFollowUp(at, at.toLocalDate())
        val scheduled = shadowOf(alarmManager).scheduledAlarms
        assertEquals(2, scheduled.size)
        val intent = shadowOf(scheduled.minBy { it.triggerAtMs }.operation).savedIntent
        assertEquals(at.toLocalDate().toEpochDay(), intent.getLongExtra(ReminderReceiver.EXTRA_DAY, 0))

        alarms.cancelFollowUp()
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun `the notification opens the app and says nothing private`() {
        AndroidReminderNotifier(app).show()
        val notification = shadowOf(app.getSystemService<NotificationManager>()).allNotifications.single()
        assertEquals("Who or what would you like to thank today?", notification.extras.getString("android.text"))
        assertNotNull(notification.contentIntent)
    }

    @Test
    fun `restart, update and clock changes are listened to, by a private receiver`() {
        for (action in listOf(
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
        )) {
            val receivers = app.packageManager.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), 0)
            val ours = receivers.filter { it.activityInfo.name == RescheduleReceiver::class.java.name }
            assertEquals(action, 1, ours.size)
            assertFalse(ours.single().activityInfo.exported)
        }
    }
}
