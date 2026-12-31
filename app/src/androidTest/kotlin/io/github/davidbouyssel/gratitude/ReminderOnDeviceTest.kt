package io.github.davidbouyssel.gratitude

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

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

    /** Returns once the receiver has completely finished, however slow a freshly started emulator is. */
    private fun fireAlarm() {
        val finished = CountDownLatch(1)
        app.sendOrderedBroadcast(
            Intent(app, ReminderReceiver::class.java)
                .setAction(ReminderReceiver.DAILY)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
            null,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = finished.countDown()
            },
            null, 0, null, null,
        )
        assertTrue("The receiver never finished", finished.await(60, TimeUnit.SECONDS))
    }

    private fun diagnosis() = runBlocking {
        "allowed=${notifications.areNotificationsEnabled()} settings=${app.services.settings.current()} " +
            "written=${app.services.journal.open().hasEntryOn(LocalDate.now())} " +
            "channel=${notifications.getNotificationChannel(AndroidReminderNotifier.CHANNEL)} " +
            "active=${notifications.activeNotifications.map { it.id }}"
    }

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
        assertTrue(diagnosis(), reminderShown(timeout = 10_000))
    }

    @Test
    fun aWrittenDayIsLeftInPeace() {
        writeToday("merci")
        fireAlarm()
        assertFalse(reminderShown(timeout = 4_000))
    }
}
