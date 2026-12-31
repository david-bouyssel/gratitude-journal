package io.github.davidbouyssel.gratitude

import io.github.davidbouyssel.gratitude.data.JournalAccess
import io.github.davidbouyssel.gratitude.settings.SettingsStore
import java.time.LocalDate

/** Everything the UI needs from the outside. Tests build their own. */
class AppServices(
    val journal: JournalAccess,
    val settings: SettingsStore,
    val today: () -> LocalDate = LocalDate::now,
)
