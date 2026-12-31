package io.github.davidbouyssel.gratitude.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.LocaleManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** Depends on where the person lives, not on the language they chose for the app. */
@Composable
fun firstDayOfWeek(): DayOfWeek {
    val home = LocaleManagerCompat.getSystemLocales(LocalContext.current)[0] ?: currentLocale()
    return WeekFields.of(home).firstDayOfWeek
}

/** "Friday, January 15, 2027" in the app language. */
@Composable
fun LocalDate.longFormat(): String {
    val locale = currentLocale()
    return format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
        .replaceFirstChar { it.titlecase(locale) }
}

/** Moves on to the new day when the app comes back to the screen after midnight. */
@Composable
fun rememberToday(today: () -> LocalDate): LocalDate {
    var date by remember { mutableStateOf(today()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { date = today() }
    return date
}
