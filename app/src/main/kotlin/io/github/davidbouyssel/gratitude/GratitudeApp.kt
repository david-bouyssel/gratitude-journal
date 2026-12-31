package io.github.davidbouyssel.gratitude

import android.app.Application
import io.github.davidbouyssel.gratitude.data.JournalStore

class GratitudeApp : Application() {
    val journalStore by lazy { JournalStore(this) }
}
