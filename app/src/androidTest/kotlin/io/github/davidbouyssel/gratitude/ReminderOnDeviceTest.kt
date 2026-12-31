package io.github.davidbouyssel.gratitude

import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.content.getSystemService
import androidx.test.platform.app.InstrumentationRegistry
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.reminder.AndroidReminderNotifier
import io.github.davidbouyssel.gratitude.reminder.ReminderReceiver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The real alarm service, receiver, encrypted journal and notification, end to end. */
class ReminderOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as GratitudeApp
    private val notifications = app.getSystemService<NotificationManager>()!!

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        notifications.cancelAll()
        writeToday()
        runBlocking {
            app.services.settings.update { it.copy(reminderEnabled = true) }
            app.services.reminders.reschedule()
        }
    }

    @After
    fun tearDown() = runBlocking {
        app.services.settings.reset()
        app.services.reminders.reschedule()
        writeToday()
        notifications.cancelAll()
    }

    private fun writeToday(vararg texts: String) = runBlocking {
        app.services.journal.open()
            .saveDay(LocalDate.now(), texts.map { GratitudeDraft(recipientId = "recipient.friend", text = it) })
        Unit
    }

    private fun fireAlarm() =
        app.sendBroadcast(Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.DAILY))

    private fun reminderShown(timeout: Long): Boolean {
        val end = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < end) {
            if (notifications.activeNotifications.any { it.id == AndroidReminderNotifier.NOTIFICATION_ID }) return true
            SystemClock.sleep(100)
        }
        return false
    }

    @Test
    fun androidKeepsTheAlarm() {
        val dump = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("dumpsys alarm"))
            .use { it.readBytes().decodeToString() }
        assertTrue(ReminderReceiver.DAILY in dump)
    }

    @Test
    fun anEmptyDayIsReminded() {
        fireAlarm()
        assertTrue(reminderShown(timeout = 10_000))
    }

    @Test
    fun aWrittenDayIsLeftInPeace() {
        writeToday("merci")
        fireAlarm()
        assertFalse(reminderShown(timeout = 4_000))
    }
}
