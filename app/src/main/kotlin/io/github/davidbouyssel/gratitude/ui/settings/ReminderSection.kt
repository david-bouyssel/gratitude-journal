package io.github.davidbouyssel.gratitude.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.settings.Settings
import io.github.davidbouyssel.gratitude.ui.common.currentLocale
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ReminderSection(settings: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = notificationsAllowed(context) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    var choosingTime by rememberSaveable { mutableStateOf(false) }

    SettingsSection(stringResource(R.string.settings_reminder)) {
        SettingsSwitch(
            title = stringResource(R.string.settings_reminder_daily),
            summary = stringResource(R.string.settings_reminder_daily_summary),
            checked = settings.reminderEnabled,
            onChange = { enabled ->
                onChange { it.copy(reminderEnabled = enabled) }
                if (enabled && !allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
        )
        if (settings.reminderEnabled) {
            SettingsRow(
                stringResource(R.string.settings_reminder_time),
                stringResource(R.string.settings_reminder_time_summary, settings.reminderTime.shortFormat()),
            ) { choosingTime = true }
            SettingsSwitch(
                title = stringResource(R.string.settings_follow_up),
                summary = stringResource(R.string.settings_follow_up_summary),
                checked = settings.followUpEnabled,
                onChange = { enabled -> onChange { it.copy(followUpEnabled = enabled) } },
            )
            if (!allowed) {
                SettingsRow(
                    stringResource(R.string.settings_reminder_blocked),
                    stringResource(R.string.settings_reminder_blocked_summary),
                ) {
                    context.startActivity(
                        Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName),
                    )
                }
            }
        }
    }

    if (choosingTime) {
        TimeDialog(
            initial = settings.reminderTime,
            onConfirm = { time -> onChange { it.copy(reminderTime = time) }; choosingTime = false },
            onDismiss = { choosingTime = false },
        )
    }
}

private fun notificationsAllowed(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

/** Follows the 12 or 24-hour choice made in the phone settings. */
@Composable
private fun LocalTime.shortFormat(): String {
    val locale = currentLocale()
    val skeleton = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reminder_time)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state) } },
        confirmButton = {
            TextButton({ onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
