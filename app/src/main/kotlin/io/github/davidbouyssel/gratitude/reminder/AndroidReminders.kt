package io.github.davidbouyssel.gratitude.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import io.github.davidbouyssel.gratitude.GratitudeApp
import io.github.davidbouyssel.gratitude.MainActivity
import io.github.davidbouyssel.gratitude.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/** Inexact alarms: no special permission, but the phone may group them to save battery. */
class AndroidReminderAlarms(private val context: Context) : ReminderAlarms {
    private val alarmManager = checkNotNull(context.getSystemService<AlarmManager>())

    override fun scheduleDaily(at: ZonedDateTime) = schedule(at, intent(ReminderReceiver.DAILY))

    override fun cancelDaily() = alarmManager.cancel(intent(ReminderReceiver.DAILY))

    override fun scheduleFollowUp(at: ZonedDateTime, day: LocalDate) =
        schedule(at, intent(ReminderReceiver.FOLLOW_UP, day))

    override fun cancelFollowUp() = alarmManager.cancel(intent(ReminderReceiver.FOLLOW_UP))

    private fun schedule(at: ZonedDateTime, intent: PendingIntent) =
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), intent)

    private fun intent(action: String, day: LocalDate? = null): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).setAction(action).apply {
            if (day != null) putExtra(ReminderReceiver.EXTRA_DAY, day.toEpochDay())
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** The text never quotes the journal: a notification can be read on a locked phone. */
class AndroidReminderNotifier(private val context: Context) : ReminderNotifier {
    private val manager = checkNotNull(context.getSystemService<NotificationManager>())

    override fun show() {
        // Before Android 13, only the activity knows the language chosen in the app.
        val texts = ContextCompat.getContextForLanguage(context)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, texts.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(texts.getString(R.string.reminder_title))
            .setContentText(texts.getString(R.string.reminder_text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification) // Ignored by Android when notifications are blocked.
    }

    override fun dismiss() = manager.cancel(NOTIFICATION_ID)

    companion object {
        const val CHANNEL = "daily_reminder"
        const val NOTIFICATION_ID = 1
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            DAILY -> runInBackground(context) { onDailyAlarm() }
            FOLLOW_UP -> {
                val day = LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DAY, 0))
                runInBackground(context) { onFollowUpAlarm(day) }
            }
        }
    }

    companion object {
        const val DAILY = "io.github.davidbouyssel.gratitude.DAILY_REMINDER"
        const val FOLLOW_UP = "io.github.davidbouyssel.gratitude.FOLLOW_UP_REMINDER"
        const val EXTRA_DAY = "day"
    }
}

/** Alarms do not survive a restart, an update or a change of clock. */
class RescheduleReceiver : BroadcastReceiver() {
    private val expected = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in expected) runInBackground(context) { reschedule() }
    }
}

private fun BroadcastReceiver.runInBackground(context: Context, work: suspend Reminders.() -> Unit) {
    val reminders = (context.applicationContext as GratitudeApp).services.reminders
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            reminders.work()
        } finally {
            pending.finish()
        }
    }
}
